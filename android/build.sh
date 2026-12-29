#!/usr/bin/env bash
# Builds M.A.R.K (Android) without Gradle: javac -> d8 -> aapt2 -> zipalign -> apksigner
#
# Requirements:
#   - JDK 17 (JAVA_HOME pointing to it, or java/javac/keytool on the PATH)
#   - Android SDK with build-tools 34.0.0 and platform android-34
#     (set ANDROID_SDK_ROOT or ANDROID_HOME; default: ~/Android/Sdk)
#   - Your OWN signing keystore (never commit the key or its password):
#       keytool -genkeypair -keystore mark.keystore -alias mark \
#         -keyalg RSA -keysize 2048 -validity 10000
#     and export before running:
#       export MARK_KEYSTORE=/path/to/mark.keystore
#       export MARK_KS_PASS='your-password'
#       export MARK_KEY_ALIAS=mark        # optional, default: mark
#       export MARK_KEY_PASS='your-password'  # optional, default: same as keystore
#
# Output: android/build/M.A.R.K.apk (or $MARK_APK_OUT, if set).
set -euo pipefail

PROJECT="$(cd "$(dirname "$0")" && pwd)"
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-$HOME/Android/Sdk}}"
BT="$SDK/build-tools/34.0.0"
ANDROID_JAR="$SDK/platforms/android-34/android.jar"
OUT="${MARK_APK_OUT:-$PROJECT/build/M.A.R.K.apk}"
KEYSTORE="${MARK_KEYSTORE:-}"
KS_PASS="${MARK_KS_PASS:-}"
KEY_ALIAS="${MARK_KEY_ALIAS:-mark}"
KEY_PASS="${MARK_KEY_PASS:-$KS_PASS}"

if [ -z "$KEYSTORE" ] || [ -z "$KS_PASS" ]; then
  echo "Set MARK_KEYSTORE and MARK_KS_PASS (your own signing key)." >&2
  echo "See the header of this script to generate a keystore." >&2
  exit 1
fi
if [ ! -f "$ANDROID_JAR" ]; then
  echo "android.jar not found at $ANDROID_JAR" >&2
  echo "Install platform android-34 and build-tools 34.0.0, or adjust ANDROID_SDK_ROOT." >&2
  exit 1
fi

cd "$PROJECT"
rm -rf build && mkdir -p build/classes build/dex "$(dirname "$OUT")"

echo "== javac =="
javac -encoding UTF-8 -cp "$ANDROID_JAR" -d build/classes \
  $(find src -name '*.java')

echo "== d8 =="
"$BT/d8" --lib "$ANDROID_JAR" --min-api 26 --output build/dex \
  $(find build/classes -name '*.class')

echo "== aapt2 compile/link =="
"$BT/aapt2" compile --dir res -o build/compiled.zip
"$BT/aapt2" link -o build/unsigned.apk \
  -I "$ANDROID_JAR" \
  --manifest AndroidManifest.xml \
  --min-sdk-version 26 --target-sdk-version 34 \
  --version-code 22 --version-name 22.0 \
  build/compiled.zip

echo "== classes.dex =="
(cd build/dex && zip -q ../unsigned.apk classes.dex)

echo "== zipalign + sign =="
"$BT/zipalign" -f 4 build/unsigned.apk build/aligned.apk
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-key-alias "$KEY_ALIAS" \
  --ks-pass "pass:$KS_PASS" --key-pass "pass:$KEY_PASS" \
  --out "$OUT" build/aligned.apk

echo "OK: $OUT"
ls -la "$OUT"
