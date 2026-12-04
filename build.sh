#!/bin/bash
# Duo Vol Sync - build without Gradle (aapt2 / javac / d8 / apksigner).
# Output: out/duo-vol-sync.apk
#
# Environment (all optional):
#   ANDROID_SDK_ROOT  SDK path (default $HOME/Library/Android/sdk, then $ANDROID_HOME)
#   BUILD_TOOLS       build-tools dir (default: $SDK/build-tools/$PIN_BUILD_TOOLS if installed,
#                     otherwise the highest version under $SDK/build-tools)
#   PLATFORM          android.jar path (default: $SDK/platforms/$PIN_PLATFORM/android.jar if installed,
#                     otherwise the highest $SDK/platforms/android-*)
# Release builds use the pinned versions below so a newer SDK on the build machine
# does not change the output.
#   KEYSTORE          signing keystore (default ./debug.keystore, created if missing)
#   KEY_ALIAS         key alias (default duovolsync)
#   KEY_PASS          store/key password (default duovolsync-debug)
set -euo pipefail

cd "$(dirname "$0")"
ROOT="$(pwd)"

die() { echo "error: $*" >&2; exit 1; }

SDK="${ANDROID_SDK_ROOT:-}"
if [ -z "$SDK" ]; then
  if [ -d "$HOME/Library/Android/sdk" ]; then SDK="$HOME/Library/Android/sdk"
  elif [ -n "${ANDROID_HOME:-}" ]; then SDK="$ANDROID_HOME"
  fi
fi
[ -n "$SDK" ] && [ -d "$SDK" ] || die "Android SDK not found (set ANDROID_SDK_ROOT or ANDROID_HOME)"

PIN_BUILD_TOOLS="${PIN_BUILD_TOOLS:-32.1.0-rc1}"
PIN_PLATFORM="${PIN_PLATFORM:-android-32}"
if [ -z "${BUILD_TOOLS:-}" ] && [ -d "$SDK/build-tools/$PIN_BUILD_TOOLS" ]; then
  BUILD_TOOLS="$SDK/build-tools/$PIN_BUILD_TOOLS"
fi
if [ -z "${PLATFORM:-}" ] && [ -f "$SDK/platforms/$PIN_PLATFORM/android.jar" ]; then
  PLATFORM="$SDK/platforms/$PIN_PLATFORM/android.jar"
fi
if [ -z "${BUILD_TOOLS:-}" ]; then
  [ -d "$SDK/build-tools" ] || die "no $SDK/build-tools (install build-tools or set BUILD_TOOLS)"
  v="$(ls "$SDK/build-tools" | sort -V | tail -1)"
  [ -n "$v" ] || die "no build-tools version under $SDK/build-tools"
  BUILD_TOOLS="$SDK/build-tools/$v"
fi
BT="$BUILD_TOOLS"

if [ -z "${PLATFORM:-}" ]; then
  p="$(ls -d "$SDK"/platforms/android-* 2>/dev/null | sort -V | tail -1 || true)"
  [ -n "$p" ] || die "no $SDK/platforms/android-* (install a platform or set PLATFORM to android.jar)"
  PLATFORM="$p/android.jar"
fi
JAR="$PLATFORM"

for f in "$BT/aapt2" "$BT/d8" "$BT/zipalign" "$BT/apksigner" "$JAR"; do
  [ -e "$f" ] || die "missing: $f"
done
command -v javac >/dev/null || die "javac not found (install a JDK)"

KEYSTORE="${KEYSTORE:-$ROOT/debug.keystore}"
KEY_ALIAS="${KEY_ALIAS:-duovolsync}"
KEY_PASS="${KEY_PASS:-duovolsync-debug}"

OUT="$ROOT/out"
BUILD="$ROOT/build"
APK="$OUT/duo-vol-sync.apk"

echo "== using build-tools $(basename "$BT"), platform $(basename "$(dirname "$JAR")")"

rm -rf "$BUILD"
mkdir -p "$BUILD/res" "$BUILD/gen" "$BUILD/classes" "$BUILD/dex" "$OUT"

# 1) signing key (created only if missing)
if [ ! -f "$KEYSTORE" ]; then
  command -v keytool >/dev/null || die "keytool not found (install a JDK)"
  echo "== creating debug key $KEYSTORE"
  keytool -genkeypair -keystore "$KEYSTORE" -alias "$KEY_ALIAS" \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass "$KEY_PASS" -keypass "$KEY_PASS" \
    -dname "CN=Duo Vol Sync Debug" >/dev/null 2>&1
fi

# 2) resources. targetSdk must stay 22 (see AndroidManifest.xml).
echo "== aapt2 compile/link"
"$BT/aapt2" compile --dir "$ROOT/res" -o "$BUILD/res/res.zip"
"$BT/aapt2" link -o "$BUILD/unsigned.apk" \
  -I "$JAR" \
  --manifest "$ROOT/AndroidManifest.xml" \
  --min-sdk-version 22 --target-sdk-version 22 \
  --java "$BUILD/gen" \
  "$BUILD/res/res.zip"

# 3) java
#   -parameters: newer javac emits nameless MethodParameters for inner-class
#   constructors and older d8 (R8 3.3) crashes with an NPE on them; names avoid it.
echo "== javac"
find "$ROOT/src" "$BUILD/gen" -name '*.java' > "$BUILD/sources.txt"
javac --release 11 -parameters -nowarn -Xlint:-options -encoding UTF-8 \
  -classpath "$JAR" -d "$BUILD/classes" @"$BUILD/sources.txt"

# 4) dex
echo "== d8"
"$BT/d8" --release --min-api 22 --lib "$JAR" --output "$BUILD/dex" \
  $(find "$BUILD/classes" -name '*.class')

# 5) package
echo "== package"
( cd "$BUILD/dex" && zip -q -j "$BUILD/unsigned.apk" classes.dex )
"$BT/zipalign" -f -p 4 "$BUILD/unsigned.apk" "$BUILD/aligned.apk"

# 6) sign
echo "== apksigner"
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-key-alias "$KEY_ALIAS" \
  --ks-pass "pass:$KEY_PASS" --key-pass "pass:$KEY_PASS" \
  --out "$APK" "$BUILD/aligned.apk"
rm -f "$APK.idsig"

"$BT/apksigner" verify "$APK"
ls -l "$APK"
echo "== done: $APK"

# 7) distribution bundle: out/duo-vol-sync-<versionName>.zip
VERSION="$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' "$ROOT/AndroidManifest.xml" | head -1)"
[ -n "$VERSION" ] || die "versionName not found in AndroidManifest.xml"
command -v zip >/dev/null || die "zip not found"
ZIP="$OUT/duo-vol-sync-$VERSION.zip"
STAGE="$BUILD/bundle"
rm -rf "$STAGE" "$ZIP"
mkdir -p "$STAGE/duo-vol-sync"
cp "$APK" "$STAGE/duo-vol-sync/duo-vol-sync.apk"
cp "$ROOT/install-mac.command" "$ROOT/install-windows.bat" "$ROOT/README.md" "$STAGE/duo-vol-sync/"
[ -f "$ROOT/LICENSE" ] && cp "$ROOT/LICENSE" "$STAGE/duo-vol-sync/"
chmod 755 "$STAGE/duo-vol-sync/install-mac.command"
( cd "$STAGE" && zip -q -r -X "$ZIP" duo-vol-sync )
echo "== bundle: $ZIP"
