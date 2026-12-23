#!/usr/bin/env bash
set -euo pipefail
mode=${1:?stage or run}; slot=${2:-};D="$(cd "$(dirname "$0")"&&pwd)"; W="$(cd "$D/../../.."&&pwd)"
if [[ $mode == run && $slot != root-exclusive ]];then exit 2;fi
exec python -B "$D/conflict-owner-fresh-short.py" "$mode" acquire-B "$W" "$D/acquire-B-short-day10" --production "$D/build/PRIVATE-controlled-B-7504.jar" --production-sha d712d844b6749aa5f8852eed50892d67d6bc852ae4d14d08b54d85bc8655a4e6 --scheduled-day 10 --slot "$slot"
