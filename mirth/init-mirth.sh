#!/bin/sh
set -eu

MIRTH_URL="${MIRTH_URL:-https://mirth-connect:8443}"
MIRTH_URLS="${MIRTH_URLS:-$MIRTH_URL https://mirth-connect:8443 http://mirth-connect:8080}"
MIRTH_USER="${MIRTH_USER:-admin}"
MIRTH_PASSWORD="${MIRTH_PASSWORD:-admin}"
MIRTH_MLLP_HOST="${MIRTH_MLLP_HOST:-mirth-connect}"
MIRTH_MLLP_PORT="${MIRTH_MLLP_PORT:-2575}"
MIRTH_HTTP_PORT="${MIRTH_HTTP_PORT:-8090}"
MIRTH_BACKEND_URL="${MIRTH_BACKEND_URL:-http://backend:8080/api/integration/hl7v2/adt}"
MIRTH_INTEGRATION_SHARED_SECRET="${MIRTH_INTEGRATION_SHARED_SECRET:-dev-mirth-secret}"
CHANNEL_TEMPLATE_FILE="${CHANNEL_TEMPLATE_FILE:-/mirth/channel-template/hl7-mllp-to-backend.xml.template}"
CHANNEL_FILE="${CHANNEL_FILE:-/mirth/channels/hl7-mllp-to-backend.xml}"
RENDERED_CHANNEL_FILE="${RENDERED_CHANNEL_FILE:-/tmp/hl7-mllp-to-backend.xml}"
WAIT_HOST="${WAIT_HOST:-$MIRTH_MLLP_HOST}"
WAIT_PORT="${WAIT_PORT:-$MIRTH_MLLP_PORT}"
WAIT_LABEL="${WAIT_LABEL:-channel listener}"
COOKIE_JAR="/tmp/mirth-cookies.txt"
MIRTH_ACTIVE_URL=""
CHANNEL_ID=""

xml_escape() {
  printf '%s' "$1" | sed \
    -e 's/&/\&amp;/g' \
    -e 's/</\&lt;/g' \
    -e 's/>/\&gt;/g' \
    -e 's/"/\&quot;/g'
}

sed_escape() {
  printf '%s' "$1" | sed -e 's/[\/&]/\\&/g'
}

render_channel() {
  if [ -f "$CHANNEL_TEMPLATE_FILE" ]; then
    echo "Rendering channel template: $CHANNEL_TEMPLATE_FILE"
    backend_url="$(sed_escape "$(xml_escape "$MIRTH_BACKEND_URL")")"
    shared_secret="$(sed_escape "$(xml_escape "$MIRTH_INTEGRATION_SHARED_SECRET")")"
    mllp_port="$(sed_escape "$(xml_escape "$MIRTH_MLLP_PORT")")"
    http_port="$(sed_escape "$(xml_escape "$MIRTH_HTTP_PORT")")"

    sed \
      -e "s|{{MIRTH_BACKEND_URL}}|$backend_url|g" \
      -e "s|{{MIRTH_INTEGRATION_SHARED_SECRET}}|$shared_secret|g" \
      -e "s|{{MIRTH_MLLP_PORT}}|$mllp_port|g" \
      -e "s|{{MIRTH_HTTP_PORT}}|$http_port|g" \
      "$CHANNEL_TEMPLATE_FILE" > "$RENDERED_CHANNEL_FILE"
  elif [ -f "$CHANNEL_FILE" ]; then
    echo "Using channel file: $CHANNEL_FILE"
    cp "$CHANNEL_FILE" "$RENDERED_CHANNEL_FILE"
  else
    echo "Missing Mirth channel template/file."
    echo "Expected one of:"
    echo "  $CHANNEL_TEMPLATE_FILE"
    echo "  $CHANNEL_FILE"
    exit 1
  fi

  if grep -q '{{' "$RENDERED_CHANNEL_FILE"; then
    echo "Unresolved template placeholder found in rendered channel:"
    grep '{{' "$RENDERED_CHANNEL_FILE" || true
    exit 1
  fi
}

mirth_login_code() {
  base_url="$1"
  out_file="$2"
  err_file="$3"
  tmp_cookie="$4"

  curl -k -sS -o "$out_file" -w '%{http_code}' \
    -c "$tmp_cookie" \
    -H "X-Requested-With: OpenAPI" \
    -H "accept: application/xml" \
    -H "Content-Type: application/x-www-form-urlencoded" \
    -X POST "$base_url/api/users/_login" \
    --data-urlencode "username=$MIRTH_USER" \
    --data-urlencode "password=$MIRTH_PASSWORD" \
    2>"$err_file" || true
}

wait_and_login_to_mirth_api() {
  echo "Waiting for Mirth API login. Candidate URLs: $MIRTH_URLS"

  for i in $(seq 1 120); do
    for base_url in $MIRTH_URLS; do
      out_file="/tmp/mirth-login-response.$(echo "$base_url" | tr -c 'A-Za-z0-9' '_').txt"
      err_file="/tmp/mirth-login-error.$(echo "$base_url" | tr -c 'A-Za-z0-9' '_').txt"
      tmp_cookie="/tmp/mirth-cookies.$(echo "$base_url" | tr -c 'A-Za-z0-9' '_').txt"
      code="$(mirth_login_code "$base_url" "$out_file" "$err_file" "$tmp_cookie")"

      case "$code" in
        200|204)
          MIRTH_ACTIVE_URL="$base_url"
          cp "$tmp_cookie" "$COOKIE_JAR"
          echo "Mirth API login succeeded at $MIRTH_ACTIVE_URL with HTTP $code"
          return 0
          ;;
      esac
    done

    echo "Mirth API login not ready yet, retry $i/120"

    if [ "$i" = "1" ] || [ $((i % 10)) -eq 0 ]; then
      for base_url in $MIRTH_URLS; do
        suffix="$(echo "$base_url" | tr -c 'A-Za-z0-9' '_')"
        out_file="/tmp/mirth-login-response.$suffix.txt"
        err_file="/tmp/mirth-login-error.$suffix.txt"
        code="$(mirth_login_code "$base_url" "$out_file" "$err_file" "/tmp/mirth-cookies.diag.$suffix.txt")"
        echo "  $base_url/api/users/_login -> HTTP ${code:-none}"
        if [ -s "$err_file" ]; then
          echo "    curl: $(cat "$err_file")"
        fi
        if [ -s "$out_file" ]; then
          echo "    body: $(head -c 300 "$out_file" | tr '\n' ' ' || true)"
        fi
      done
    fi

    sleep 2
  done

  echo "Mirth API login did not become reachable."
  echo "Check whether mirth-connect started its web/API server:"
  echo "  docker compose logs --no-color --timestamps mirth-connect"
  echo "If you previously changed keystore passwords, reset the appdata volume once:"
  echo "  docker compose down -v"
  return 1
}

api_status() {
  method="$1"
  path="$2"
  out_file="$3"
  err_file="$4"
  shift 4

  curl -k -sS -o "$out_file" -w '%{http_code}' \
    -b "$COOKIE_JAR" \
    -H "X-Requested-With: OpenAPI" \
    -H "Accept: */*" \
    -X "$method" "$MIRTH_ACTIVE_URL$path" "$@" \
    2>"$err_file" || true
}

is_success_code() {
  case "$1" in
    200|201|202|204) return 0 ;;
    *) return 1 ;;
  esac
}

log_api_failure() {
  label="$1"
  code="$2"
  out_file="$3"
  err_file="$4"

  echo "$label failed with HTTP ${code:-none}"
  if [ -s "$err_file" ]; then
    echo "  curl: $(cat "$err_file")"
  fi
  if [ -s "$out_file" ]; then
    echo "  body: $(head -c 1000 "$out_file" | tr '\n' ' ' || true)"
  fi
}

channel_exists() {
  out_file="/tmp/mirth-channel-get-response.xml"
  err_file="/tmp/mirth-channel-get-error.txt"
  code="$(api_status GET "/api/channels/$CHANNEL_ID" "$out_file" "$err_file")"
  is_success_code "$code"
}

try_create_or_override_channel() {
  out_file="/tmp/mirth-channel-create-response.xml"
  err_file="/tmp/mirth-channel-create-error.txt"
  code="$(api_status POST "/api/channels?override=true" "$out_file" "$err_file" \
    -H "Content-Type: application/xml" \
    --data-binary "@$RENDERED_CHANNEL_FILE")"

  if is_success_code "$code"; then
    echo "Channel create/override succeeded with HTTP $code"
    return 0
  fi

  log_api_failure "Channel create/override" "$code" "$out_file" "$err_file"
  return 1
}

try_update_channel() {
  out_file="/tmp/mirth-channel-update-response.xml"
  err_file="/tmp/mirth-channel-update-error.txt"
  code="$(api_status PUT "/api/channels/$CHANNEL_ID?override=true" "$out_file" "$err_file" \
    -H "Content-Type: application/xml" \
    --data-binary "@$RENDERED_CHANNEL_FILE")"

  if is_success_code "$code"; then
    echo "Channel update succeeded with HTTP $code"
    return 0
  fi

  log_api_failure "Channel update" "$code" "$out_file" "$err_file"
  return 1
}

import_or_update_channel() {
  CHANNEL_ID="$(grep -oE '<id>[^<]+' "$RENDERED_CHANNEL_FILE" | head -n 1 | sed 's/<id>//' || true)"

  if [ -z "$CHANNEL_ID" ]; then
    echo "Could not extract channel <id> from $RENDERED_CHANNEL_FILE"
    exit 1
  fi

  echo "Importing/updating channel $CHANNEL_ID"

  # Mirth 4.x is picky about representation negotiation on some endpoints.
  # Use broad Accept headers and try create-with-override first, then PUT update.
  if try_create_or_override_channel; then
    return 0
  fi

  echo "Create/override did not work. Trying explicit update."
  if try_update_channel; then
    return 0
  fi

  if channel_exists; then
    echo "WARNING: Channel exists but update was rejected. Continuing with existing channel and deploying it."
    return 0
  fi

  echo "Channel import/update failed and channel does not exist."
  exit 1
}

deploy_channel() {
  echo "Deploying channel $CHANNEL_ID"
  out_file="/tmp/mirth-channel-deploy-response.xml"
  err_file="/tmp/mirth-channel-deploy-error.txt"
  code="$(api_status POST "/api/channels/$CHANNEL_ID/_deploy?returnErrors=true" "$out_file" "$err_file")"

  if is_success_code "$code"; then
    echo "Channel deploy succeeded with HTTP $code"
    cat "$out_file" || true
    return 0
  fi

  log_api_failure "Channel deploy" "$code" "$out_file" "$err_file"
  exit 1
}

wait_for_listener() {
  echo "Waiting for $WAIT_LABEL on $WAIT_HOST:$WAIT_PORT"
  for i in $(seq 1 90); do
    if nc -z "$WAIT_HOST" "$WAIT_PORT" 2>/dev/null; then
      echo "$WAIT_LABEL is up on $WAIT_HOST:$WAIT_PORT"
      return 0
    fi

    echo "$WAIT_LABEL not ready yet, retry $i/90"
    sleep 2
  done

  echo "Channel was imported/deployed, but $WAIT_LABEL on port $WAIT_PORT is still not reachable."
  echo "Check logs with: docker compose logs --no-color --timestamps mirth-connect"
  return 1
}

render_channel
wait_and_login_to_mirth_api
import_or_update_channel
deploy_channel
wait_for_listener

echo "Mirth setup completed successfully."
