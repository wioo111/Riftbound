#!/bin/bash
set -euo pipefail
D=$(cd "$(dirname "$0")";pwd); W=$PWD
J="$W/qa-common/jdk/jdk-17.0.21.1+2/bin"
for n in 1 2; do
 awk '/^MemAvailable:/ {exit !($2 >= 3670016)}' /proc/meminfo
 sleep 1
done
cd "$D"
mkdir walk-build
mapfile -t deps < <(find "$W/qa-common/compile/cp" -name '*.jar'|sort)
m="$W/qa-integrated-20261223/offline-58ef0b26-full/mapped.jar"
echo "48d4861324f02e6866b5e97a373b0673d61078dc5b8bf09f9d0fc7b3bc0e0317  $m" | sha256sum -c -
cp="$m:$(IFS=:;echo "${deps[*]}")"
mkdir walk-build/classes
"$J/javac" -J-Xmx225m -J-XX:ActiveProcessorCount=1 -proc:none --release 17 -cp "$cp" -d walk-build/classes CrimsonBranch20.java >walk-build/javac.log 2>&1
(cd walk-build/classes;zip -qr ../mapped.jar privateqa)
art=();for f in "$m" "${deps[@]}";do art+=(--lib "$f");done
"$J/java" -Xmx260m -XX:ActiveProcessorCount=1 -jar "$W/qa-common/compile/tools/renamer-2.0.4-all.jar" --input walk-build/mapped.jar --output walk-build/remapped.jar --map "$W/qa-common/compile/tools/mappings.tsrg" --threads 1 "${art[@]}" >walk-build/art.log 2>&1
python -B - <<'PY'
import zipfile
from pathlib import Path
with zipfile.ZipFile('/tmp/rift35-west/CrimsonWest35-PRIVATE.jar') as a,zipfile.ZipFile('walk-build/remapped.jar') as b,zipfile.ZipFile('walk-build/Observer.jar','x',compression=zipfile.ZIP_DEFLATED) as o:
 o.writestr('META-INF/mods.toml',a.read('META-INF/mods.toml').replace(b'crimsonwest35qa',b'crimsonbranch20qa'))
 for k in b.namelist():
  if k.endswith('.class'):
   assert k.startswith('privateqa/crimson20/CrimsonBranch20')
   o.writestr(k,b.read(k))
PY
sha256sum walk-build/Observer.jar
