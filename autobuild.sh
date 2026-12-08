#!/data/data/com.termux/files/usr/bin/bash
# One command: push code -> GitHub builds APK -> download -> install. Shows compile errors if build fails.
cd "$(dirname "$0")"
command -v gh >/dev/null || pkg install -y gh git
gh auth status >/dev/null 2>&1 || gh auth login
git add -A
if git diff --cached --quiet; then
  echo "No changes; starting a fresh build..."; gh workflow run build.yml
else
  git commit -m "update"; git push
fi
echo "Waiting for GitHub to start the build..."; sleep 12
RUN=$(gh run list --workflow build.yml --limit 1 --json databaseId -q '.[0].databaseId')
if ! gh run watch "$RUN" --exit-status; then
  echo; echo "===== BUILD FAILED. Compile errors: ====="
  gh run view "$RUN" --log-failed | grep -E "e: |error:|Error:" | sed 's/^.*Z //' | head -40
  echo "Send these lines to Claude."; exit 1
fi
rm -rf APK_DOWNLOAD .build-outputs; mkdir -p APK_DOWNLOAD .build-outputs
gh run download "$RUN" -n app-debug -D APK_DOWNLOAD
[ -s APK_DOWNLOAD/app-debug.apk ] || { echo "APK missing or empty"; exit 1; }
cp APK_DOWNLOAD/app-debug.apk .build-outputs/
echo "OK: APK $(stat -c%s APK_DOWNLOAD/app-debug.apk) bytes"
bash install.sh
