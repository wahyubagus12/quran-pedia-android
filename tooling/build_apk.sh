#!/bin/bash
set -e
T=/tmp/t; P=/workspace/QuranPedia; OUT=/workspace/dist; mkdir -p $OUT $T/abuild/classes $T/abuild/dex
Q="$T/qemu-x86_64-static -L $T/x86lib"
JDK64=$T/xjd/jdk-17.0.21.1+2; JDK32=$T/tools/jdk-17.0.21.1+2
[ -f $T/libs/r8.jar ] || curl -sL -o $T/libs/r8.jar "https://dl.google.com/dl/android/maven2/com/android/tools/r8/8.7.18/r8-8.7.18.jar"
[ -f $T/qemu-x86_64-static ] || { echo NOQEMU; exit 2; }
[ -d $T/cp/appcompat ] || { echo NOCP; exit 2; }
cd $P/app/src/main
rm -rf $T/abuild/res.zip $T/abuild/gen
$Q $T/sdk/build-tools/34.0.0/aapt2 compile --dir res -o $T/abuild/res.zip
sed 's|<manifest xmlns:android="http://schemas.android.com/apk/res/android">|<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.quranpedia.android">|' AndroidManifest.xml > $T/abuild/AndroidManifest.xml
$Q $T/sdk/build-tools/34.0.0/aapt2 link -o $T/abuild/base.apk -I $T/sdk/platforms/android-34/android.jar --manifest $T/abuild/AndroidManifest.xml --java $T/abuild/gen --auto-add-overlay -A assets $T/abuild/res.zip
$Q $JDK64/bin/javac -d $T/abuild/classes $T/abuild/gen/com/quranpedia/android/R.java 2>&1 | head -3 || true
cd java
CP=$(ls $T/cp/*/classes.jar $T/cp/*.jar | tr '\n' ':')$T/sdk/platforms/android-34/android.jar:$T/abuild/classes:$T/kotlinc/lib/kotlin-stdlib.jar
$JDK32/bin/java -Xmx2g -cp $T/kotlinc/lib/kotlin-compiler.jar org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -jvm-target 17 -no-stdlib -classpath "$CP" -d $T/abuild/classes $(find . -name "*.kt") 2>&1 | grep "error:" | head -10 || true
[ -f $T/abuild/classes/com/quranpedia/android/MainActivity.class ] || { echo KOTLIN_FAILED; exit 3; }
rm -f $T/abuild/app.jar; (cd $T/abuild/classes && zip -qr $T/abuild/app.jar .)
cd $T/abuild; rm -rf dex; mkdir dex
JARS="$T/abuild/app.jar $(ls $T/cp/*/classes.jar | tr '\n' ' ') $T/cp/adhan.jar $T/cp/annotation.jar $T/cp/collection.jar $T/cp/coroutines.jar $T/cp/lc-common.jar $T/kotlinc/lib/kotlin-stdlib.jar"
$Q $JDK64/bin/java -Xmx3g -cp $T/libs/r8.jar com.android.tools.r8.D8 --release --min-api 24 --lib $T/sdk/platforms/android-34/android.jar --output dex $JARS > d8.log 2>&1 || { grep -iE "error|Caused by" d8.log | head -8; exit 4; }
ls -la dex/*.dex
cp base.apk unaligned.apk
(cd dex && zip -q -r ../unaligned.apk .)
$Q $T/sdk/build-tools/34.0.0/zipalign -f -p 4 unaligned.apk aligned.apk
$Q $JDK64/bin/java -Xmx1g -cp $T/sdk/build-tools/34.0.0/lib/apksigner.jar com.android.apksigner.ApkSignerTool sign --ks $P/keystore/quranpedia.jks --ks-pass pass:quranpedia --ks-key-alias quranpedia --key-pass pass:quranpedia --v2-signing-enabled true --v3-signing-enabled true --out "$OUT/Quran Pedia for Android_v1.0.apk" aligned.apk
$Q $JDK64/bin/java -Xmx1g -cp $T/sdk/build-tools/34.0.0/lib/apksigner.jar com.android.apksigner.ApkSignerTool verify --verbose "$OUT/Quran Pedia for Android_v1.0.apk" | head -8
$Q $T/sdk/build-tools/34.0.0/aapt2 dump badging "$OUT/Quran Pedia for Android_v1.0.apk" | head -6
ls -la "$OUT/Quran Pedia for Android_v1.0.apk"; echo BUILD_OK
