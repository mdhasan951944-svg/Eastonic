#!/data/data/com.termux/files/usr/bin/bash
set -e
cd "$(dirname "$0")"
if [ -z "$ANDROID_HOME" ] || [ ! -d "$ANDROID_HOME/platforms/android-34" ]; then
  echo "ERROR: Android SDK (platform 34, build-tools 34) not found at \$ANDROID_HOME."
  echo "Native Termux builds are unreliable (Google's aapt2 binaries are x86 Linux)."
  echo "Recommended: push this folder to GitHub and let .github/workflows/build.yml build the APK,"
  echo "then download app-debug.apk. Or build on a PC with Android Studio: ./gradlew assembleDebug"
  exit 1
fi
gradle --no-daemon assembleDebug
APK=app/build/outputs/apk/debug/app-debug.apk
[ -s "$APK" ] || { echo "Build failed: APK missing or empty"; exit 1; }
mkdir -p .build-outputs APK_DOWNLOAD
cp "$APK" .build-outputs/app-debug.apk; cp "$APK" APK_DOWNLOAD/app-debug.apk
unzip -tq APK_DOWNLOAD/app-debug.apk >/dev/null && echo "OK: valid zip/APK, $(stat -c%s APK_DOWNLOAD/app-debug.apk) bytes"
