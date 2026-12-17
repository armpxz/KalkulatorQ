#!/bin/bash
# Build APK KalkulatorQ tanpa Gradle: aapt2 + javac + d8 + zipalign + apksigner
# Butuh: JDK 17 dan Android SDK (platform + build-tools).
# Lokasi bisa diatur lewat variabel lingkungan JAVA_HOME dan ANDROID_HOME.
set -euo pipefail
cd "$(dirname "$0")"

# --- JDK ---
if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/javac" ]; then
  export PATH="$JAVA_HOME/bin:$PATH"
elif [ -x "$HOME/workspace/jdk17/bin/javac" ]; then
  export JAVA_HOME="$HOME/workspace/jdk17"
  export PATH="$JAVA_HOME/bin:$PATH"
fi
command -v javac >/dev/null || { echo "javac tidak ditemukan. Pasang JDK 17 dan atur JAVA_HOME."; exit 1; }

# --- Android SDK ---
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/workspace/android-sdk}}"
[ -d "$SDK" ] || { echo "Android SDK tidak ditemukan di $SDK. Atur ANDROID_HOME."; exit 1; }

# build-tools & platform: pakai versi tertinggi yang terpasang
BT="$(ls -d "$SDK"/build-tools/*/ 2>/dev/null | sort -V | tail -1)"
BT="${BT%/}"
[ -n "${BT:-}" ] && [ -x "$BT/aapt2" ] || { echo "build-tools tidak ditemukan di $SDK/build-tools"; exit 1; }
ANDROID_JAR="$(ls "$SDK"/platforms/android-*/android.jar 2>/dev/null | sort -V | tail -1)"
[ -n "${ANDROID_JAR:-}" ] && [ -f "$ANDROID_JAR" ] || { echo "android.jar tidak ditemukan di $SDK/platforms"; exit 1; }
TARGET_SDK="$(basename "$(dirname "$ANDROID_JAR")" | sed 's/android-//')"

echo "JDK        : $(javac -version 2>&1)"
echo "SDK        : $SDK"
echo "build-tools: $BT"
echo "android.jar: $ANDROID_JAR (target SDK $TARGET_SDK)"

APP="app/src/main"
OUT="build"
rm -rf "$OUT"
mkdir -p "$OUT/classes" "$OUT/dex"

echo "== aapt2 compile resources"
"$BT/aapt2" compile --dir "$APP/res" -o "$OUT/res.zip"

echo "== aapt2 link"
"$BT/aapt2" link -o "$OUT/app-unsigned.apk" \
  -I "$ANDROID_JAR" \
  --manifest "$APP/AndroidManifest.xml" \
  -A "$APP/assets" \
  --version-code 6 --version-name "1.1.2" \
  --min-sdk-version 24 --target-sdk-version "$TARGET_SDK" \
  "$OUT/res.zip"

echo "== javac"
javac -encoding UTF-8 -source 17 -target 17 -cp "$ANDROID_JAR" -d "$OUT/classes" \
  "$APP"/java/com/kalkulatorq/app/*.java

echo "== d8"
"$BT/d8" --lib "$ANDROID_JAR" --min-api 24 --output "$OUT/dex" \
  $(find "$OUT/classes" -name '*.class')

echo "== masukkan classes.dex"
(cd "$OUT/dex" && zip -q ../app-unsigned.apk classes.dex)

echo "== zipalign"
"$BT/zipalign" -p -f 4 "$OUT/app-unsigned.apk" "$OUT/app-aligned.apk"

# Keystore khusus KalkulatorQ, dibuat saat build pertama dan dipakai ulang
# untuk build berikutnya supaya APK baru bisa menimpa versi lama.
# Jangan unggah keystore ke GitHub / mana pun.
KS_PASS="${KS_PASS:-}"
if [ -z "$KS_PASS" ]; then
  echo "Atur variabel lingkungan KS_PASS (kata sandi keystore lokalmu) sebelum build." >&2
  echo "Contoh: KS_PASS='kata-sandi-keystore' ./build.sh" >&2
  exit 1
fi
if [ ! -f keystore.jks ]; then
  echo "== buat keystore baru"
  keytool -genkeypair -keystore keystore.jks -alias kalkulatorq \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass "$KS_PASS" -keypass "$KS_PASS" \
    -dname "CN=KalkulatorQ, OU=Personal, O=Personal, L=Indonesia, C=ID"
fi

echo "== apksigner"
"$BT/apksigner" sign --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true \
  --ks keystore.jks --ks-pass "pass:$KS_PASS" \
  --key-pass "pass:$KS_PASS" --ks-key-alias kalkulatorq \
  --out "KalkulatorQ.apk" "$OUT/app-aligned.apk"

echo "== verifikasi"
"$BT/apksigner" verify --verbose "KalkulatorQ.apk"
"$BT/aapt2" dump badging "KalkulatorQ.apk" | head -6 || true
ls -lh "KalkulatorQ.apk"
echo "SELESAI: KalkulatorQ.apk"
