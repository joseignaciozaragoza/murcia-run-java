#!/usr/bin/env bash
# Comprueba el contenido REAL del APK de diagnóstico y del AAB de publicación.
# Uso: verify-android-artifacts.sh <app-debug.apk> <app-release.aab>
set -uo pipefail
APK="$1"; AAB="$2"
APP_ID="ca-app-pub-8165768684421783~6395754357"
TMP="$(mktemp -d)"; trap 'rm -rf "$TMP"' EXIT
FAIL=0
check() { local label="$1"; shift; if "$@" >/dev/null 2>&1; then echo "OK     $label"; else echo "FALLO  $label"; FAIL=1; fi; }
has() { grep -aqF -- "$1" "${@:2}"; }

mkdir "$TMP/apk" "$TMP/aab"
unzip -q "$APK" -d "$TMP/apk" || exit 1
unzip -q "$AAB" -d "$TMP/aab" || exit 1
AAPT2="$(ls "${ANDROID_HOME:-$ANDROID_SDK_ROOT}"/build-tools/*/aapt2 | sort -V | tail -1)"
"$AAPT2" dump xmltree --file AndroidManifest.xml "$APK" > "$TMP/apk-manifest.txt" || exit 1

for pair in "APK:$TMP/apk-manifest.txt" "AAB:$TMP/aab/base/manifest/AndroidManifest.xml"; do
  name="${pair%%:*}"; file="${pair#*:}"
  check "$name manifiesto: App ID de MurciaRun" has "$APP_ID" "$file"
  check "$name manifiesto: meta-data APPLICATION_ID" has "com.google.android.gms.ads.APPLICATION_ID" "$file"
  check "$name manifiesto: permiso AD_ID" has "com.google.android.gms.permission.AD_ID" "$file"
  check "$name manifiesto: permiso INTERNET" has "android.permission.INTERNET" "$file"
done

"$AAPT2" dump badging "$APK" > "$TMP/badging.txt" || exit 1
check "APK versión 1.0.5 (versionCode 1057)" has "versionCode='1057' versionName='1.0.5'" "$TMP/badging.txt"
for value in 1057 1.0.5; do
  check "AAB manifiesto: $value" has "$value" "$TMP/aab/base/manifest/AndroidManifest.xml"
done

for pair in "APK:$TMP/apk:$TMP/apk" "AAB:$TMP/aab/base:$TMP/aab/base/dex"; do
  IFS=: read -r name root dex <<< "$pair"
  for class in com/getcapacitor/community/admob/AdMob com/google/android/gms/ads/MobileAds com/google/android/ump/UserMessagingPlatform; do
    check "$name código: $class" has "$class" "$dex"/classes*.dex
  done
  check "$name plugin registrado" has "com.getcapacitor.community.admob.AdMob" "$root/assets/capacitor.plugins.json"
  for asset in admob.bundle.js ads.js ads-config.js index.html; do
    check "$name web: $asset" test -s "$root/assets/public/$asset"
  done
  for unit in 6151269822 2452707129; do
    check "$name unidad oficial /$unit" has "ca-app-pub-8165768684421783/$unit" "$root/assets/public/ads-config.js"
  done
done

check "APK de diagnóstico: anuncios de PRUEBA activados" has "testMode: true" "$TMP/apk/assets/public/ads-config.js"
check "AAB de publicación: anuncios de prueba desactivados" has "testMode: false" "$TMP/aab/base/assets/public/ads-config.js"
exit $FAIL
