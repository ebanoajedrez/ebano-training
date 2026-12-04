#!/usr/bin/env bash
# Compila la app sin depender de Android Studio.
set -e
export JAVA_HOME="${JAVA_HOME:-$HOME/.local/opt/jdk-17.0.21.1+2}"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
cd "$(dirname "$0")"
./gradlew :app:testDebugUnitTest :app:assembleDebug --console=plain
cp -f app/build/outputs/apk/debug/app-debug.apk ../apk/EbanoTraining-0.1.0-fase0.apk
echo "APK: ../apk/EbanoTraining-0.1.0-fase0.apk"
