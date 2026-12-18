#!/usr/bin/env bash
# Builds EMIL-Risks-News.apk without Gradle. Needs ANDROID_HOME with platforms;android-34 and build-tools;34.0.0
set -euo pipefail
cd "$(dirname "$0")"
SDK=${ANDROID_HOME:-/opt/android}; BT=$SDK/build-tools/35.0.0; JAR=$SDK/platforms/android-34/android.jar
OUT=build; rm -rf $OUT; mkdir -p $OUT/res $OUT/classes $OUT/dex
cp ../data.json src/main/assets/data.json
cp ../ui/index.html src/main/assets/index.html
$BT/aapt2 compile --dir src/main/res -o $OUT/res/res.zip
$BT/aapt2 link -I $JAR --manifest src/main/AndroidManifest.xml -A src/main/assets -o $OUT/base.apk --java $OUT/gen $OUT/res/res.zip
javac -source 11 -target 11 -nowarn -classpath $JAR -d $OUT/classes $(find src/main/java $OUT/gen -name '*.java')
$BT/d8 --min-api 24 --lib $JAR --output $OUT/dex $(find $OUT/classes -name '*.class')
cp $OUT/base.apk $OUT/unsigned.apk
(cd $OUT/dex && zip -q ../unsigned.apk classes.dex)
$BT/zipalign -f -p 4 $OUT/unsigned.apk $OUT/aligned.apk
KS=${KEYSTORE:-$HOME/.emil-release.jks}
[ -f "$KS" ] || keytool -genkeypair -keystore "$KS" -alias emil -keyalg RSA -keysize 2048 -validity 10000 -storepass emilpass -keypass emilpass -dname "CN=EMIL Risks News" >/dev/null 2>&1
$BT/apksigner sign --ks "$KS" --ks-pass pass:emilpass --ks-key-alias emil --out $OUT/EMIL-Risks-News.apk $OUT/aligned.apk
$BT/apksigner verify --print-certs $OUT/EMIL-Risks-News.apk | head -2
ls -la $OUT/EMIL-Risks-News.apk
