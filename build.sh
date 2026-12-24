#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
cd "$ROOT"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [[ -z "$SDK" ]]; then echo "ANDROID_HOME/ANDROID_SDK_ROOT is not set" >&2; exit 1; fi
BT="$SDK/build-tools/35.0.0"
AJAR="$SDK/platforms/android-35/android.jar"
API="${XPOSED_API_JAR:-$ROOT/libs/libxposed-api-101.jar}"
for f in "$BT/aapt2" "$BT/d8" "$BT/zipalign" "$BT/apksigner" "$AJAR" "$API"; do
  [[ -f "$f" ]] || { echo "Missing build dependency: $f" >&2; exit 1; }
done
rm -rf app/build
mkdir -p app/build/classes app/build/dex app/build/compiled
echo "Java files:"; find src -name '*.java'
javac -version
if ! find src -name '*.java' -print0 | xargs -0 javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$AJAR" -cp "$API" -d app/build/classes 2>javac.log; then
  cat javac.log
  head -n 40 javac.log | while IFS= read -r line; do echo "::error::$line"; done
  exit 1
fi
cat javac.log || true
"$BT/d8" --lib "$AJAR" --min-api 31 --output app/build/dex $(find app/build/classes -name '*.class')
"$BT/aapt2" compile --dir res -o app/build/compiled
"$BT/aapt2" link -o app/build/unsigned.apk -I "$AJAR" --manifest AndroidManifest.xml app/build/compiled/*.flat
(cd app/build/dex && zip -q ../unsigned.apk classes.dex)
if [[ -d META-INF ]]; then
  zip -qr app/build/unsigned.apk META-INF
elif [[ -d meta/META-INF ]]; then
  (cd meta && zip -qr "$ROOT/app/build/unsigned.apk" META-INF)
fi
python3 - <<'PYEOF'
import zipfile, os
src='app/build/unsigned.apk'; dst='app/build/repacked.apk'
with zipfile.ZipFile(src) as zin, zipfile.ZipFile(dst,'w') as zout:
    for item in zin.infolist():
        info=zipfile.ZipInfo(item.filename,item.date_time)
        info.compress_type=zipfile.ZIP_STORED if item.filename=='resources.arsc' else zipfile.ZIP_DEFLATED
        info.external_attr=item.external_attr
        zout.writestr(info,zin.read(item.filename))
os.replace(dst,src)
PYEOF
"$BT/zipalign" -f -p 4 app/build/unsigned.apk app/build/aligned.apk
if [[ ! -f debug.keystore ]]; then
  keytool -genkeypair -v -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
fi
"$BT/apksigner" sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android --out app/build/WardhereCranePlus.apk app/build/aligned.apk
"$BT/apksigner" verify --verbose app/build/WardhereCranePlus.apk
"$BT/aapt" dump badging app/build/WardhereCranePlus.apk | head -4
sha256sum app/build/WardhereCranePlus.apk
