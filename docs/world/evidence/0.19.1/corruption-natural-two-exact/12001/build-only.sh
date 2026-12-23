#!/bin/bash
set -euo pipefail
X=$(cd "$(dirname "$0")";pwd)
W=$PWD
if (( $# != 4 )); then echo "usage: build-only.sh <exact jar> <sha256> <mapped jar> <mapped sha256>" >&2; exit 2; fi
P=$(realpath "$1"); S=$2; prod=$(realpath "$3"); M=$4
printf '%s  %s\n' "$S" "$P" "$M" "$prod" | sha256sum -c -
for n in 1 2; do
 awk '/^MemAvailable:/ {exit !($2 >= 3670016)}' /proc/meminfo
 sleep 1
done
J="$W/qa-common/jdk/jdk-17.0.21.1+2/bin"; deps=()
mapfile -t deps < <(find "$W/qa-common/compile/cp" -name '*.jar' |sort)
cp="$prod:$(IFS=:; echo "${deps[*]}")"
cd "$X"; test ! -e "$X/classes"; mkdir "$X/classes"
"$J/javac" -J-Xmx220m -J-XX:ActiveProcessorCount=1 -proc:none --release 17 -cp "$cp" -d "$X/classes" "$X/CorruptionTwo35.java"
(cd "$X/classes";zip -qr "$X/mapped.jar" privateqa)
art=(); for f in "$prod" "${deps[@]}"; do art+=(--lib "$f"); done
"$J/java" -Xmx260m -XX:ActiveProcessorCount=1 -jar "$W/qa-common/compile/tools/renamer-2.0.4-all.jar" --input "$X/mapped.jar" --output "$X/remapped.jar" --map "$W/qa-common/compile/tools/mappings.tsrg" --threads 1 "${art[@]}" > "$X/art.log" 2>&1
python -B - "$X" <<'PY'
from pathlib import Path
import sys,zipfile
x=Path(sys.argv[1])
with zipfile.ZipFile('/tmp/rift35-corruption/CorruptionSeal35-PRIVATE.jar') as a,zipfile.ZipFile(x/'remapped.jar') as b,zipfile.ZipFile(x/'CorruptionTwo35-PRIVATE.jar','x',compression=zipfile.ZIP_DEFLATED) as out:
 out.writestr('META-INF/mods.toml',a.read('META-INF/mods.toml').replace(b'corruptionseal35qa',b'corruptiontwo35qa'))
 k='privateqa/corrtwo/CorruptionTwo35.class';out.writestr(k,b.read(k))
PY
python -B "$X/owner.py" --workspace "$W" stage A "$X/native-12001" --seed 12001 --warm "$W/qa-surface61-1229/native-A/Surface61Synthetic" --stock "$P" --stock-sha "$S"
python -B "$X/owner.py" --workspace "$W" stage A "$X/native-minus" --seed -50119 --warm "$W/qa-wildlife-20261223/runtime-20261222-165133/Wild275Synthetic" --stock "$P" --stock-sha "$S"
sha256sum "$X"/{CorruptionTwo35.java,CorruptionTwo35-PRIVATE.jar,owner.py}
