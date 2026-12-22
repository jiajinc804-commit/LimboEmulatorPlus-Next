cmake_minimum_required(VERSION 3.22.1)
project(limbo_next_bridge LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Android 15 / 16 16KB page-size alignment requirement
add_link_options(
    -Wl,-z,max-page-size=16384
    -Wl,-z,common-page-size=16384
)

add_library(limbo_next_bridge SHARED
    src/limbo_next_jni.cpp
)

target_compile_options(limbo_next_bridge PRIVATE
    -O2
    -Wall
    -Wextra
    -Wno-unused-parameter
)

find_library(LOG_LIB log)
find_library(ANDROID_LIB android)

target_link_libraries(limbo_next_bridge
    ${LOG_LIB}
    ${ANDROID_LIB}
    dl
)
