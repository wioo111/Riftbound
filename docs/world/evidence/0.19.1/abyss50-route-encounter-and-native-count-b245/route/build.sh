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
m="$W/qa-integrated-20261223/offline-62407f22-full/mapped.jar"
echo "69070a1321b40c5314befaa28c1a130c9fb4bbd5690ee0587c285750ff14ce40  $m" | sha256sum -c -
cp="$m:$(IFS=:;echo "${deps[*]}")"
mkdir walk-build/classes
"$J/javac" -J-Xmx225m -J-XX:ActiveProcessorCount=1 -proc:none --release 17 -cp "$cp" -d walk-build/classes Abyss33RouteQA.java >walk-build/javac.log 2>&1
(cd walk-build/classes;zip -qr ../mapped.jar privateqa)
art=();for f in "$m" "${deps[@]}";do art+=(--lib "$f");done
"$J/java" -Xmx260m -XX:ActiveProcessorCount=1 -jar "$W/qa-common/compile/tools/renamer-2.0.4-all.jar" --input walk-build/mapped.jar --output walk-build/remapped.jar --map "$W/qa-common/compile/tools/mappings.tsrg" --threads 1 "${art[@]}" >walk-build/art.log 2>&1
python -B - <<'PY'
import zipfile
from pathlib import Path
with zipfile.ZipFile('/workspace/scratch/8b668d397669/qa-lake-61-20261223/NEVER-SHIP-lake.jar') as a,zipfile.ZipFile('walk-build/remapped.jar') as b,zipfile.ZipFile('Abyss33RouteQA-PRIVATE.jar','x',compression=zipfile.ZIP_DEFLATED) as o:
 o.writestr('META-INF/mods.toml',a.read('META-INF/mods.toml').replace(b'riftlake61qa',b'abyss33routeqa'))
 for k in b.namelist():
  if k.endswith('.class'):
   assert k.startswith('privateqa/wild275/Abyss33RouteQA')
   o.writestr(k,b.read(k))
PY
sha256sum Abyss33RouteQA-PRIVATE.jar
