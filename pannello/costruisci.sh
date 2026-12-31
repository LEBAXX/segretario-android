#!/usr/bin/env bash
# Costruisce pannello.apk (Debian/Ubuntu).
# Serve: apt install aapt apksigner zipalign dalvik-exchange libandroid-23-java default-jdk-headless
# Uso: CHIAVE=/percorso/pannello.jks bash costruisci.sh [uscita.apk]
#   La chiave si crea al primo giro. Va conservata (fuori dal repo): senza la stessa
#   chiave Android non accetta gli aggiornamenti. Password: variabile CHIAVE_PASS.
set -euo pipefail
cd "$(dirname "$0")"
JAR=${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-23/android.jar}
USCITA=$(realpath -m "${1:-pannello.apk}")
CHIAVE=${CHIAVE:?indica il file della chiave di firma}
export CHIAVE_PASS=${CHIAVE_PASS:-pannello}
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
if [ ! -f "$CHIAVE" ]; then
  keytool -genkeypair -keystore "$CHIAVE" -storepass:env CHIAVE_PASS -alias pannello \
    -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Pannello"
fi
mkdir "$T/classi"
mkdir "$T/gen"
aapt package -f -m -J "$T/gen" -M AndroidManifest.xml -S res -I "$JAR"
javac -nowarn -source 8 -target 8 -bootclasspath "$JAR" -d "$T/classi" $(find src "$T/gen" -name '*.java')
dalvik-exchange --dex --min-sdk-version=26 --output="$T/classes.dex" "$T/classi"
aapt package -f -M AndroidManifest.xml -S res -A assets -I "$JAR" -F "$T/a.apk"
(cd "$T" && aapt add a.apk classes.dex >/dev/null)
zipalign -f 4 "$T/a.apk" "$T/b.apk"
apksigner sign --ks "$CHIAVE" --ks-pass env:CHIAVE_PASS --out "$USCITA" "$T/b.apk"
rm -f "$USCITA.idsig"
apksigner verify "$USCITA" && echo "Pronto: $USCITA"
