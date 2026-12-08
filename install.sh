#!/data/data/com.termux/files/usr/bin/bash
APK="$(dirname "$0")/APK_DOWNLOAD/app-debug.apk"
[ -s "$APK" ] || { echo "APK not found. Build it first (build.sh or GitHub Actions) and put it at APK_DOWNLOAD/app-debug.apk"; exit 1; }
cp "$APK" /sdcard/Download/EasonicAI.apk && termux-open /sdcard/Download/EasonicAI.apk
echo "Allow 'Install unknown apps' for Termux if prompted."
