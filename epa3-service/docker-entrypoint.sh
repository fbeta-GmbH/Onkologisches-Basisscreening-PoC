#!/bin/sh
set -eu

mkdir -p "${EPA_DATA_DIR:-/opt/epa3/app/data}"

exec "$@"
