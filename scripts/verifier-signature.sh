#!/usr/bin/env bash
# Vérifie qu'un APK est bien signé par la clé de publication de Vera.
# Usage : scripts/verifier-signature.sh chemin/vers/app.apk
# L'empreinte attendue (SHA-256 du certificat, publique) est dans gradle.properties : vera.signingCertSha256.
set -euo pipefail

APK="${1:?Usage : $0 chemin/vers/app.apk}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [ -z "$SDK" ] && [ -f "$ROOT/local.properties" ]; then
  SDK="$(grep '^sdk.dir=' "$ROOT/local.properties" | cut -d= -f2-)"
fi
APKSIGNER="$(ls -d "$SDK"/build-tools/*/apksigner 2>/dev/null | sort -V | tail -1 || true)"
[ -x "$APKSIGNER" ] || { echo "apksigner introuvable (SDK Android : '$SDK')."; exit 1; }

normalize() { tr -d ': \r\n' | tr '[:upper:]' '[:lower:]'; }
EXPECTED="$(grep '^vera.signingCertSha256=' "$ROOT/gradle.properties" | cut -d= -f2- | normalize)"
[ -n "$EXPECTED" ] || { echo "vera.signingCertSha256 absent de gradle.properties."; exit 1; }

OUTPUT="$("$APKSIGNER" verify --verbose --print-certs "$APK")" || { echo "Signature invalide : $APK"; exit 1; }
SIGNERS="$(grep -c '^Signer #[0-9]* certificate SHA-256 digest' <<<"$OUTPUT" || true)"
ACTUAL="$(grep -m1 '^Signer #1 certificate SHA-256 digest' <<<"$OUTPUT" | cut -d: -f2- | normalize)"
V2="$(grep -c 'Verified using v2 scheme (APK Signature Scheme v2): true' <<<"$OUTPUT" || true)"

[ "$SIGNERS" = "1" ] || { echo "Un seul signataire attendu, trouvé : $SIGNERS."; exit 1; }
[ "$V2" = "1" ] || { echo "Signature v2 absente : Android 8.1 et plus la demandent."; exit 1; }
if [ "$ACTUAL" != "$EXPECTED" ]; then
  echo "Mauvaise clé de signature."
  echo "  attendue : $EXPECTED"
  echo "  trouvée  : $ACTUAL"
  echo "Vérifie les secrets VERA_KEYSTORE_* (voir docs/publication.md)."
  exit 1
fi
echo "Signature correcte : clé de publication de Vera ($ACTUAL)."
