#!/bin/sh
# Gradle start script (minimal). Prefer generating full wrapper with: gradle wrapper --gradle-version 8.5
DIR="$(cd "$(dirname "$0")" && pwd)"
if command -v gradle >/dev/null 2>&1; then
  exec gradle "$@"
else
  echo "Gradle not found. Install Gradle 8.5+ or open the project in Android Studio."
  exit 1
fi
