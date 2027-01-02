#!/bin/bash
# API Browser build script — manual Android toolchain, zero dependencies.
# Required env: ANDROID_HOME, KEYSTORE_FILE, KEYSTORE_PASSWORD, KEY_PASSWORD
# Optional env: KEY_ALIAS (default apibrowser), VERSION (default from manifest)
set -e
cd "$(dirname "$0")"

: "${ANDROID_HOME:?ANDROID_HOME is not set}"
: "${KEYSTORE_FILE:?KEYSTORE_FILE is not set}"
: "${KEYSTORE_PASSWORD:?KEYSTORE_PASSWORD is not set}"
: "${KEY_PASSWORD:?KEY_PASSWORD is not set}"
KEY_ALIAS="${KEY_ALIAS:-apibrowser}"
VERSION="${VERSION:-1.6.2}"
OUT="API-Browser-v${VERSION}.apk"

BT="$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)"
JAR="$(ls "$ANDROID_HOME"/platforms/android-*/android.jar | sort -V | tail -1)"
echo "build-tools: $BT"
echo "android.jar: $JAR"

rm -rf build && mkdir -p build/classes build/dex

echo "== compile java =="
mkdir -p build/lib
for f in lib/*.jar.b64; do base64 -d "$f" > "build/lib/$(basename "$f" .b64)"; done
LIBS=$(ls build/lib/*.jar | tr '\n' ':' | sed 's/:$//')
javac -source 17 -target 17 -cp "$JAR:$LIBS" -d build/classes \
  src/com/khantme8ops/apibrowser/MainActivity.java src/com/khantme8ops/apibrowser/ApkAnalyzer.java src/com/khantme8ops/apibrowser/ApiExplainer.java src/com/khantme8ops/apibrowser/AutoFill.java src/com/khantme8ops/apibrowser/ApkReport.java src/com/khantme8ops/apibrowser/ReportProvider.java

echo "== dex =="
"$BT/d8" --min-api 24 --lib "$JAR" --output build/dex \
  $(find build/classes -name '*.class') build/lib/*.jar

echo "== package =="
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -o build/unsigned.apk \
  -I "$JAR" --manifest AndroidManifest.xml build/res.zip \
  --min-sdk-version 24 --target-sdk-version 34
(cd build/dex && zip -q ../unsigned.apk classes.dex)

echo "== align + sign (same signer for every release) =="
"$BT/zipalign" -f 4 build/unsigned.apk build/aligned.apk
"$BT/apksigner" sign --ks "$KEYSTORE_FILE" \
  --ks-key-alias "$KEY_ALIAS" \
  --ks-pass "pass:$KEYSTORE_PASSWORD" --key-pass "pass:$KEY_PASSWORD" \
  --v1-signing-enabled false --v2-signing-enabled true \
  --out "$OUT" build/aligned.apk

echo "== verify =="
"$BT/apksigner" verify --verbose "$OUT"
"$BT/aapt2" dump badging "$OUT" | head -8
ls -lh "$OUT"
