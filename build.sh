#!/usr/bin/env bash
# Builds AstraLog Studio's debug APK into dist/ with Gradle and the Android SDK.
#
#   ./build.sh                         run the core tests and build the APK
#   ./build.sh --accept-licenses       accept the Android SDK licences first
#   ./build.sh --install-missing       install required SDK components when sdkmanager exists
#   ./build.sh --clean                 remove previous build outputs first
#   ./build.sh --check-only            only check that Java and the SDK are in place
#
# Needs JDK 17+ and the Android SDK (Android Studio installs it at ~/Android/Sdk, or set ANDROID_HOME).
# Without the SDK, tools/cloud-build.sh builds the same APK from distribution packages.
set -euo pipefail
cd "$(dirname "$0")"

ACCEPT=0; CHECK=0; INSTALL=0; CLEAN=0
for arg in "$@"; do
  case "$arg" in
    --accept-licenses|-AcceptLicenses) ACCEPT=1 ;;
    --install-missing) INSTALL=1 ;;
    --clean) CLEAN=1 ;;
    --check-only|-CheckOnly) CHECK=1 ;;
    -h|--help) sed -n '2,10p' "$0"; exit 0 ;;
    *) echo "unknown option: $arg" >&2; exit 2 ;;
  esac
done

fail() { echo "✗ $*" >&2; exit 1; }
ok() { echo "✓ $*"; }

command -v java >/dev/null || fail "Java not found. Install JDK 17 or newer (Android Studio's bundled JBR works: set JAVA_HOME to it)."
command -v javac >/dev/null || fail "javac not found. Install a full JDK 17+; a JRE is not enough to build the app."
JV=$(java -version 2>&1 | awk -F'"' '/version/ {print $2}' | cut -d. -f1)
[ "${JV:-0}" -ge 17 ] || fail "Java $JV found; Gradle's Android plugin needs 17 or newer."
ok "Java $JV"

SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [ -z "$SDK" ] && [ -f local.properties ]; then SDK=$(sed -n 's/^sdk\.dir=//p' local.properties); fi
for guess in "$HOME/Android/Sdk" "$HOME/Library/Android/sdk"; do
  [ -z "$SDK" ] && [ -d "$guess" ] && SDK="$guess"
done
[ -n "$SDK" ] && [ -d "$SDK" ] || fail "Android SDK not found. Install Android Studio, or set ANDROID_HOME."
ok "Android SDK at $SDK"
if [ -f local.properties ]; then
  sed -i "/^sdk\.dir=/d" local.properties
fi
printf 'sdk.dir=%s\n' "${SDK//\\/\\\\}" > local.properties

SDKMANAGER=""
for c in "$SDK/cmdline-tools/latest/bin/sdkmanager" "$SDK"/cmdline-tools/*/bin/sdkmanager "$SDK/tools/bin/sdkmanager"; do
  [ -x "$c" ] && { SDKMANAGER="$c"; break; }
done
if [ "$ACCEPT" = 1 ]; then
  [ -n "$SDKMANAGER" ] || fail "sdkmanager not found: install 'Android SDK Command-line Tools' from Android Studio's SDK Manager."
  yes | "$SDKMANAGER" --sdk_root="$SDK" --licenses >/dev/null || true
  ok "SDK licences accepted"
fi
[ -d "$SDK/licenses" ] || echo "! No accepted SDK licences yet: run ./build.sh --accept-licenses if Gradle complains."

SDKMANAGER="${SDKMANAGER:-}"
if [ -z "$SDKMANAGER" ]; then
  for c in "$SDK/cmdline-tools/latest/bin/sdkmanager" "$SDK"/cmdline-tools/*/bin/sdkmanager "$SDK/tools/bin/sdkmanager"; do
    [ -x "$c" ] && { SDKMANAGER="$c"; break; }
  done
fi
if [ ! -f "$SDK/platforms/android-34/android.jar" ] || [ ! -d "$SDK/build-tools" ]; then
  if [ "$INSTALL" = 1 ] && [ -n "$SDKMANAGER" ]; then
    yes | "$SDKMANAGER" --sdk_root="$SDK" "platforms;android-34" "build-tools;35.0.0" >/dev/null
  else
    fail "Required SDK components are missing. Run ./build.sh --install-missing (with sdkmanager installed)."
  fi
fi
BUILD_TOOLS=$(find "$SDK/build-tools" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -1)
[ -n "$BUILD_TOOLS" ] || fail "No Android build-tools directory found under $SDK/build-tools."
for tool in aapt2 d8 zipalign apksigner; do
  [ -x "$BUILD_TOOLS/$tool" ] || fail "Missing $tool in $BUILD_TOOLS. Run ./build.sh --install-missing."
done
ok "Android platform and build-tools ready"

if [ "$CHECK" = 1 ]; then ok "Ready to build."; exit 0; fi

if [ "$CLEAN" = 1 ]; then
  rm -rf build app/build core/build dist
  ok "Previous build outputs removed"
fi
chmod +x gradlew
./gradlew --no-daemon :core:test :app:assembleDebug
mkdir -p dist
APK="app/build/outputs/apk/debug/app-debug.apk"
[ -s "$APK" ] || fail "Gradle completed but did not produce $APK"
cp "$APK" dist/AstraLog-Studio-0.1.0-debug.apk
ok "APK: dist/AstraLog-Studio-0.1.0-debug.apk ($(du -h dist/AstraLog-Studio-0.1.0-debug.apk | cut -f1))"
