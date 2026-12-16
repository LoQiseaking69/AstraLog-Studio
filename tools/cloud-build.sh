#!/usr/bin/env bash
# Builds a debug APK without Gradle or the Android SDK manager, for machines that can't reach Google's servers.
#
# Uses: a JDK (11+), aapt2, dx (or d8), zipalign and apksigner from a distribution package
#   Debian/Ubuntu: sudo apt-get install aapt apksigner zipalign dalvik-exchange
# and the Android 14 framework jar that Robolectric publishes on Maven Central (fetched once into .toolcache/).
#
# On a normal PC with the Android SDK, use build.sh / build.cmd (Gradle) instead.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
CACHE="$ROOT/.toolcache"
OUT="$ROOT/build/cloud"
PKG=com.hermitech.astralog
VERSION_CODE=1
VERSION_NAME=0.1.0
MIN_SDK=26
TARGET_SDK=34
FRAMEWORK_VERSION="14-robolectric-10818077"

command -v javac >/dev/null || { echo "missing javac: install a full JDK 17+" >&2; exit 2; }
AAPT2="${AAPT2:-$(command -v aapt2 || true)}"
ZIPALIGN="${ZIPALIGN:-$(command -v zipalign || true)}"
APKSIGNER="${APKSIGNER:-$(command -v apksigner || true)}"
DX="${DX:-$(ls /usr/lib/android-sdk/build-tools/*/dx 2>/dev/null | head -1)}"
D8="${D8:-$(command -v d8 || true)}"
DEXER="$DX"
[ -x "$DEXER" ] || DEXER="$D8"
for t in "$AAPT2" "$ZIPALIGN" "$APKSIGNER" "$DEXER"; do
  [ -x "$t" ] || { echo "missing tool: install aapt apksigner zipalign dalvik-exchange" >&2; exit 2; }
done

mkdir -p "$CACHE"
FRAMEWORK="$CACHE/android-all-$FRAMEWORK_VERSION.jar"
if [ ! -s "$FRAMEWORK" ]; then
  echo "Fetching the Android 14 framework jar (about 130 MB, once)…"
  curl -fSL "https://repo.maven.apache.org/maven2/org/robolectric/android-all/$FRAMEWORK_VERSION/android-all-$FRAMEWORK_VERSION.jar" -o "$FRAMEWORK.part"
  mv "$FRAMEWORK.part" "$FRAMEWORK"
fi
# aapt2 links against the framework's resource table only.
LINKJAR="$CACHE/framework-res-$FRAMEWORK_VERSION.jar"
if [ ! -s "$LINKJAR" ]; then
  tmp="$(mktemp -d)"
  (cd "$tmp" && unzip -q "$FRAMEWORK" resources.arsc AndroidManifest.xml && zip -q -0 "$LINKJAR" resources.arsc AndroidManifest.xml)
  rm -rf "$tmp"
fi

rm -rf "$OUT" && mkdir -p "$OUT/res" "$OUT/gen" "$OUT/classes" "$OUT/dex"
SRC="$ROOT/app/src/main"

# Manifest with the values Gradle would merge in.
sed -e "s|<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\">|<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\" package=\"$PKG\">|" \
    "$SRC/AndroidManifest.xml" > "$OUT/AndroidManifest.xml"

echo "Resources…"
"$AAPT2" compile --dir "$SRC/res" -o "$OUT/res/res.zip"
ASSET_ARGS=()
if [ -d "$SRC/assets" ]; then ASSET_ARGS=(-A "$SRC/assets"); fi
"$AAPT2" link -I "$LINKJAR" --manifest "$OUT/AndroidManifest.xml" \
  --min-sdk-version "$MIN_SDK" --target-sdk-version "$TARGET_SDK" \
  --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" \
  --java "$OUT/gen" --auto-add-overlay -o "$OUT/base.apk" "$OUT/res/res.zip" \
  "${ASSET_ARGS[@]}"

echo "Java…"
javac --release 8 -Xlint:-options -nowarn -encoding UTF-8 -cp "$FRAMEWORK" -d "$OUT/classes" \
  $(find "$ROOT/core/src/main/java" "$SRC/java" "$OUT/gen" -name '*.java')

echo "Dex…"
if [[ "$DEXER" == *"/d8" || "$DEXER" == "d8" ]]; then
  "$DEXER" --min-api "$MIN_SDK" --output "$OUT/dex" "$OUT/classes"
else
  "$DEXER" --dex --min-sdk-version="$MIN_SDK" --output="$OUT/dex/classes.dex" "$OUT/classes"
fi

cp "$OUT/base.apk" "$OUT/unsigned.apk"
(cd "$OUT/dex" && zip -q -j "$OUT/unsigned.apk" classes.dex)
"$ZIPALIGN" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"

KEYSTORE="${KEYSTORE:-$CACHE/debug.keystore}"
if [ ! -s "$KEYSTORE" ]; then
  keytool -genkeypair -keystore "$KEYSTORE" -storepass android -keypass android -alias androiddebugkey \
    -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
fi
mkdir -p "$ROOT/dist"
APK="$ROOT/dist/AstraLog-Studio-$VERSION_NAME-debug.apk"
"$APKSIGNER" sign --ks "$KEYSTORE" --ks-pass pass:android --key-pass pass:android --ks-key-alias androiddebugkey \
  --min-sdk-version "$MIN_SDK" --out "$APK" "$OUT/aligned.apk"
"$APKSIGNER" verify "$APK"
[ -s "$APK" ] || { echo "APK was not produced" >&2; exit 2; }
echo "APK: $APK ($(du -h "$APK" | cut -f1))"
