FROM gradle:9.9.2-jdk17-noble

# Chaquopy and the plugin SDK build task require CPython 3.11.
# Ubuntu 24.04 ships 3.12, so get 3.11 from the deadsnakes PPA.
RUN apt-get update && \
    apt-get install -y --no-install-recommends software-properties-common ca-certificates ccache && \
    add-apt-repository -y ppa:deadsnakes/ppa && \
    apt-get update && \
    apt-get install -y --no-install-recommends python3.11 python3.11-venv python3.11-distutils && \
    rm -rf /var/lib/apt/lists/*
RUN ln -sf /usr/bin/python3.11 /usr/local/bin/python3.11 && \
    python3.11 -m ensurepip --upgrade && \
    python3.11 -m pip install --no-cache-dir --upgrade pip setuptools wheel

ENV ANDROID_CMDLINE_TOOLS_VERSION=15859902
ENV ANDROID_SDK_URL=https://dl.google.com/android/repository/commandlinetools-linux-${ANDROID_CMDLINE_TOOLS_VERSION}_latest.zip

ENV CCACHE_DIR=/home/gradle/.ccache
# Telegram's native libraries are large; keep enough compiler output to avoid
# evicting useful objects between CI builds.
ENV CCACHE_MAXSIZE=6G
ENV ANDROID_HOME=/usr/local/android-sdk-linux

ENV ANDROID_API_LEVEL=android-36
ENV ANDROID_VERSION=36
ENV ANDROID_BUILD_TOOLS_VERSION=36.0.0

ENV ANDROID_NDK_VERSION=27.2.12479018
# The pinned Media3 included build uses AGP 9.5.2 default NDK for its effect module.
ENV ANDROID_MEDIA3_NDK_VERSION=28.2.13676358
ENV ANDROID_NDK_HOME=${ANDROID_HOME}/ndk/${ANDROID_NDK_VERSION}

ENV PATH=${PATH}:${ANDROID_HOME}/cmdline-tools/latest/bin:${ANDROID_HOME}/platform-tools
ENV PATH=${PATH}:${ANDROID_NDK_HOME}
ENV PATH=${PATH}:${ANDROID_NDK_HOME}/toolchains/llvm/prebuilt/linux-x86_64/bin

RUN mkdir -p "${ANDROID_HOME}/cmdline-tools" /home/gradle/.android && \
    cd /tmp && \
    curl -fL --http1.1 --retry 3 --retry-all-errors --retry-max-time 300 \
        --connect-timeout 20 --max-time 180 --proto '=https' --proto-redir '=https' \
        "${ANDROID_SDK_URL}" -o commandlinetools.zip && \
    unzip commandlinetools.zip && \
    mv cmdline-tools "${ANDROID_HOME}/cmdline-tools/latest" && \
    rm commandlinetools.zip

RUN yes | sdkmanager --sdk_root="${ANDROID_HOME}" --licenses
RUN sdkmanager \
    --sdk_root="${ANDROID_HOME}" \
    "build-tools;36.0.0" \
    "build-tools;${ANDROID_BUILD_TOOLS_VERSION}" \
    "platforms;android-${ANDROID_VERSION}" \
    "platform-tools" \
    "ndk;${ANDROID_NDK_VERSION}" \
    "ndk;${ANDROID_MEDIA3_NDK_VERSION}" \
    "cmake;3.22.1"

CMD mkdir -p /home/source/TMessagesProj/build/outputs/apk && \
    mkdir -p /home/gradle/TMessagesProj/build/outputs/bundle && \
    mkdir -p /home/source/TMessagesProj/build/outputs/native-debug-symbols && \
    mkdir -p /home/source/TMessagesProj/build/outputs/mapping/TMessagesProj_AppStandalone && \
    tar -C /home/source \
        --exclude=./.git --exclude=.cxx --exclude=build --exclude=.gradle --exclude=./local.properties \
        -cf - . | tar -C /home/gradle -xf - && \
    cd /home/gradle && \
    if [ "$YUMIGRAM_PLUGIN_TEST" = true ]; then \
        gradle :TMessagesProj_AppStandalone:assembleAfatDebug -PpluginTest --build-cache --stacktrace; \
    else \
        gradle :TMessagesProj_AppStandalone:assembleAfatStandalone --build-cache --stacktrace; \
    fi && \
    if [ "$ORG_GRADLE_PROJECT_yumiCoreExperiment" = true ]; then \
        bash Tools/rust-migration/verify_rust_qa_apk.sh /home/gradle \
            /home/source/TMessagesProj/build/outputs/apk/yumigram-rust-qa-build-receipt.txt \
            /home/source/TMessagesProj/build/outputs/apk/yumigram-rust-qa-source-receipt.txt && \
        qa_apk="$(find TMessagesProj_AppStandalone/build/outputs/apk -type f -name '*.apk')" && \
        qa_name="$(dirname "$qa_apk")/Yumigram-rust-qa-arm64-v8a.apk" && \
        if [ "$qa_apk" != "$qa_name" ]; then mv -- "$qa_apk" "$qa_name"; fi; \
    fi && \
    chmod -R a+rX /home/gradle/.gradle /home/gradle/.ccache /home/gradle/TMessagesProj/.cxx && \
    cp -R /home/gradle/TMessagesProj_AppStandalone/build/outputs/apk/. /home/source/TMessagesProj/build/outputs/apk && \
    (cp -R /home/gradle/TMessagesProj_AppStandalone/build/outputs/mapping/. /home/source/TMessagesProj/build/outputs/mapping/TMessagesProj_AppStandalone 2>/dev/null || true)
