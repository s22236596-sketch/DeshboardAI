#!/data/data/com.termux/files/usr/bin/bash
# Local Termux build for Deshboard AI (no GitHub Actions needed).
# One-time SDK setup lives in ~/android-sdk (platforms/android-37.0, build-tools/36.0.0,
# licenses/) and ~/.gradle/gradle.properties (android.aapt2FromMavenOverride=$PREFIX/bin/aapt2).
set -e
cd "$(dirname "$0")"
export ANDROID_HOME="$HOME/android-sdk" ANDROID_SDK_ROOT="$HOME/android-sdk"
gradle :app:assembleDebug --no-daemon --console=plain "$@"
APK=app/build/outputs/apk/debug/app-debug.apk
VER=$(grep -oP 'versionName = "\K[^"]+' app/build.gradle.kts)
OUT="/sdcard/Download/DeshboardAI-$VER-debug.apk"
cp "$APK" "$OUT" 2>/dev/null && echo "Copied: $OUT" || echo "APK: $APK"
