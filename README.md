# Eastonic AI (com.eastonic.ai)
Native Kotlin + Jetpack Compose assistant. **Status: source only. Never compiled or tested by the author. Expect to fix compile errors.**

## Build (recommended: GitHub Actions)
1. Create a GitHub repo, upload this folder, open Actions > "Build debug APK" > Run.
2. Download artifact `app-debug` (debug-signed APK), then install it (allow unknown apps).

## Build in Termux (experimental)
`bash setup.sh` then `bash build.sh` (needs an Android SDK; build.sh explains if missing), `bash install.sh`.

## Implemented (untested)
Compose UI, Gemini REST chat (key in Keystore-encrypted prefs, test button, visible errors), speech recognition (bn-BD/en),
TTS (Bengali needs a Bengali voice installed), continuous voice chat loop, app launching, battery/time, dialer/SMS intents,
system camera launch, gallery character image, foreground-service notification, history, permissions.
## NOT implemented
Gemini Live realtime API, ElevenLabs speech (keys are only stored), in-app live camera preview/AI image analysis,
Accessibility Service, SMS reading, always-on background listening, animated facial expressions, final character artwork
(a simple placeholder is drawn; pick your own image in Settings).
