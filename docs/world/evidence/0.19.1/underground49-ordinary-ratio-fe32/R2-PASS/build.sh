#!/bin/bash
set -euo pipefail
D=$(cd "$(dirname "$0")";pwd); W=$PWD
J="$W/qa-common/jdk/jdk-17.0.21.1+2/bin"
for n in 1 2; do
 awk '/^MemAvailable:/ {exit !($2 >= 3670016)}' /proc/meminfo
 sleep 1
done
! pgrep -x java
cd "$D"
mkdir walk-build
mapfile -t deps < <(find "$W/qa-common/compile/cp" -name '*.jar'|sort)
m="$W/qa-integrated-20261223/offline-6b91e41d-full/mapped.jar"
echo "647974c8d8fb3a4bd2398c1abb5448cc9de47f43a675b7373f79d60889b0c034  $m" | sha256sum -c -
cp="$m:$(IFS=:;echo "${deps[*]}")"
mkdir walk-build/classes
"$J/javac" -J-Xmx225m -J-XX:ActiveProcessorCount=1 -proc:none --release 17 -cp "$cp" -d walk-build/classes FourCache260.java >walk-build/javac.log 2>&1
(cd walk-build/classes;zip -qr ../mapped.jar privateqa)
art=();for f in "$m" "${deps[@]}";do art+=(--lib "$f");done
"$J/java" -Xmx260m -XX:ActiveProcessorCount=1 -jar "$W/qa-common/compile/tools/renamer-2.0.4-all.jar" --input walk-build/mapped.jar --output walk-build/remapped.jar --map "$W/qa-common/compile/tools/mappings.tsrg" --threads 1 "${art[@]}" >walk-build/art.log 2>&1
python -B - <<'PY'
import zipfile
from pathlib import Path
with zipfile.ZipFile('/workspace/scratch/8b668d397669/qa-lake-61-20261223/NEVER-SHIP-lake.jar') as a,zipfile.ZipFile('walk-build/remapped.jar') as b,zipfile.ZipFile('walk-build/Observer.jar','x',compression=zipfile.ZIP_DEFLATED) as o:
 o.writestr('META-INF/mods.toml',a.read('META-INF/mods.toml').replace(b'riftlake61qa',b'fourcache260qa'))
 for k in b.namelist():
  if k.endswith('.class'):
   assert k.startswith('privateqa/loot260/FourCache260')
   o.writestr(k,b.read(k))
PY
sha256sum walk-build/Observer.jar
