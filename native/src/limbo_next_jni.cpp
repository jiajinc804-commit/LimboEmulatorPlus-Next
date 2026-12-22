#include <jni.h>
#include <android/log.h>
#include <dlfcn.h>
#include <fcntl.h>
#include <pthread.h>
#include <unistd.h>

#include <atomic>
#include <cstring>
#include <memory>
#include <mutex>
#include <string>
#include <vector>

#define LOG_TAG "LimboNextBridge"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

std::mutex g_mutex;
std::atomic<bool> g_running{false};
void* g_qemu_handle = nullptr;
pthread_t g_vm_thread{};
std::vector<std::string> g_active_args;

constexpr const char* kBridgeVersion = "limbo-next-bridge/0.2.0";

constexpr int kErrLibraryNotFound = -2;
constexpr int kErrSymbolMissing = -3;
constexpr int kErrAlreadyRunning = -4;

using QemuMainFn = int (*)(int argc, char** argv);
using QemuInitFn = void (*)(int argc, char** argv);
using QemuLoopFn = int (*)(void);
using QemuCleanupFn = void (*)(int status);

std::string jstringToUtf8(JNIEnv* env, jstring value) {
    if (!value) return "";
    const char* chars = env->GetStringUTFChars(value, nullptr);
    if (!chars) return "";
    std::string result(chars);
    env->ReleaseStringUTFChars(value, chars);
    return result;
}

std::string toLibName(const std::string& archBinary) {
    if (archBinary.rfind("lib", 0) == 0 &&
        archBinary.size() > 3 &&
        archBinary.compare(archBinary.size() - 3, 3, ".so") == 0) {
        return archBinary;
    }
    return "lib" + archBinary + ".so";
}

const char* currentAbiName() {
#if defined(__aarch64__)
    return "arm64-v8a";
#elif defined(__arm__)
    return "armeabi-v7a";
#elif defined(__x86_64__)
    return "x86_64";
#elif defined(__i386__)
    return "x86";
#else
    return "unknown";
#endif
}

struct LaunchContext {
    void* handle = nullptr;
    QemuMainFn main_fn = nullptr;
    QemuInitFn init_fn = nullptr;
    QemuLoopFn loop_fn = nullptr;
    QemuCleanupFn cleanup_fn = nullptr;
    std::vector<std::string> args;
};

void* qemuThreadEntry(void* raw) {
    std::unique_ptr<LaunchContext> ctx(static_cast<LaunchContext*>(raw));
    std::vector<char*> argv;
    argv.reserve(ctx->args.size() + 1);
    for (auto& arg : ctx->args) {
        argv.push_back(const_cast<char*>(arg.c_str()));
    }
    argv.push_back(nullptr);
    const int argc = static_cast<int>(ctx->args.size());

    LOGI("Starting QEMU thread (%d args, binary=%s)", argc, argv.empty() ? "null" : argv[0]);

    int exitCode = 0;
    if (ctx->init_fn && ctx->loop_fn) {
        ctx->init_fn(argc, argv.data());
        exitCode = ctx->loop_fn();
        if (ctx->cleanup_fn) {
            ctx->cleanup_fn(exitCode);
        }
    } else if (ctx->main_fn) {
        exitCode = ctx->main_fn(argc, argv.data());
    }

    LOGI("QEMU thread exited with code %d", exitCode);
    g_running.store(false);
    return nullptr;
}

}  // namespace

extern "C" {

JNIEXPORT jstring JNICALL
Java_com_limbo_emu_plus_next_core_nativebridge_NativeQemuBridge_nativeGetVersion(
    JNIEnv* env,
    jobject /* thiz */
) {
    std::string info = std::string(kBridgeVersion) +
                       " abi=" + currentAbiName() +
                       " pageSize=" + std::to_string(getpagesize());
    return env->NewStringUTF(info.c_str());
}

JNIEXPORT jint JNICALL
Java_com_limbo_emu_plus_next_core_nativebridge_NativeQemuBridge_nativeGetHostPageSize(
    JNIEnv* /* env */,
    jobject /* thiz */
) {
    return static_cast<jint>(getpagesize());
}

JNIEXPORT jboolean JNICALL
Java_com_limbo_emu_plus_next_core_nativebridge_NativeQemuBridge_nativeIsLibraryAvailable(
    JNIEnv* env,
    jobject /* thiz */,
    jstring archBinary
) {
    const std::string libName = toLibName(jstringToUtf8(env, archBinary));
    void* handle = dlopen(libName.c_str(), RTLD_LAZY | RTLD_NOLOAD);
    if (handle) {
        return JNI_TRUE;
    }
    handle = dlopen(libName.c_str(), RTLD_LAZY);
    if (handle) {
        dlclose(handle);
        return JNI_TRUE;
    }
    return JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_limbo_emu_plus_next_core_nativebridge_NativeQemuBridge_nativeValidateFd(
    JNIEnv* /* env */,
    jobject /* thiz */,
    jint fd
) {
    if (fd < 0) return JNI_FALSE;
    return fcntl(fd, F_GETFD) != -1 ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_limbo_emu_plus_next_core_nativebridge_NativeQemuBridge_nativeIsRunning(
    JNIEnv* /* env */,
    jobject /* thiz */
) {
    return g_running.load() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jint JNICALL
Java_com_limbo_emu_plus_next_core_nativebridge_NativeQemuBridge_nativeStart(
    JNIEnv* env,
    jobject /* thiz */,
    jobjectArray argsArray
) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (g_running.load()) {
        LOGW("QEMU instance is already running.");
        return kErrAlreadyRunning;
    }

    const jsize count = argsArray ? env->GetArrayLength(argsArray) : 0;
    if (count <= 0) {
        return -1;
    }

    std::vector<std::string> args;
    args.reserve(static_cast<size_t>(count));
    for (jsize i = 0; i < count; ++i) {
        auto item = static_cast<jstring>(env->GetObjectArrayElement(argsArray, i));
        args.push_back(jstringToUtf8(env, item));
        env->DeleteLocalRef(item);
    }

    const std::string libName = toLibName(args[0]);
    void* handle = dlopen(libName.c_str(), RTLD_LAZY);
    if (!handle) {
        LOGW("Native QEMU library '%s' not bundled: %s", libName.c_str(), dlerror());
        return kErrLibraryNotFound;
    }

    auto* ctx = new LaunchContext();
    ctx->handle = handle;
    ctx->args = std::move(args);
    ctx->init_fn = reinterpret_cast<QemuInitFn>(dlsym(handle, "qemu_init"));
    ctx->loop_fn = reinterpret_cast<QemuLoopFn>(dlsym(handle, "qemu_main_loop"));
    ctx->cleanup_fn = reinterpret_cast<QemuCleanupFn>(dlsym(handle, "qemu_cleanup"));
    ctx->main_fn = reinterpret_cast<QemuMainFn>(dlsym(handle, "main"));

    const bool hasSplitEntry = (ctx->init_fn != nullptr && ctx->loop_fn != nullptr);
    const bool hasMainEntry = (ctx->main_fn != nullptr);
    if (!hasSplitEntry && !hasMainEntry) {
        LOGE("No supported QEMU entrypoint found in %s", libName.c_str());
        delete ctx;
        dlclose(handle);
        return kErrSymbolMissing;
    }

    g_qemu_handle = handle;
    g_active_args = ctx->args;
    g_running.store(true);

    const int rc = pthread_create(&g_vm_thread, nullptr, qemuThreadEntry, ctx);
    if (rc != 0) {
        LOGE("pthread_create failed: %d", rc);
        g_running.store(false);
        g_qemu_handle = nullptr;
        delete ctx;
        dlclose(handle);
        return -rc;
    }

    pthread_detach(g_vm_thread);
    return 0;
}

JNIEXPORT jint JNICALL
Java_com_limbo_emu_plus_next_core_nativebridge_NativeQemuBridge_nativeStop(
    JNIEnv* /* env */,
    jobject /* thiz */
) {
    // Graceful termination is issued via QMP ("quit" / "system_powerdown").
    // Clear state if no VM thread is active.
    std::lock_guard<std::mutex> lock(g_mutex);
    g_running.store(false);
    g_active_args.clear();
    return 0;
}

}  // extern "C"
