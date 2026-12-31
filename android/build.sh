#!/bin/bash
set -e
export JAVA_HOME=$HOME/workspace/tools/android/jdk-17.0.21.1+2
export PATH=$JAVA_HOME/bin:$PATH
SDK=$HOME/workspace/tools/android/sdk
BT=$SDK/build-tools/34.0.0
JAR=$SDK/platforms/android-34/android.jar
cd "$(dirname "$0")"
rm -rf build && mkdir -p build/compiled build/classes build/dex
$BT/aapt2 compile --dir res -o build/compiled/res.zip
$BT/aapt2 link -o build/unsigned.apk -I $JAR --manifest AndroidManifest.xml --java build/gen --min-sdk-version 24 --target-sdk-version 34 --version-code 4 --version-name 1.0.3 build/compiled/res.zip
mkdir -p build/gen
javac -source 17 -target 17 -cp $JAR -d build/classes src/web/id/askstudio/watermark/MainActivity.java
$BT/d8 --lib $JAR --output build/dex build/classes/web/id/askstudio/watermark/*.class
cd build/dex && zip -q ../unsigned.apk classes.dex && cd ../..
$BT/zipalign -f 4 build/unsigned.apk build/aligned.apk
if [ ! -f release.keystore ]; then
  keytool -genkeypair -keystore release.keystore -alias watermark -keyalg RSA -keysize 2048 -validity 10000 -storepass "$(cat keystore-password.txt)" -keypass "$(cat keystore-password.txt)" -dname "CN=ASK Studio, O=ASK Studio, C=ID"
fi
$BT/apksigner sign --ks release.keystore --ks-pass "pass:$(cat keystore-password.txt)" --key-pass "pass:$(cat keystore-password.txt)" --out Tanda-Privasi.apk build/aligned.apk
$BT/apksigner verify --verbose Tanda-Privasi.apk
$BT/aapt2 dump badging Tanda-Privasi.apk | head -5
ls -lh Tanda-Privasi.apk
