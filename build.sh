#!/bin/bash
# Builds and signs the APK with the free Android tools from the Ubuntu repository.
set -e; cd "$(dirname "$0")"; unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS; rm -rf o; mkdir -p o/c o/g
aapt2 compile --dir res -o o/res.zip
aapt2 link -o o/a.apk -I /usr/share/android-framework-res/framework-res.apk --manifest AndroidManifest.xml --java o/g o/res.zip
javac -nowarn -encoding UTF-8 -source 8 -target 8 -bootclasspath /usr/lib/android-sdk/platforms/android-23/android.jar -d o/c $(find src o/g -name '*.java') 2>&1 | grep -v -e '^Note' -e 'warning' || true
dalvik-exchange --dex --min-sdk-version=23 --output=o/classes.dex o/c
(cd o && zip -q a.apk classes.dex); zipalign -f 4 o/a.apk o/b.apk
[ -f key.jks ] || keytool -genkeypair -keystore key.jks -storepass mikrofon -keypass mikrofon -alias mic -keyalg RSA -keysize 3072 -validity 20000 -dname "CN=E.Z." 2>/dev/null
apksigner sign --ks key.jks --ks-pass pass:mikrofon --out Mikrofon.apk o/b.apk; apksigner verify -v --print-certs Mikrofon.apk | grep -i -e verif -e SHA-256
