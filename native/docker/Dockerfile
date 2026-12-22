# Reproducible cross-compilation environment for LimboEmulatorPlus-Next native QEMU layer
FROM ubuntu:24.04

ARG DEBIAN_FRONTEND=noninteractive
ENV ANDROID_HOME=/opt/android-sdk
ENV ANDROID_NDK_HOME=${ANDROID_HOME}/ndk/27.3.13750724
ENV PATH=${ANDROID_HOME}/cmdline-tools/latest/bin:${PATH}

RUN apt-get update && apt-get install -y --no-install-recommends \
    bash \
    build-essential \
    ca-certificates \
    cmake \
    curl \
    flex \
    bison \
    git \
    libglib2.0-dev \
    meson \
    ninja-build \
    openjdk-21-jdk-headless \
    pkg-config \
    python3 \
    python3-pip \
    python3-venv \
    unzip \
    xz-utils \
    && rm -rf /var/lib/apt/lists/*

# Install Android command-line tools & NDK r27.3
RUN mkdir -p "${ANDROID_HOME}/cmdline-tools" \
    && curl -fSL "https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip" -o /tmp/cmdline-tools.zip \
    && unzip -q /tmp/cmdline-tools.zip -d "${ANDROID_HOME}/cmdline-tools" \
    && mv "${ANDROID_HOME}/cmdline-tools/cmdline-tools" "${ANDROID_HOME}/cmdline-tools/latest" \
    && rm /tmp/cmdline-tools.zip \
    && yes | sdkmanager --licenses > /dev/null \
    && sdkmanager "ndk;27.3.13750724" "cmake;3.31.6"

WORKDIR /workspace
COPY native/scripts/ /workspace/native/scripts/
RUN chmod +x /workspace/native/scripts/*.sh

CMD ["/workspace/native/scripts/build_qemu.sh", "arm64-v8a"]
