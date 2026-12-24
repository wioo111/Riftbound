#!/usr/bin/env bash
set -euo pipefail
[[ ${1:-} == --root-approved ]] || exit 2
D=$(cd "$(dirname "$0")"&&pwd); W=/workspace/scratch/8b668d397669
A=/tmp/rift-cold-king-build/PRIVATE-IMMERSION-23e8a836-complete.jar
M=/tmp/rift-cold-king-build/mapped.jar
[[ $(sha256sum "$A"|cut -d' ' -f1) == 92311d0e4df2789490bb6a5f923a47fcd4be5b76a74ff9208737fc4c444bc15a ]]
[[ $(sha256sum "$M"|cut -d' ' -f1) == e35db17d64e2de80f2e0a44d2e1c6b6f4f12d776dfd27c20f869efb0dc99780c ]]
[[ $(sha256sum "$D/MatPaneNative.java"|cut -d' ' -f1) == da784e6f622c2606f22e531f2156ac5079b6f76b88cfa95b418e891c7900d6ce ]]
check(){ local m; m=$(awk '/^MemAvailable:/{print $2}' /proc/meminfo); ((m>=3670016)); }
check; sleep 2; check
[[ $(df -BM --output=avail "$W"|tail -1|tr -dc 0-9) -ge 170 ]]
J="$W/qa-common/jdk/jdk-17.0.21.1+2/bin"; T="$W/qa-common/compile/tools"; O="$D/build"
[[ ! -e "$O" ]]; mkdir -p "$O/classes/META-INF"
cp "$W/qa-events-20261223/r4/classes/META-INF/mods.toml" "$O/classes/META-INF/"
libs=("$M" "$W"/qa-common/compile/cp/*.jar); cp=$(IFS=:;printf '%s' "${libs[*]}")
"$J/javac" -J-Xmx310m -J-XX:ActiveProcessorCount=1 --release 17 -proc:none -encoding UTF-8 -cp "$cp" -d "$O/classes" "$D/MatPaneNative.java" >"$O/javac.log" 2>&1
(cd "$O/classes" && python -B -m zipfile -c "$O/observer-mapped.jar" *)
args=();for f in "${libs[@]}";do args+=(--lib "$f");done
check
"$J/java" -Xmx330m -XX:ActiveProcessorCount=1 -jar "$T/renamer-2.0.4-all.jar" --input "$O/observer-mapped.jar" --output "$O/NEVER-SHIP-MatPaneNative.jar" --map "$T/mappings.tsrg" --threads 1 --disable-abstract-param "${args[@]}" >"$O/remap.log" 2>&1
python -B - "$O/NEVER-SHIP-MatPaneNative.jar" <<'PY2'
import zipfile,sys,hashlib
from pathlib import Path
p=Path(sys.argv[1])
with zipfile.ZipFile(p) as z:
 assert z.testzip() is None and 'META-INF/mods.toml' in z.namelist()
 assert 'privateqa/worldevents/MatPaneNative.class' in z.namelist() and all(n.startswith('privateqa/')for n in z.namelist()if n.endswith('.class'))
print(hashlib.sha256(p.read_bytes()).hexdigest(),p)
PY2
