#!/usr/bin/env bash
set -euo pipefail
D=$(cd "$(dirname "$0")" && pwd); W=/workspace/scratch/8b668d397669
[[ "${1:-}" == --root-compile-slot ]] || { echo "Explicit private compile slot required"; exit 2; }
A=/tmp/rift-watchtower-final-build/PRIVATE-IMMERSION-b7952dce-complete.jar
M=/tmp/rift-watchtower-final-build/mapped.jar
[[ $(sha256sum "$A"|cut -d' ' -f1) == bd5be8d14dc42110fe46610b27e9539c35746700405dd173495325a5c5a530d8 ]]
[[ $(sha256sum "$M"|cut -d' ' -f1) == e4ec7bacd549d988a0d6f8f45d8f319fa66e790c9b0a8b98f93a15677ade3a64 ]]
check(){ local m; m=$(awk '/^MemAvailable:/{print $2}' /proc/meminfo); ((m>=3670016)); }
check;sleep 2;check
J="$W/qa-common/jdk/jdk-17.0.21.1+2/bin";T="$W/qa-common/compile/tools"; O="$D/build"
[[ ! -e "$O/observer-srg.jar" ]]
mkdir -p "$O/classes/META-INF"
cp "$D/mods.toml" "$O/classes/META-INF/"
libs=("$M" "$W"/qa-common/compile/cp/*.jar);cp=$(IFS=:;printf '%s' "${libs[*]}")
"$J/javac" -J-Xmx310m -J-XX:ActiveProcessorCount=1 --release 17 -proc:none -encoding UTF-8 -cp "$cp" -d "$O/classes" "$D/Coalesce271Probe.java" >"$O/javac.log" 2>&1
(cd "$O/classes"&&python -B -m zipfile -c "$O/observer-mapped.jar" *)
args=();for f in "${libs[@]}";do args+=(--lib "$f");done
check
"$J/java" -Xmx330m -XX:ActiveProcessorCount=1 -jar "$T/renamer-2.0.4-all.jar" --input "$O/observer-mapped.jar" --output "$O/observer-srg.jar" --map "$T/mappings.tsrg" --threads 1 --disable-abstract-param "${args[@]}" >"$O/remap.log" 2>&1
python -B - "$O/observer-srg.jar" <<'PY2'
from zipfile import ZipFile
from pathlib import Path
import hashlib,sys,json
p=Path(sys.argv[1]);h=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
with ZipFile(p) as z:
 assert z.testzip() is None
 assert set(n for n in z.namelist() if n.endswith('.class'))=={'privateqa/coalesce271/Coalesce271Probe.class'}
 assert 'META-INF/mods.toml' in z.namelist()
print(h(p))
(p.parent/'receipt.json').write_text(json.dumps(dict(baseline='bd5be8d14dc42110fe46610b27e9539c35746700405dd173495325a5c5a530d8',mapped='e4ec7bacd549d988a0d6f8f45d8f319fa66e790c9b0a8b98f93a15677ade3a64',observer=h(p),source=h(p.parent.parent/'Coalesce271Probe.java')),indent=2)+'\n')
PY2
