#!/bin/bash
# Full bootstrap + build + sign for Quran Pedia (aarch64 sandbox, manual toolchain).
set -x
T=/tmp/t; P=/workspace/QuranPedia; OUT=$P/releases; DIST=/workspace/dist
mkdir -p $T/tools $T/libs $T/x86lib/lib64 $T/x86lib/lib/x86_64-linux-gnu $T/cp $T/abuild/classes $T/abuild/dex $OUT $DIST
LOG=/workspace/build_final.log; : > $LOG; exec >> $LOG 2>&1
cd $T/tools
[ -d $T/tools/jdk-17.0.21.1+2 ] || { curl -sL -o jA.tar.gz "https://api.adoptium.net/v3/binary/latest/17/ga/linux/aarch64/jdk/hotspot/normal/eclipse"; tar xzf jA.tar.gz; }
[ -d $T/xjd/jdk-17.0.21.1+2 ] || { curl -sL -o jX.tar.gz "https://api.adoptium.net/v3/binary/latest/17/ga/linux/x64/jdk/hotspot/normal/eclipse"; mkdir -p $T/xjd; tar xzf jX.tar.gz -C $T/xjd; }
[ -d $T/kotlinc ] || { curl -sL -o k.zip "https://github.com/JetBrains/kotlin/releases/download/v2.0.21/kotlin-compiler-2.0.21.zip"; unzip -q k.zip -d $T; }
[ -f $T/qemu-x86_64-static ] || curl -sL -o q.deb "http://ftp.debian.org/debian/pool/main/q/qemu/qemu-user-static_7.2+dfsg-7+deb12u18+b3_arm64.deb"
[ -f $T/x86lib/libc.so.6 ] || curl -sL -o l.deb "http://ftp.debian.org/debian/pool/main/g/glibc/libc6_2.36-9+deb12u14_amd64.deb"
[ -f $T/x86lib/libgcc_s.so.1 ] || curl -sL -o g.deb "http://ftp.debian.org/debian/pool/main/g/gcc-12/libgcc-s1_12.2.0-14+deb12u1_amd64.deb"
[ -f $T/x86lib/libstdc++.so.6 ] || curl -sL -o s.deb "http://ftp.debian.org/debian/pool/main/g/gcc-12/libstdc++6_12.2.0-14+deb12u1_amd64.deb"
[ -f $T/cmdline.zip ] || curl -sL -o $T/cmdline.zip "https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip"
python3 - <<'PY'
import tarfile,io,os
os.makedirs('/tmp/t/x86lib/lib64',exist_ok=True); os.makedirs('/tmp/t/x86lib/lib/x86_64-linux-gnu',exist_ok=True)
def ex(deb, want):
    p='/tmp/t/tools/'+deb
    if not os.path.exists(p): return
    d=open(p,'rb').read(); off=8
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
chmod +x $T/qemu-x86_64-static $T/x86lib/*.so* 2>/dev/null
cp -f $T/x86lib/*.so* $T/x86lib/lib/x86_64-linux-gnu/ 2>/dev/null
cp -f $T/x86lib/lib64/ld-linux-x86-64.so.2 $T/x86lib/ 2>/dev/null
[ -d $T/sdk/cmdline-tools/latest ] || { mkdir -p $T/sdk/cmdline-tools; unzip -q $T/cmdline.zip -d $T/sdk/cmdline-tools; mv $T/sdk/cmdline-tools/cmdline-tools $T/sdk/cmdline-tools/latest; }
J=$T/tools/jdk-17.0.21.1+2; export JAVA_HOME=$J; export PATH=$J/bin:$PATH
[ -d $T/sdk/platforms/android-35 ] || { yes | $T/sdk/cmdline-tools/latest/bin/sdkmanager --sdk_root=$T/sdk --licenses >/dev/null 2>&1; $T/sdk/cmdline-tools/latest/bin/sdkmanager --sdk_root=$T/sdk "platforms;android-35" "build-tools;34.0.0" >/dev/null 2>&1; }
PLAT=$T/sdk/platforms/android-35/android.jar; [ -f $PLAT ] || PLAT=$T/sdk/platforms/android-34/android.jar
G="https://dl.google.com/dl/android/maven2"; cd $T/libs
d(){ curl -sL -o "$2" "$1"; }
for spec in \
 "$G/androidx/appcompat/appcompat/1.7.0/appcompat-1.7.0.aar appcompat.aar" \
 "$G/androidx/core/core/1.13.1/core-1.13.1.aar core.aar" \
 "$G/androidx/core/core-ktx/1.13.1/core-ktx-1.13.1.aar corektx.aar" \
 "$G/com/google/android/material/material/1.12.0/material-1.12.0.aar material.aar" \
 "$G/androidx/fragment/fragment/1.8.4/fragment-1.8.4.aar fragment.aar" \
 "$G/androidx/activity/activity/1.9.2/activity-1.9.2.aar activity.aar" \
 "$G/androidx/lifecycle/lifecycle-runtime-android/2.8.6/lifecycle-runtime-android-2.8.6.aar lc-runtime.aar" \
 "$G/androidx/lifecycle/lifecycle-runtime-ktx-android/2.8.6/lifecycle-runtime-ktx-android-2.8.6.aar lc-runtime-ktx.aar" \
 "$G/androidx/lifecycle/lifecycle-viewmodel-android/2.8.6/lifecycle-viewmodel-android-2.8.6.aar lc-vm.aar" \
 "$G/androidx/lifecycle/lifecycle-viewmodel-savedstate/2.8.6/lifecycle-viewmodel-savedstate-2.8.6.aar lc-vms.aar" \
 "$G/androidx/lifecycle/lifecycle-common-jvm/2.8.6/lifecycle-common-jvm-2.8.6.jar lc-common.jar" \
 "$G/androidx/savedstate/savedstate/1.2.1/savedstate-1.2.1.aar savedstate.aar" \
 "$G/androidx/annotation/annotation-jvm/1.8.0/annotation-jvm-1.8.0.jar annotation.jar" \
 "$G/androidx/collection/collection-jvm/1.4.2/collection-jvm-1.4.2.jar collection.jar" \
 "$G/androidx/customview/customview/1.1.0/customview-1.1.0.aar customview.aar" \
 "$G/androidx/drawerlayout/drawerlayout/1.1.1/drawerlayout-1.1.1.aar drawerlayout.aar" \
 "https://repo1.maven.org/maven2/org/jetbrains/kotlinx/kotlinx-coroutines-core-jvm/1.9.0/kotlinx-coroutines-core-jvm-1.9.0.jar coroutines.jar" \
 "https://repo1.maven.org/maven2/com/batoulapps/adhan/adhan/1.2.0/adhan-1.2.0.jar adhan.jar" ; do set -- $spec; [ -f "$2" ] || d "$1" "$2"; done
for a in *.aar; do n="${a%.aar}"; mkdir -p "$T/cp/$n"; unzip -oq "$a" classes.jar -d "$T/cp/$n" || true; done
cp -f *.jar $T/cp/
Q="$T/qemu-x86_64-static -L $T/x86lib"; JDK64=$T/xjd/jdk-17.0.21.1+2; BT=$T/sdk/build-tools/34.0.0
cd $P/app/src/main; rm -rf $T/abuild/res.zip $T/abuild/gen $T/abuild/classes; mkdir -p $T/abuild/classes
$Q $BT/aapt2 compile --dir res -o $T/abuild/res.zip
sed 's|<manifest xmlns:android="http://schemas.android.com/apk/res/android"|<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.quranpedia.android"|' AndroidManifest.xml > $T/abuild/AndroidManifest.xml
$Q $BT/aapt2 link -o $T/abuild/base.apk -I $PLAT --manifest $T/abuild/AndroidManifest.xml --java $T/abuild/gen --auto-add-overlay -A assets $T/abuild/res.zip
$Q $JDK64/bin/javac -d $T/abuild/classes $T/abuild/gen/com/quranpedia/android/R.java || true
cd java
CP=$(ls $T/cp/*/classes.jar $T/cp/*.jar | tr '\n' ':')$PLAT:$T/abuild/classes:$T/kotlinc/lib/kotlin-stdlib.jar
$J/bin/java -Xmx2g -cp $T/kotlinc/lib/kotlin-compiler.jar org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -jvm-target 17 -no-stdlib -classpath "$CP" -d $T/abuild/classes $(find . -name "*.kt") 2>&1 | grep "error:" | head -10 || true
[ -f $T/abuild/classes/com/quranpedia/android/MainActivity.class ] || { echo KOTLIN_FAILED; exit 3; }
rm -f $T/abuild/app.jar; (cd $T/abuild/classes && zip -qr $T/abuild/app.jar .)
cd $T/abuild; rm -rf dex; mkdir dex
JARS="$T/abuild/app.jar $(ls $T/cp/*/classes.jar | tr '\n' ' ') $T/cp/adhan.jar $T/cp/annotation.jar $T/cp/collection.jar $T/cp/coroutines.jar $T/cp/lc-common.jar $T/kotlinc/lib/kotlin-stdlib.jar"
$J/bin/java -Xmx3g -cp $BT/lib/d8.jar com.android.tools.r8.D8 --release --min-api 24 --lib $PLAT --output dex $JARS
[ -f dex/classes.dex ] || { echo D8_FAILED; exit 4; }
cp base.apk unaligned.apk
(cd dex && zip -q -r -0 ../unaligned.apk classes.dex)
rm -f aligned.apk
$Q $BT/zipalign -f -p 4 unaligned.apk aligned.apk
rm -f "$OUT/Quran Pedia for Android_v1.0.apk"
$JDK64/bin/java -Xmx1g -cp $BT/lib/apksigner.jar com.android.apksigner.ApkSignerTool sign --ks $P/keystore/quranpedia.jks --ks-pass pass:quranpedia --ks-key-alias quranpedia --key-pass pass:quranpedia --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true --min-sdk-version 24 --out "$OUT/Quran Pedia for Android_v1.0.apk" aligned.apk
cp -f "$OUT/Quran Pedia for Android_v1.0.apk" "$DIST/Quran Pedia for Android_v1.0.apk"
rm -f "$OUT/Quran Pedia for Android_v1.0.apk.idsig" "$DIST/Quran Pedia for Android_v1.0.apk.idsig"
$JDK64/bin/java -Xmx1g -cp $BT/lib/apksigner.jar com.android.apksigner.ApkSignerTool verify --verbose "$OUT/Quran Pedia for Android_v1.0.apk" | head -6
$Q $BT/aapt2 dump badging "$OUT/Quran Pedia for Android_v1.0.apk" | head -4
unzip -v "$OUT/Quran Pedia for Android_v1.0.apk" | grep resources.arsc
cd /workspace && rm -f QuranPedia-Project-v1.0.zip && zip -qr QuranPedia-Project-v1.0.zip QuranPedia -x "QuranPedia/releases/*"
ls -la "$OUT/Quran Pedia for Android_v1.0.apk" /workspace/QuranPedia-Project-v1.0.zip
echo BUILD_FINAL_OK
