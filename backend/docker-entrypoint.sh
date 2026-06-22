#!/bin/sh
set -eu

FHIR_METADATA_URL="${FHIR_SERVER_BASE_URL:-http://hapi-fhir-server:8080/fhir}/metadata"
WAIT_TIMEOUT_SECONDS="${FHIR_WAIT_TIMEOUT_SECONDS:-180}"
WAIT_INTERVAL_SECONDS="${FHIR_WAIT_INTERVAL_SECONDS:-2}"

if [ -n "${FHIR_SERVER_BASE_URL:-}" ]; then
  echo "Waiting for FHIR server at ${FHIR_METADATA_URL} ..."
  end_time=$(( $(date +%s) + WAIT_TIMEOUT_SECONDS ))
  until curl -fsS "${FHIR_METADATA_URL}" >/dev/null 2>&1; do
    if [ "$(date +%s)" -ge "$end_time" ]; then
      echo "FHIR server was not reachable after ${WAIT_TIMEOUT_SECONDS}s: ${FHIR_METADATA_URL}" >&2
      exit 1
    fi
    sleep "${WAIT_INTERVAL_SECONDS}"
  done
  echo "FHIR server is reachable. Starting backend."
fi

exec java -jar app.jar
