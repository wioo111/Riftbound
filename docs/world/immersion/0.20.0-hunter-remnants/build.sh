#!/bin/bash
set -euo pipefail
[[ ${1:-} == --root-approved ]]
D=$(cd "$(dirname "$0")";pwd); W=/workspace/scratch/8b668d397669
J="$W/qa-common/jdk/jdk-17.0.21.1+2/bin"
for n in 1 2; do
 awk '/^MemAvailable:/ {print;exit !($2 >= 3670016)}' /proc/meminfo
 for vol in "$W" "$D"; do df -Pm "$vol"|awk 'NR==2 {exit !($4 >= 170)}';done
 if pgrep -x java >/dev/null || pgrep -x javac >/dev/null;then exit 1;fi
 sleep 1
done
cd "$D";mkdir build
mapfile -t deps < <(find "$W/qa-common/compile/cp" -name '*.jar'|sort)
m="${MAPPED_JAR:?absolute mapped jar required}"
echo "${MAPPED_SHA:?}  $m" | sha256sum -c -
cp="$m:$(IFS=:;echo "${deps[*]}")"
mkdir build/classes
"$J/javac" -J-Xmx225m -J-XX:ActiveProcessorCount=1 -proc:none --release 17 -cp "$cp" -d build/classes HunterProps259.java >build/javac.log 2>&1
(cd build/classes;zip -qr ../mapped.jar privateqa)
art=();for f in "$m" "${deps[@]}";do art+=(--lib "$f");done
"$J/java" -Xmx260m -XX:ActiveProcessorCount=1 -jar "$W/qa-common/compile/tools/renamer-2.0.4-all.jar" --input build/mapped.jar --output build/remapped.jar --map "$W/qa-common/compile/tools/mappings.tsrg" --threads 1 "${art[@]}" >build/art.log 2>&1
python -B - <<'PY'
import zipfile
from pathlib import Path
with zipfile.ZipFile('/workspace/scratch/8b668d397669/qa-bell-route-20261223/NEVER-SHIP-BellRoute.jar') as a,zipfile.ZipFile('build/remapped.jar') as b,zipfile.ZipFile('build/Observer.jar','x',compression=zipfile.ZIP_DEFLATED) as o:
 meta=a.read('META-INF/mods.toml');assert b'riftwild275qa' in meta
 o.writestr('META-INF/mods.toml',meta.replace(b'riftwild275qa',b'hunter259qa').replace(b'[0.19.1]',b'[0.20.0]'))
 for k in b.namelist():
  if k.endswith('.class'):
   assert k.startswith('privateqa/hunter259/HunterProps259')
   o.writestr(k,b.read(k))
PY
sha256sum build/Observer.jar
