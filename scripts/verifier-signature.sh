#!/usr/bin/env bash
# Vérifie qu'un APK est bien signé par la clé de publication de Vera.
# Usage : scripts/verifier-signature.sh chemin/vers/app.apk
# L'empreinte attendue (SHA-256 du certificat, publique) est dans gradle.properties : vera.signingCertSha256.
set -euo pipefail
trap 'echo "Erreur inattendue à la ligne $LINENO de verifier-signature.sh" >&2' ERR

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

OUTPUT="$("$APKSIGNER" verify --verbose --print-certs "$APK" 2>&1)" || {
  echo "Signature invalide : $APK"
  echo "$OUTPUT"
  exit 1
}
# Une ligne « … certificate SHA-256 digest: <hex> » par signataire ; le libellé varie selon apksigner
# (« Signer #1 », « Signer (minSdkVersion=…) »), d'où une recherche large.
DIGESTS="$(grep -E 'certificate SHA-256 digest:' <<<"$OUTPUT" | sed 's/.*digest: *//' | tr -d ': \r' | tr '[:upper:]' '[:lower:]' | sort -u || true)"
SIGNERS="$(grep -c . <<<"$DIGESTS" || true)"
ACTUAL="$(head -1 <<<"$DIGESTS")"
MODERN="$(grep -cE 'Verified using v(2|3|3\.1|4) scheme.*: true' <<<"$OUTPUT" || true)"

if [ "$SIGNERS" != "1" ]; then
  echo "Un seul certificat de signature attendu, trouvé : $SIGNERS."
  echo "$OUTPUT"
  exit 1
fi
[ "$MODERN" -ge 1 ] || { echo "Signature v2 ou plus récente absente : Android 8.1 la demande."; echo "$OUTPUT"; exit 1; }
if [ "$ACTUAL" != "$EXPECTED" ]; then
  echo "Mauvaise clé de signature."
  echo "  attendue : $EXPECTED"
  echo "  trouvée  : $ACTUAL"
  echo "Vérifie les secrets VERA_KEYSTORE_* (voir docs/publication.md)."
  exit 1
fi
echo "Signature correcte : clé de publication de Vera ($ACTUAL)."
