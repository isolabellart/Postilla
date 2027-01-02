#!/usr/bin/env bash
set -euo pipefail
APK="$1"
test -s "$APK"

APKANALYZER="$(find "$ANDROID_HOME" -type f -name apkanalyzer -print -quit)"
test -x "$APKANALYZER"
PACKAGE_ID="$("$APKANALYZER" manifest application-id "$APK")"
VERSION_NAME="$("$APKANALYZER" manifest version-name "$APK")"
VERSION_CODE="$("$APKANALYZER" manifest version-code "$APK")"
echo "Package: $PACKAGE_ID"
echo "Version: $VERSION_NAME ($VERSION_CODE)"
[[ "$PACKAGE_ID" == "com.isolabellart.darkwispenhanced" ]]
EXPECTED_VERSION_NAME="$(grep -m1 "versionName" app/build.gradle.kts | cut -d '"' -f2)"
EXPECTED_VERSION_CODE="$(grep -m1 "versionCode" app/build.gradle.kts | sed -E 's/.*= ([0-9]+).*/\1/')"
test -n "$EXPECTED_VERSION_NAME"
test -n "$EXPECTED_VERSION_CODE"
[[ "$VERSION_NAME" == "$EXPECTED_VERSION_NAME" ]]
[[ "$VERSION_CODE" == "$EXPECTED_VERSION_CODE" ]]

APKSIGNER="$(find "$ANDROID_HOME/build-tools" -type f -name apksigner | sort -V | tail -n 1)"
test -x "$APKSIGNER"
SIGNATURE_OUTPUT="$("$APKSIGNER" verify --verbose --print-certs "$APK" 2>&1)"
printf '%s\n' "$SIGNATURE_OUTPUT" | tee "$RUNNER_TEMP/apk-signature.txt"

# apksigner labels the signer differently across build-tools versions
# and prints the fingerprint without colon separators. Normalize both
# values before comparing so formatting cannot cause a false failure.
# Reject a distinct second signer rather than choosing an arbitrary first entry.
ACTUAL_CERT_SHA256="$(printf '%s\n' "$SIGNATURE_OUTPUT" \
  | sed -nE 's/.*certificate SHA-256 digest: ([0-9A-Fa-f:]+).*/\1/p' \
  | tr -d ':' | tr '[:upper:]' '[:lower:]' | sort -u)"
EXPECTED_CERT_SHA256="86868a3659729a6531f3e8a31d5dcfe04405e2a86866f3e0eb0abb6965cdb841"
if [[ "$ACTUAL_CERT_SHA256" != "$EXPECTED_CERT_SHA256" ]]; then
  echo "::error::APK certificate mismatch. Expected $EXPECTED_CERT_SHA256, got ${ACTUAL_CERT_SHA256:-<missing>}."
  exit 1
fi

printf '%s\n' "$ACTUAL_CERT_SHA256" > "$RUNNER_TEMP/apk-cert-sha256.txt"
sha256sum "$APK" | tee "$RUNNER_TEMP/apk-sha256.txt"
