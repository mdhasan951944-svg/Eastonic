#!/data/data/com.termux/files/usr/bin/env bash
# Minimal wrapper: uses system Gradle (installed by setup.sh / CI). Replace with the official wrapper via `gradle wrapper` if you want.
exec gradle "$@"
