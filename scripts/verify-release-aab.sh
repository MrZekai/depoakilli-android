#!/usr/bin/env bash
set -euo pipefail

AAB="${1:-app/build/outputs/bundle/release/app-release.aab}"
APK="${2:-app/build/outputs/apk/release/app-release.apk}"
OUT="release-verification"
BUNDLETOOL_VERSION="1.18.3"
BUNDLETOOL_SHA256="a099cfa1543f55593bc2ed16a70a7c67fe54b1747bb7301f37fdfd6d91028e29"
EXPECTED_UPLOAD_CERT_SHA256="e15e1d31ea6dda44c7f8333eabdc9f4a4d0e9d8feeb9f321958b496edf4f4afd"
TMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TMP_DIR"' EXIT
BUNDLETOOL="$TMP_DIR/bundletool-all-$BUNDLETOOL_VERSION.jar"
APKS="$TMP_DIR/release.apks"
UNIVERSAL="$TMP_DIR/release-universal.apk"

fail() {
  echo "RELEASE VERIFY FAILED: $*" >&2
  exit 1
}
# Audit 2.0 v64 item 8: one explicit permission allowlist for every build.
source "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/permission-allowlist.sh"

# Version comes from app/build.gradle.kts so a version bump needs no script edit.
EXPECTED_VERSION_CODE="$(grep -oP 'versionCode = \K\d+' app/build.gradle.kts)"
EXPECTED_VERSION_NAME="$(grep -oP 'versionName = "\K[^"]+' app/build.gradle.kts | head -n 1)"
[ -n "$EXPECTED_VERSION_CODE" ] && [ -n "$EXPECTED_VERSION_NAME" ] || fail "cannot read version from app/build.gradle.kts"

[ -f "$AAB" ] || fail "AAB missing: $AAB"
[ -f "$APK" ] || fail "APK missing: $APK"
[[ "${SUPPORT_EMAIL:-}" =~ ^[^[:space:]@]+@[^[:space:]@]+\.[^[:space:]@]+$ ]] \
  || fail "SUPPORT_EMAIL is missing or invalid"
mkdir -p "$OUT"

curl -fL --retry 4 --retry-delay 2 \
  "https://github.com/google/bundletool/releases/download/$BUNDLETOOL_VERSION/bundletool-all-$BUNDLETOOL_VERSION.jar" \
  -o "$BUNDLETOOL"
printf '%s  %s\n' "$BUNDLETOOL_SHA256" "$BUNDLETOOL" | sha256sum -c -

jarsigner -verify -certs "$AAB" > "$OUT/aab-signature.txt" 2>&1 \
  || fail "AAB JAR signature verification failed"
grep -Fq "jar verified" "$OUT/aab-signature.txt" || fail "AAB is not JAR-signed"
keytool -printcert -jarfile "$AAB" > "$OUT/aab-certificate.txt" 2>&1 \
  || fail "AAB signer certificate could not be read"

AAPT="$(find "${ANDROID_HOME:?ANDROID_HOME missing}/build-tools" -type f -name aapt | sort -V | tail -n1)"
APKSIGNER="$(find "${ANDROID_HOME}/build-tools" -type f -name apksigner | sort -V | tail -n1)"
[ -x "$AAPT" ] || fail "aapt not found"
[ -f "$APKSIGNER" ] || fail "apksigner not found"
"$APKSIGNER" verify --verbose --print-certs "$APK" > "$OUT/apk-signature.txt" 2>&1 \
  || fail "release APK signature verification failed"

AAB_CERT="$(sed -nE 's/^[[:space:]]*SHA256:[[:space:]]*//p' "$OUT/aab-certificate.txt" | head -n1 | tr -d ':' | tr '[:upper:]' '[:lower:]')"
APK_CERT="$(sed -nE 's/.*SHA-256 digest:[[:space:]]*//p' "$OUT/apk-signature.txt" | head -n1 | tr -d ':' | tr '[:upper:]' '[:lower:]')"
[[ "$AAB_CERT" =~ ^[0-9a-f]{64}$ ]] || fail "AAB signer SHA-256 could not be parsed"
[[ "$APK_CERT" =~ ^[0-9a-f]{64}$ ]] || fail "APK signer SHA-256 could not be parsed"
[ "$AAB_CERT" = "$APK_CERT" ] || fail "AAB and APK use different upload certificates"
[ "$AAB_CERT" = "$EXPECTED_UPLOAD_CERT_SHA256" ] || fail "upload certificate differs from closed test"

java -jar "$BUNDLETOOL" build-apks \
  --bundle="$AAB" --output="$APKS" --mode=universal --overwrite
unzip -p "$APKS" universal.apk > "$UNIVERSAL"
[ -s "$UNIVERSAL" ] || fail "universal.apk extraction failed"

audit_binary() {
  local label="$1" binary="$2" prefix="$3"
  local badging="$OUT/$prefix-badging.txt"
  local perms="$OUT/$prefix-permissions.txt"
  local manifest="$OUT/$prefix-manifest-tree.txt"
  local dex_strings="$TMP_DIR/$prefix-dex-strings.txt"

  "$AAPT" dump badging "$binary" > "$badging"
  "$AAPT" dump permissions "$binary" > "$perms"
  check_permission_allowlist "$label" "$perms" com.mrzekai.depoakilli
  "$AAPT" dump xmltree "$binary" AndroidManifest.xml > "$manifest"
  : > "$dex_strings"
  while IFS= read -r dex; do
    unzip -p "$binary" "$dex" | LC_ALL=C tr -c '[:print:]' '\n' >> "$dex_strings"
  done < <(unzip -Z1 "$binary" | grep -E '^classes([0-9]+)?\.dex$')

  grep -Fq "package: name='com.mrzekai.depoakilli'" "$badging" || fail "$label package mismatch"
  grep -Fq "versionCode='$EXPECTED_VERSION_CODE'" "$badging" || fail "$label versionCode mismatch"
  grep -Fq "versionName='$EXPECTED_VERSION_NAME'" "$badging" || fail "$label versionName mismatch"
  grep -Fq "targetSdkVersion:'36'" "$badging" || fail "$label target API mismatch"
  ! grep -Fq 'application-debuggable' "$badging" || fail "$label is debuggable"
  # 2.0: no ad SDK. No AdMob id, no advertising-id permission, no ads classes;
  # Google Play Billing is present.
  if grep -Fq 'ca-app-pub-' "$manifest" || grep -Fq 'ca-app-pub-' "$dex_strings"; then
    fail "$label contains an AdMob id"
  fi
  for forbidden in \
    com.google.android.gms.ads \
    com.google.android.gms.permission.AD_ID \
    android.permission.ACCESS_ADSERVICES_AD_ID
  do
    if grep -Fq "$forbidden" "$perms" || grep -Fq "$forbidden" "$manifest"; then
      fail "$label contains ad surface: $forbidden"
    fi
  done
  for forbidden in 'Lcom/google/android/gms/ads/' 'Lcom/google/android/ump/'; do
    if grep -Fq "$forbidden" "$dex_strings"; then
      fail "$label contains ad SDK classes: $forbidden"
    fi
  done
  grep -Fq 'com.android.vending.BILLING' "$perms" \
    || fail "$label is missing the Google Play Billing permission"
  grep -Fq "$SUPPORT_EMAIL" "$dex_strings" || fail "$label support contact missing"
  for forbidden in \
    androidx.work.impl.foreground.SystemForegroundService \
    androidx.compose.ui.tooling.PreviewActivity
  do
    if grep -Fq "$forbidden" "$perms" || grep -Fq "$forbidden" "$manifest"; then
      fail "$label contains forbidden surface: $forbidden"
    fi
  done
  # Faz 3A-2: a foreground service only for shrinking videos (user tap):
  # exactly FOREGROUND_SERVICE + _DATA_SYNC + _MEDIA_PROCESSING, our own service.
  # VIDEO_COMPRESSION_FGS off (task 2.4): no foreground service at all.
  fgs_on="$(grep -c 'const val VIDEO_COMPRESSION_FGS = true' "$(dirname "$0")/../app/src/main/java/com/mrzekai/depoakilli/video/VideoRunMode.kt" || true)"
  fgs_expected="android.permission.FOREGROUND_SERVICE android.permission.FOREGROUND_SERVICE_DATA_SYNC android.permission.FOREGROUND_SERVICE_MEDIA_PROCESSING "
  [ "$fgs_on" = "1" ] || fgs_expected=""
  fgs_perms="$(grep -Eo 'android\.permission\.FOREGROUND_SERVICE[A-Z_]*' "$perms" | sort -u | tr '\n' ' ' || true)"
  if [ "$fgs_perms" != "$fgs_expected" ]; then
    fail "$label foreground-service permissions differ: $fgs_perms"
  fi
  # Fable review: Google's usage-log uploader has no sender (CCT backend unregistered).
  if grep -Fq "CctBackendFactory" "$manifest"; then
    fail "the datatransport CCT backend is still registered (would try the network)"
  fi
  # Audit 2.0 item 1: no backup and no device transfer of any app data.
  if ! grep -Eq 'android:allowBackup\([^)]*\)=\(type 0x12\)0x0$' "$manifest"; then
    fail "$label must set android:allowBackup=false"
  fi
  local rules_found=0 rules_xml entry
  while IFS= read -r entry; do
    rules_xml="$("$AAPT" dump xmltree "$binary" "$entry" 2>/dev/null || true)"
    if grep -Eq 'E: (data-extraction-rules|full-backup-content) ' <<<"$rules_xml"; then
      rules_found=$((rules_found + 1))
      if grep -Fq 'E: include ' <<<"$rules_xml"; then
        fail "$label backup rules include data ($entry)"
      fi
      for domain in root file database sharedpref external device_root device_file device_database device_sharedpref; do
        if [ "$(grep -c "A: domain=\"$domain\"" <<<"$rules_xml")" -lt "$(grep -cE 'E: (cloud-backup|device-transfer|full-backup-content) ' <<<"$rules_xml")" ]; then
          fail "$label backup rules must exclude $domain in every section ($entry)"
        fi
      done
    fi
  done < <(unzip -Z1 "$binary" | grep -E '^res/.*\.xml$')
  [ "$rules_found" -eq 2 ] || fail "$label backup rule files not found (found $rules_found)"
  # Faz 3C: the app needs no internet (Play Billing talks to the Play Store app).
  if grep -Eq 'android\.permission\.INTERNET([^_A-Z]|$)' "$perms"; then
    fail "$label still asks for the internet permission"
  fi
  if [ "$fgs_on" = "1" ]; then
    grep -Fq "com.mrzekai.depoakilli.video.VideoCompressionService" "$manifest" \
      || fail "$label is missing the video shrinking service"
  elif grep -Fq "com.mrzekai.depoakilli.video.VideoCompressionService" "$manifest"; then
    fail "the video service is declared although VIDEO_COMPRESSION_FGS is off"
  fi
}

audit_binary "release APK" "$APK" "apk"
audit_binary "AAB universal APK" "$UNIVERSAL" "universal"

{
  echo "Smart Cleaner production release verification: PASS"
  echo "Package: com.mrzekai.depoakilli"
  echo "Version: $EXPECTED_VERSION_NAME ($EXPECTED_VERSION_CODE)"
  echo "Target API: 36"
  echo "Upload certificate SHA-256: $AAB_CERT"
  echo "Ads: none (no AdMob id, no AD_ID, no ads classes); Google Play Billing present"
  echo "AAB: $AAB ($(wc -c < "$AAB" | tr -d ' ') bytes)"
  echo "APK: $APK ($(wc -c < "$APK" | tr -d ' ') bytes)"
  echo "AAB universal APK: $UNIVERSAL ($(wc -c < "$UNIVERSAL" | tr -d ' ') bytes)"
  # Faz 4.4: what one phone downloads, per ABI (bundletool, compressed).
  java -jar "$BUNDLETOOL" build-apks --bundle="$AAB" --output="$TMP_DIR/default.apks" --overwrite >/dev/null 2>&1 \
    && echo "Download size per ABI (bytes, MIN,MAX):" \
    && java -jar "$BUNDLETOOL" get-size total --apks="$TMP_DIR/default.apks" --dimensions=ABI | sed 's/^/  /' \
    || echo "Download size per ABI: not measured"
  echo "Merged manifest permissions (release APK):"
  grep -oP "name='\K[^']+" "$OUT/apk-permissions.txt" | sed 's/^/  - /'
} | tee "$OUT/release-verification.txt"
sha256sum "$AAB" "$APK" > "$OUT/SHA256SUMS.txt"
echo "RELEASE_BINARY_GATE_PASS"
