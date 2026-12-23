#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
case "$1" in A|B) ;; *) exit 2 ;; esac
test "$2" = --confirmed-exclusive-gui-slot
D="qa-final-gui-prep/Run-Brain253-$1-470e"
test -r "$D/brain-prep.json";test -s "$D/instance/private-brain253.sentinel"
test ! -e "$D/client-console.log"
for i in 1 2;do m=$(awk '/MemAvailable/{print $2}' /proc/meminfo);printf 'GUI_MEM_GATE %s\n' "$m";test "$m" -ge 4400000;sleep 1;done
# Same already proven isolated Xorg and audio transport. No Xvfb installed here.
# Require available private ports :91 and Pulse 4713; don't touch another session.
python -B - <<'PY'
import socket
for port in (6091,4713):
 s=socket.socket();s.bind(('127.0.0.1',port));s.close()
PY
test -x /usr/bin/Xorg
cd "$D"
exec python -B client_driver.py
