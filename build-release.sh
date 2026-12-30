#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_BUILD_TOOLS:?Set to Android SDK build-tools/35.0.0 directory}"
: "${ANDROID_PLATFORM_JAR:?Set to Android 35 android.jar}"
BT="$ANDROID_BUILD_TOOLS"; PL="$ANDROID_PLATFORM_JAR"; ECJ="${ECJ_JAR:?Set to Eclipse ECJ 3.40.0 jar}" 
mkdir -p build/gen build/classes build/dex
rm -rf build/gen/* build/classes/* build/dex/*
# Plain aapt2 needs a package in the temporary manifest; AGP derives it from namespace.
sed 's|<manifest xmlns:android=|<manifest package="app.watt.charging" xmlns:android=|' app/src/main/AndroidManifest.xml > build/AndroidManifest.xml
"$BT/aapt2" compile --dir app/src/main/res -o build/res.zip
"$BT/aapt2" link -I "$PL" --manifest build/AndroidManifest.xml --min-sdk-version 31 --target-sdk-version 35 --version-code 1 --version-name 1.0 --java build/gen -o build/base.apk build/res.zip
java -jar "$ECJ" -source 8 -target 8 -proc:none -bootclasspath "$PL:$BT/core-lambda-stubs.jar" -d build/classes $(find app/src/main/java build/gen -name '*.java')
"$BT/d8" --min-api 31 --lib "$PL" --output build/dex $(find build/classes -name '*.class')
(cd build/dex; zip -q -j ../base.apk classes.dex)
"$BT/zipalign" -f -p 4 build/base.apk build/aligned.apk
if [[ ! -f release-signing.jks ]]; then
  umask 077
  python3 -c "import secrets; print(secrets.token_urlsafe(32))" > release-signing-password.txt
  keytool -genkeypair -keystore release-signing.jks -storepass:file release-signing-password.txt -keypass:file release-signing-password.txt -alias watt -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=Watt Release'
fi
"$BT/apksigner" sign --ks release-signing.jks --ks-key-alias watt --ks-pass file:release-signing-password.txt --out Watt-1.0.apk build/aligned.apk
"$BT/apksigner" verify --verbose --print-certs Watt-1.0.apk
