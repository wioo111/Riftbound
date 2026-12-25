#!/bin/bash
# Root-authorized sole Java compile slot only; test source never enters production.
set -euo pipefail
test "$#" = 8
test "$1" = --confirmed-sole-java-slot
D="$(cd "$(dirname "$0")" && pwd)"
J="$(realpath "$2")"; M="$(realpath "$3")"; MSHA="$4"; C="$(realpath "$5")"; CSHA="$6"; R="$(realpath "$7")"; O="$8"
test "$(pgrep -xc java || true)" -eq 0
echo "$MSHA  $M"|sha256sum -c
echo "$CSHA  $C"|sha256sum -c
test -s "$C"
echo "86a5c5d35b87e19c3ea99ffdc6d8e12b2bca3067a646a40a9fd91b6dc0d9376c  $R/renamer-2.0.4-all.jar"|sha256sum -c
echo "bedbe39c5d32a2b2f59889b25eab290db3b0f5c82cdc3ece9ba24a28dfb16c15  $R/mappings.tsrg"|sha256sum -c
"$J/java" -version 2>&1|grep -E 'version "17\.'
test ! -e "$O"
mkdir "$O";O="$(realpath "$O")";mkdir "$O/observer"
CP="$(cat "$C")";IFS=: read -r -a jars <<< "$CP";libs=()
for j in "${jars[@]}";do test -f "$j";libs+=(--lib "$j");done
"$J/javac" -J-Xmx320m -J-XX:ActiveProcessorCount=1 -proc:none -cp "$M:$CP" -d "$O/observer" "$D/AdaptiveCacheParity.java"
cp -r "$D/META-INF" "$O/observer/"
"$J/jar" --create --file "$O/observer-mapped.jar" -C "$O/observer" .
"$J/java" -Xmx380m -XX:ActiveProcessorCount=1 -jar "$R/renamer-2.0.4-all.jar" --input "$O/observer-mapped.jar" --output "$O/observer-srg.jar" --names "$R/mappings.tsrg" --lib "$M" "${libs[@]}" --disable-abstract-param >"$O/reobf.log" 2>&1
python -B - "$D" "$O" "$MSHA" "$CSHA" <<'PY'
import hashlib,json,sys
from pathlib import Path
d,o=map(Path,sys.argv[1:3]);sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
r=dict(mapped=sys.argv[3],classpath=sys.argv[4],observer=sha(o/'observer-srg.jar'),
       javaSource=sha(d/'AdaptiveCacheParity.java'),metadata=sha(d/'META-INF/mods.toml'),
       buildSource=sha(d/'BUILD.sh'),runSource=sha(d/'RUN.py'),compareSource=sha(d/'COMPARE.py'))
(o/'observer-manifest.json').write_text(json.dumps(r,indent=2)+'\n')
PY
sha256sum "$O/observer-srg.jar" "$O/observer-manifest.json"
