#!/bin/sh
set -eu

mkdir -p "${EPA_DATA_DIR:-/opt/epa3/app/data}"

CERT_FILE="${EPA_CERT_FILE:-${EPA_DATA_DIR:-/opt/epa3/app/data}/cert.p12}"
KEY_FILE="${EPA_KEY_FILE:-${EPA_DATA_DIR:-/opt/epa3/app/data}/key.p12}"

if [ -n "${EPA_P12_FILE:-}" ]; then
  if [ ! -f "$EPA_P12_FILE" ]; then
    echo "EPA_P12_FILE is set, but file does not exist: $EPA_P12_FILE" >&2
    exit 1
  fi

  if [ ! -f "$CERT_FILE" ] || [ ! -f "$KEY_FILE" ]; then
    echo "Creating PEM files from PKCS#12 file: $EPA_P12_FILE"
    openssl pkcs12 \
      -in "$EPA_P12_FILE" \
      -clcerts \
      -nokeys \
      -out "$CERT_FILE" \
      -passin "pass:${EPA_P12_PASSWORD:-}"

    openssl pkcs12 \
      -in "$EPA_P12_FILE" \
      -nocerts \
      -nodes \
      -out "$KEY_FILE" \
      -passin "pass:${EPA_P12_PASSWORD:-}"

    chmod 600 "$KEY_FILE"
  fi
fi

exec "$@"
