#!/bin/bash
# Single-shot build: bootstrap toolchain into /tmp/t then compile, dex, sign APK into /workspace/dist
set -x
T=/tmp/t; P=/workspace/QuranPedia; OUT=/workspace/dist; LOG=$OUT/build.log
mkdir -p $OUT $T/tools $T/libs $T/x86lib/lib64 $T/x86lib/lib/x86_64-linux-gnu $T/cp $T/abuild/classes $T/abuild/dex
: > $LOG
exec >> $LOG 2>&1
cd $T/tools
curl -sL -o jA.tar.gz "https://api.adoptium.net/v3/binary/latest/17/ga/linux/aarch64/jdk/hotspot/normal/eclipse"; tar xzf jA.tar.gz
curl -sL -o jX.tar.gz "https://api.adoptium.net/v3/binary/latest/17/ga/linux/x64/jdk/hotspot/normal/eclipse"; mkdir -p $T/xjd; tar xzf jX.tar.gz -C $T/xjd
curl -sL -o k.zip "https://github.com/JetBrains/kotlin/releases/download/v2.0.21/kotlin-compiler-2.0.21.zip"; unzip -q k.zip -d $T
curl -sL -o q.deb "http://ftp.debian.org/debian/pool/main/q/qemu/qemu-user-static_7.2+dfsg-7+deb12u18+b3_arm64.deb"
curl -sL -o l.deb "http://ftp.debian.org/debian/pool/main/g/glibc/libc6_2.36-9+deb12u14_amd64.deb"
curl -sL -o g.deb "http://ftp.debian.org/debian/pool/main/g/gcc-12/libgcc-s1_12.2.0-14+deb12u1_amd64.deb"
curl -sL -o s.deb "http://ftp.debian.org/debian/pool/main/g/gcc-12/libstdc++6_12.2.0-14+deb12u1_amd64.deb"
curl -sL -o c.zip "https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip"; mkdir -p $T/sdk/cmdline-tools; unzip -q c.zip -d $T; mv $T/cmdline-tools $T/sdk/cmdline-tools/latest
python3 - <<'PY'
import tarfile,io,os
os.makedirs('/tmp/t/x86lib/lib64',exist_ok=True); os.makedirs('/tmp/t/x86lib/lib/x86_64-linux-gnu',exist_ok=True)
def ex(deb, want):
    d=open('/tmp/t/tools/'+deb,'rb').read(); off=8
    while off+60<=len(d):
        h=d[off:off+60]; name=h[:16].decode().strip()
        try: size=int(h[48:58])
        except: break
        body=d[off+60:off+60+size]
        if name.startswith('data.tar'):
            tf=tarfile.open(fileobj=io.BytesIO(body),mode='r:*')
            for m in tf.getmembers():
                b=os.path.basename(m.name)
                if m.isfile() and b in want:
                    open('/tmp/t/'+want[b],'wb').write(tf.extractfile(m).read())
        off+=60+size+(size%2)
ex('q.deb',{'qemu-x86_64-static':'qemu-x86_64-static'})
ex('l.deb',{'ld-linux-x86-64.so.2':'x86lib/lib64/ld-linux-x86-64.so.2','libc.so.6':'x86lib/libc.so.6','libm.so.6':'x86lib/libm.so.6','libdl.so.2':'x86lib/libdl.so.2','libpthread.so.0':'x86lib/libpthread.so.0','librt.so.1':'x86lib/librt.so.1'})
ex('g.deb',{'libgcc_s.so.1':'x86lib/libgcc_s.so.1'})
ex('s.deb',{'libstdc++.so.6.0.30':'x86lib/libstdc++.so.6'})
PY
chmod +x $T/qemu-x86_64-static $T/x86lib/*.so*
cp -f $T/x86lib/*.so* $T/x86lib/lib/x86_64-linux-gnu/
cp -f $T/x86lib/lib64/ld-linux-x86-64.so.2 $T/x86lib/
J=$T/tools/jdk-17.0.21.1+2; export JAVA_HOME=$J; export PATH=$J/bin:$PATH
yes | $T/sdk/cmdline-tools/latest/bin/sdkmanager --sdk_root=$T/sdk --licenses >/dev/null 2>&1
$T/sdk/cmdline-tools/latest/bin/sdkmanager --sdk_root=$T/sdk "platforms;android-34" "build-tools;34.0.0" >/dev/null 2>&1
G="https://dl.google.com/dl/android/maven2"; cd $T/libs
d(){ curl -sL -o "$2" "$1"; }
d "$G/androidx/appcompat/appcompat/1.7.0/appcompat-1.7.0.aar" appcompat.aar
d "$G/androidx/core/core/1.13.1/core-1.13.1.aar" core.aar
d "$G/androidx/core/core-ktx/1.13.1/core-ktx-1.13.1.aar" corektx.aar
d "$G/com/google/android/material/material/1.12.0/material-1.12.0.aar" material.aar
d "$G/androidx/fragment/fragment/1.8.4/fragment-1.8.4.aar" fragment.aar
d "$G/androidx/activity/activity/1.9.2/activity-1.9.2.aar" activity.aar
d "$G/androidx/lifecycle/lifecycle-runtime-android/2.8.6/lifecycle-runtime-android-2.8.6.aar" lc-runtime.aar
d "$G/androidx/lifecycle/lifecycle-runtime-ktx-android/2.8.6/lifecycle-runtime-ktx-android-2.8.6.aar" lc-runtime-ktx.aar
d "$G/androidx/lifecycle/lifecycle-viewmodel-android/2.8.6/lifecycle-viewmodel-android-2.8.6.aar" lc-vm.aar
d "$G/androidx/lifecycle/lifecycle-viewmodel-savedstate/2.8.6/lifecycle-viewmodel-savedstate-2.8.6.aar" lc-vms.aar
d "$G/androidx/lifecycle/lifecycle-common-jvm/2.8.6/lifecycle-common-jvm-2.8.6.jar" lc-common.jar
d "$G/androidx/savedstate/savedstate/1.2.1/savedstate-1.2.1.aar" savedstate.aar
d "$G/androidx/annotation/annotation-jvm/1.8.0/annotation-jvm-1.8.0.jar" annotation.jar
d "$G/androidx/collection/collection-jvm/1.4.2/collection-jvm-1.4.2.jar" collection.jar
d "$G/androidx/customview/customview/1.1.0/customview-1.1.0.aar" customview.aar
d "$G/androidx/drawerlayout/drawerlayout/1.1.1/drawerlayout-1.1.1.aar" drawerlayout.aar
d "https://repo1.maven.org/maven2/org/jetbrains/kotlinx/kotlinx-coroutines-core-jvm/1.9.0/kotlinx-coroutines-core-jvm-1.9.0.jar" coroutines.jar
d "https://repo1.maven.org/maven2/com/batoulapps/adhan/adhan/1.2.0/adhan-1.2.0.jar" adhan.jar
for a in *.aar; do n="${a%.aar}"; mkdir -p "$T/cp/$n"; unzip -oq "$a" classes.jar -d "$T/cp/$n" || true; done
cp -f *.jar $T/cp/
Q="$T/qemu-x86_64-static -L $T/x86lib"; JDK64=$T/xjd/jdk-17.0.21.1+2
cd $P/app/src/main
rm -rf $T/abuild/res.zip $T/abuild/gen
$Q $T/sdk/build-tools/34.0.0/aapt2 compile --dir res -o $T/abuild/res.zip
sed 's|<manifest xmlns:android="http://schemas.android.com/apk/res/android">|<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.quranpedia.android">|' AndroidManifest.xml > $T/abuild/AndroidManifest.xml
$Q $T/sdk/build-tools/34.0.0/aapt2 link -o $T/abuild/base.apk -I $T/sdk/platforms/android-34/android.jar --manifest $T/abuild/AndroidManifest.xml --java $T/abuild/gen --auto-add-overlay -A assets $T/abuild/res.zip
$Q $JDK64/bin/javac -d $T/abuild/classes $T/abuild/gen/com/quranpedia/android/R.java || true
cd java
CP=$(ls $T/cp/*/classes.jar $T/cp/*.jar | tr '\n' ':')$T/sdk/platforms/android-34/android.jar:$T/abuild/classes:$T/kotlinc/lib/kotlin-stdlib.jar
$J/bin/java -Xmx2g -cp $T/kotlinc/lib/kotlin-compiler.jar org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -jvm-target 17 -no-stdlib -classpath "$CP" -d $T/abuild/classes $(find . -name "*.kt") | grep "error:" | head -10 || true
[ -f $T/abuild/classes/com/quranpedia/android/MainActivity.class ] || { echo KOTLIN_FAILED; exit 3; }
rm -f $T/abuild/app.jar; (cd $T/abuild/classes && zip -qr $T/abuild/app.jar .)
cd $T/abuild; rm -rf dex; mkdir dex
for attempt in $(seq 1 60); do
  rm -rf dex; mkdir dex
  JARS="$T/abuild/app.jar $(ls $T/cp/*/classes.jar | tr '\n' ' ') $T/cp/adhan.jar $T/cp/annotation.jar $T/cp/collection.jar $T/cp/coroutines.jar $T/cp/lc-common.jar $T/kotlinc/lib/kotlin-stdlib.jar"
  $J/bin/java -Xmx3g -cp $T/sdk/build-tools/34.0.0/lib/d8.jar com.android.tools.r8.D8 --release --min-api 24 --lib $T/sdk/platforms/android-34/android.jar --output dex $JARS > d8.log 2>&1 && { echo D8_OK; break; }
  BAD=$(grep -oE "Error in [^:]+:[^ ]+" d8.log | head -1)
  [ -z "$BAD" ] && { tail -5 d8.log; exit 4; }
  JAR=$(echo "$BAD" | sed 's|Error in ||; s|:.*||'); ENT=$(echo "$BAD" | sed 's|.*jar:||')
  echo "STRIP $JAR :: $ENT"
  zip -qd "$JAR" "$ENT"
done
ls -la dex/
cp base.apk unaligned.apk
(cd dex && zip -q -r ../unaligned.apk .)
$Q $T/sdk/build-tools/34.0.0/zipalign -f -p 4 unaligned.apk aligned.apk
$JDK64/bin/java -Xmx1g -cp $T/sdk/build-tools/34.0.0/lib/apksigner.jar com.android.apksigner.ApkSignerTool sign --ks $P/keystore/quranpedia.jks --ks-pass pass:quranpedia --ks-key-alias quranpedia --key-pass pass:quranpedia --v2-signing-enabled true --v3-signing-enabled true --out "$OUT/Quran Pedia for Android_v1.0.apk" aligned.apk
$JDK64/bin/java -Xmx1g -cp $T/sdk/build-tools/34.0.0/lib/apksigner.jar com.android.apksigner.ApkSignerTool verify --verbose "$OUT/Quran Pedia for Android_v1.0.apk" | head -6
$Q $T/sdk/build-tools/34.0.0/aapt2 dump badging "$OUT/Quran Pedia for Android_v1.0.apk" | head -6
ls -la "$OUT/Quran Pedia for Android_v1.0.apk"
echo BUILD_OK
