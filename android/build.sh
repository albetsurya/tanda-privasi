#!/bin/bash
set -e
export JAVA_HOME="${JAVA_HOME:-$HOME/workspace/tools/android/jdk-17.0.21.1+2}"
export PATH=$JAVA_HOME/bin:$PATH
SDK="${ANDROID_SDK_ROOT:-$HOME/workspace/tools/android/sdk}"
BT=$SDK/build-tools/36.0.0
JAR=$SDK/platforms/android-34/android.jar
cd "$(dirname "$0")"
rm -rf build && mkdir -p build/compiled build/classes build/dex
$BT/aapt2 compile --dir res -o build/compiled/res.zip
$BT/aapt2 link -o build/unsigned.apk -I $JAR --manifest AndroidManifest.xml --java build/gen --min-sdk-version 24 --target-sdk-version 34 --version-code 4 --version-name 1.0.4-beta.1 build/compiled/res.zip
mkdir -p build/gen
javac -source 8 -target 8 -cp $JAR -d build/classes src/web/id/askstudio/watermark/MainActivity.java
jar cf build/classes.jar -C build/classes .
$BT/d8 --min-api 24 --lib $JAR --output build/dex build/classes.jar
cd build/dex && zip -q ../unsigned.apk classes.dex && cd ../..
$BT/zipalign -f 4 build/unsigned.apk build/aligned.apk
test -n "${TANDA_KEYSTORE:-}" && test -f "$TANDA_KEYSTORE" && test -n "${TANDA_KEYSTORE_PASSWORD:-}" || { echo "Missing signing key configuration"; exit 1; }
$BT/apksigner sign --ks "$TANDA_KEYSTORE" --ks-key-alias tanda-privasi --ks-pass env:TANDA_KEYSTORE_PASSWORD --key-pass env:TANDA_KEYSTORE_PASSWORD --out Tanda-Privasi.apk build/aligned.apk
$BT/apksigner verify --verbose Tanda-Privasi.apk
$BT/aapt2 dump badging Tanda-Privasi.apk | head -5
ls -lh Tanda-Privasi.apk
