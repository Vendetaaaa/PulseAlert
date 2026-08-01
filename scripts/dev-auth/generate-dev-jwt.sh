#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PRIVATE_KEY="${SCRIPT_DIR}/dev-jwt-private-key.pem"

TENANT_ID="${1:-tenant-a}"
SUBJECT="${2:-dev-dispatcher}"
TTL_SECONDS="${3:-3600}"

if [ ! -f "$PRIVATE_KEY" ]; then
  echo "Private key not found at $PRIVATE_KEY" >&2
  exit 1
fi

b64url() {
  openssl base64 -A | tr '+/' '-_' | tr -d '='
}

HEADER='{"alg":"RS256","typ":"JWT"}'
IAT=$(date +%s)
EXP=$((IAT + TTL_SECONDS))
PAYLOAD=$(printf '{"sub":"%s","tenant_id":"%s","iat":%d,"exp":%d}' "$SUBJECT" "$TENANT_ID" "$IAT" "$EXP")

HEADER_B64=$(printf '%s' "$HEADER" | b64url)
PAYLOAD_B64=$(printf '%s' "$PAYLOAD" | b64url)
SIGNING_INPUT="${HEADER_B64}.${PAYLOAD_B64}"
SIGNATURE_B64=$(printf '%s' "$SIGNING_INPUT" | openssl dgst -sha256 -sign "$PRIVATE_KEY" | b64url)

echo "${SIGNING_INPUT}.${SIGNATURE_B64}"
