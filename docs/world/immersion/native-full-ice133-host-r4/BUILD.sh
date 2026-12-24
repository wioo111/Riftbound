#!/usr/bin/env bash
set -euo pipefail
D=$(cd "$(dirname "$0")"&&pwd); W=/workspace/scratch/8b668d397669
[[ "${1:-}" == --root-compile-slot && $# == 3 ]]||{ echo 'usage BUILD.sh --root-compile-slot mapped.jar map_sha';exit 2;}
M=$(realpath "$2");MSHA=$3;[[ "$MSHA" == c83ab02b75f5b4dd8b4d0653873995f99718e18db39301e32d5e63ee8be837ba ]];echo "$MSHA  $M"|sha256sum -c
J="$W/qa-common/jdk/jdk-17.0.21.1+2/bin";C="$W/qa-common/compile";O="$D/build"
check(){ local m; m=$(awk '/^MemAvailable:/{print $2}' /proc/meminfo);((m>=3670016));}
check;sleep 2;check;[[ ! -e "$O" ]];mkdir -p "$O/classes/META-INF"
cp "$D/mods.toml" "$O/classes/META-INF/"
"$J/javac" -J-Xmx310m -J-XX:ActiveProcessorCount=1 --release 17 -encoding UTF-8 -proc:none -cp "$M:$C/cp/*" -d "$O/classes" "$D/FullIceDetachedProbe.java" > "$O/compile.log" 2>&1
(cd "$O/classes";python -B -m zipfile -c "$O/observer-mapped.jar" *)
libs=();for f in "$M" "$C"/cp/*.jar;do libs+=(--lib "$f");done
check
"$J/java" -Xmx330m -XX:ActiveProcessorCount=1 -jar "$C/tools/renamer-2.0.4-all.jar" --input "$O/observer-mapped.jar" --output "$O/NEVER-SHIP-observer.jar" --map "$C/tools/mappings.tsrg" --threads 1 "${libs[@]}" > "$O/remap.log" 2>&1
python -B - "$O" <<'PY'
from pathlib import Path
from zipfile import ZipFile
import hashlib,json,sys
p=Path(sys.argv[1]);j=p/'NEVER-SHIP-observer.jar';H=lambda f:hashlib.sha256(f.read_bytes()).hexdigest()
with ZipFile(j)as z:assert z.testzip()is None and {n for n in z.namelist()if n.endswith('.class')}=={'privateqa/full133/FullIceDetachedProbe.class'}
(p/'receipt.json').write_text(json.dumps(dict(observer=H(j),source=H(p.parent/'FullIceDetachedProbe.java')),indent=2)+'\n')
PY
