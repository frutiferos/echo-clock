#!/bin/bash
# Needs: aapt apksigner zipalign dalvik-exchange android-sdk-platform-23 and a JDK (Ubuntu packages)
# Signs with key.jks. The password is read from key.pass; both are made on the first build.
set -e
cd "$(dirname "$0")"
J=/usr/lib/android-sdk/platforms/android-23/android.jar
rm -rf out; mkdir -p out/gen out/cls
[ -f key.pass ] || (umask 077; head -c 18 /dev/urandom | base64 > key.pass)
[ -f key.jks ] || keytool -genkeypair -keystore key.jks -storepass:file key.pass -alias k -keyalg RSA -keysize 2048 -sigalg SHA256withRSA -startdate -365d -validity 12000 -dname CN=EchoClock
aapt package -f -m -J out/gen -M AndroidManifest.xml -S res -A assets -I $J -F out/a.apk
javac -nowarn -source 8 -target 8 -bootclasspath $J -d out/cls $(find src out/gen -name '*.java')
dalvik-exchange --dex --min-sdk-version=21 --output=out/classes.dex out/cls
(cd out && aapt add a.apk classes.dex)
zipalign -f 4 out/a.apk out/b.apk
apksigner sign --ks key.jks --ks-pass file:key.pass --min-sdk-version 21 --v3-signing-enabled false --out EchoClock.apk out/b.apk
apksigner verify -v --min-sdk-version 21 EchoClock.apk
