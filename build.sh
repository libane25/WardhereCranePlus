#!/bin/bash
set -e
export JAVA_HOME=$HOME/workspace/tools/jdk-17.0.21.1+2; export PATH=$JAVA_HOME/bin:$PATH
BT=$HOME/workspace/tools/android/android-15; AJAR=$HOME/workspace/tools/android/android-35/android.jar
cd $HOME/workspace/wardhere-crane-plus
rm -rf build && mkdir -p build/classes build/dex build/compiled
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath $AJAR -cp ../wardhere-crane/archive-lsposed/libs/libxposed-api-101.jar -d build/classes $(find src -name '*.java')
$BT/d8 --lib $AJAR --min-api 31 --output build/dex $(find build/classes -name '*.class')
$BT/aapt2 compile --dir res -o build/compiled
$BT/aapt2 link -o build/unsigned.apk -I $AJAR --manifest AndroidManifest.xml build/compiled/*.flat
cd build/dex && zip -q ../unsigned.apk classes.dex && cd ../..
cd meta && zip -qr ../build/unsigned.apk META-INF && cd ..
python3 - <<'PY'
import zipfile,shutil
src='build/unsigned.apk';dst='build/repacked.apk'
zin=zipfile.ZipFile(src);zout=zipfile.ZipFile(dst,'w')
for i in zin.infolist():
 zi=zipfile.ZipInfo(i.filename,i.date_time);zi.compress_type=zipfile.ZIP_STORED if i.filename=='resources.arsc' else zipfile.ZIP_DEFLATED;zi.external_attr=i.external_attr
 zout.writestr(zi,zin.read(i.filename))
zout.close();shutil.move(dst,src)
PY
$BT/zipalign -f -p 4 build/unsigned.apk build/aligned.apk
mkdir -p $HOME/workspace/your_files/backups
$BT/apksigner sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android --out $HOME/workspace/your_files/WardhereCranePlus-v0.2.0-test.apk build/aligned.apk
$BT/apksigner verify --verbose $HOME/workspace/your_files/WardhereCranePlus-v0.2.0-test.apk
$BT/aapt dump badging $HOME/workspace/your_files/WardhereCranePlus-v0.2.0-test.apk | head -4
unzip -l $HOME/workspace/your_files/WardhereCranePlus-v0.2.0-test.apk
sha256sum $HOME/workspace/your_files/WardhereCranePlus-v0.2.0-test.apk $HOME/workspace/your_files/WardhereSuite-v1.1.0-hardened.apk
ls -lh $HOME/workspace/your_files/WardhereCranePlus-v0.2.0-test.apk
