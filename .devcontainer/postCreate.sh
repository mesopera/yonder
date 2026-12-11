#!/usr/bin/env bash
# Installs the Android SDK pieces Yonder builds against and points Gradle at JDK 21. Safe to re-run.
set -euo pipefail

SDK="${ANDROID_HOME:-$HOME/android-sdk}"
TOOLS_ZIP="https://dl.google.com/android/repository/commandlinetools-linux-17093898_latest.zip"
PACKAGES=("platform-tools" "platforms;android-37.2" "build-tools;37.0.0")

if [ ! -x "$SDK/cmdline-tools/latest/bin/sdkmanager" ]; then
  tmp="$(mktemp -d)"
  curl -fsSL "$TOOLS_ZIP" -o "$tmp/tools.zip"
  unzip -q "$tmp/tools.zip" -d "$tmp"
  mkdir -p "$SDK/cmdline-tools"
  rm -rf "$SDK/cmdline-tools/latest"
  mv "$tmp/cmdline-tools" "$SDK/cmdline-tools/latest"
  rm -rf "$tmp"
fi

yes | "$SDK/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$SDK" --licenses >/dev/null || true
"$SDK/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$SDK" --install "${PACKAGES[@]}"

# Gradle and AGP want JDK 21; the image's default is newer.
JDK21="$(ls -d /usr/local/sdkman/candidates/java/21* 2>/dev/null | head -1 || true)"
if [ -n "$JDK21" ] && ! grep -q "org.gradle.java.home" "$HOME/.gradle/gradle.properties" 2>/dev/null; then
  mkdir -p "$HOME/.gradle"
  echo "org.gradle.java.home=$JDK21" >> "$HOME/.gradle/gradle.properties"
fi

echo "sdk.dir=$SDK" > local.properties
echo "Android SDK ready at $SDK"
