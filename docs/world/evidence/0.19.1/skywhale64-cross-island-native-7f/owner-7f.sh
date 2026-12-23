#!/usr/bin/env bash
set -euo pipefail -o noclobber
[[ ${1:-} == --root-approved ]]
cd "$(dirname "$0")"
shift; if [[ $# == 0 ]];then set -- A B C;fi
for arm in "$@"; do
  [[ $arm == A || $arm == B || $arm == C ]]
  python -B run_7f.py "$arm" --root-approved | tee "$arm.driver.log"
done
