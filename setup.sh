#!/data/data/com.termux/files/usr/bin/bash
set -e
termux-setup-storage || true
ZIP=$(ls -t /sdcard/Download/EASTONIC_AI_ANDROID*.zip ~/storage/downloads/EASTONIC_AI_ANDROID*.zip 2>/dev/null | head -1)
[ -z "$ZIP" ] && { echo "ZIP not found in Downloads"; exit 1; }
echo "Found: $ZIP"
mkdir -p ~/eastonic && unzip -oq "$ZIP" -d ~/eastonic
pkg update -y && pkg install -y openjdk-17 gradle unzip
echo "Java: $(java -version 2>&1 | head -1)"
echo "Project at ~/eastonic/EASTONIC_AI  -> next: bash build.sh"
