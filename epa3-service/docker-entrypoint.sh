#!/bin/sh
set -eu

mkdir -p "${EPA_DATA_DIR:-/opt/epa3/app/data}"

CERT_FILE="${EPA_CERT_FILE:-${EPA_DATA_DIR:-/opt/epa3/app/data}/cert.p12}"
KEY_FILE="${EPA_KEY_FILE:-${EPA_DATA_DIR:-/opt/epa3/app/data}/key.p12}"

exec "$@"
