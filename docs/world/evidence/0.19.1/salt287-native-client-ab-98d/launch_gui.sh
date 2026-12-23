#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
case "$1" in A|B) ;; *) exit 2 ;; esac
test "$2" = --confirmed-exclusive-gui-slot
D="qa-final-gui-prep/Run-Salt287-$1-98d"
test -r "$D/salt-prep.json";test -s "$D/instance/private-salt287.sentinel"
test ! -e "$D/client-console.log"
for i in 1 2;do m=$(awk '/MemAvailable/{print $2}' /proc/meminfo);printf 'GUI_MEM_GATE %s\n' "$m";test "$m" -ge 4400000;sleep 1;done
python -B - <<'PY'
import socket
for port in (6091,4713):
 s=socket.socket();s.bind(('127.0.0.1',port));s.close()
PY
test -x /usr/bin/Xorg
cd "$D"
exec python -B client_driver.py
