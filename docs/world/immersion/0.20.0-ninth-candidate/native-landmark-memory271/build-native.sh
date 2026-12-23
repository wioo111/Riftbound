#!/bin/bash
set -euo pipefail
D=$(cd "$(dirname "$0")";pwd); W=$PWD
J="$W/qa-common/jdk/jdk-17.0.21.1+2/bin"
for n in 1 2; do
 awk '/^MemAvailable:/ {exit !($2 >= 3670016)}' /proc/meminfo
 for vol in "$W" "$D";do df -Pm "$vol"|awk 'NR==2 {exit !($4 >= 170)}';done
 if pgrep -x java >/dev/null || pgrep -x javac >/dev/null;then exit 1;fi
 sleep 1
done
cd "$D"
mkdir walk-build
mapfile -t deps < <(find "$W/qa-common/compile/cp" -name '*.jar'|sort)
m="${MAPPED_JAR:?absolute mapped jar required}"
echo "${MAPPED_SHA:?}  $m" | sha256sum -c -
cp="$m:$(IFS=:;echo "${deps[*]}")"
mkdir walk-build/classes walk-build/contract
"$J/javac" -J-Xmx225m -J-XX:ActiveProcessorCount=1 -proc:none --release 17 -cp "$cp" -d walk-build/classes LandmarkMemoryNative.java >walk-build/javac.log 2>&1
# Pure storage checks use production mapped classes, not a simulated duplicate.
"$J/javac" -J-Xmx225m -J-XX:ActiveProcessorCount=1 -proc:none --release 17 -cp "$cp" -d walk-build/contract LandmarkDirectoryContract.java >walk-build/contract-javac.log 2>&1
"$J/java" -Xms64m -Xmx430m -XX:ActiveProcessorCount=1 -cp "walk-build/contract:$cp" dev.riftstrata.world.wayfinding.LandmarkDirectoryContract | tee walk-build/contract.log
(cd walk-build/classes;zip -qr ../mapped.jar privateqa)
art=();for f in "$m" "${deps[@]}";do art+=(--lib "$f");done
"$J/java" -Xmx260m -XX:ActiveProcessorCount=1 -jar "$W/qa-common/compile/tools/renamer-2.0.4-all.jar" --input walk-build/mapped.jar --output walk-build/remapped.jar --map "$W/qa-common/compile/tools/mappings.tsrg" --threads 1 "${art[@]}" >walk-build/art.log 2>&1
python -B - <<'PY'
import zipfile
from pathlib import Path
with zipfile.ZipFile('${QA_WORKSPACE}/qa-lake-61-20261223/NEVER-SHIP-lake.jar') as a,zipfile.ZipFile('walk-build/remapped.jar') as b,zipfile.ZipFile('walk-build/Observer.jar','x',compression=zipfile.ZIP_DEFLATED) as o:
 o.writestr('META-INF/mods.toml',a.read('META-INF/mods.toml').replace(b'riftlake61qa',b'landmarkmemory271qa'))
 for k in b.namelist():
  if k.endswith('.class'):
   assert k.startswith('privateqa/landmarkmemory/LandmarkMemoryNative')
   o.writestr(k,b.read(k))
PY
sha256sum walk-build/Observer.jar
