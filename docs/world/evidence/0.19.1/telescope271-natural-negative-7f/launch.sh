#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
test "$1" = "--confirmed-exclusive-gui-slot"
D=qa-final-gui-prep/Run-N4NaturalNegative-7f
test -r "$D/n4-prep.json";test ! -e "$D/client-console.log"
test "$(sha256sum "$D/instance/mods/riftstrata-0.19.1-candidate-complete.jar"|cut -d ' ' -f1)" = 7f941ac9f1a79910f5a7f04822ba8858ac601f226b0353c4cf74e17bd60aaa28
test "$(find "$D/instance/mods" -maxdepth 1 -type f -name '*.jar' | wc -l)" -eq 1
for i in 1 2;do m=$(awk '/MemAvailable/{print $2}' /proc/meminfo);printf 'GUI_MEM_GATE %s\n' "$m";test "$m" -ge 4400000;sleep 1;done
python -B - <<'PY'
import socket
for port in (6091,4713):
 s=socket.socket();s.bind(('127.0.0.1',port));s.close()
PY
cd "$D"
exec python -B client_driver.py
