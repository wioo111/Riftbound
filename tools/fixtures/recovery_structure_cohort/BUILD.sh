#!/bin/bash
# Explicit root-issued sole Java compiler lease; no production features.
set -euo pipefail
test "$#" = 9
test "$1" = --confirmed-sole-java-slot
D="$(cd "$(dirname "$0")" && pwd)"
J="$(realpath "$2")"; M="$(realpath "$3")"; MSHA="$4"; C="$(realpath "$5")"; R="$(realpath "$6")"; O="$7"; OFFICIAL="$(realpath "$8")"; OSHA="$9"
test "$(pgrep -xc java || true)" -eq 0
echo "$MSHA  $M"|sha256sum -c
# Exact standard ForgeGradle compile-classpath manifest from root build receipt.
test -s "$C"
# Verify the actual official build receipt and every compile dependency, in order.
python -B - "$OFFICIAL" "$OSHA" "$M" "$MSHA" "$C" "$J/java" <<'PYABI'
import hashlib,json,sys
from pathlib import Path
r,m,c,j=map(Path,(sys.argv[1],sys.argv[3],sys.argv[5],sys.argv[6]))
sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
assert sha(r)==sys.argv[2]
o=json.loads(r.read_text())
assert o['ship'] is False and o['mapped']==sys.argv[4]==sha(m) and o['java']==sha(j)
paths=[Path(p) for p in c.read_text().strip().split(':')]
rows=o['actualCompileClasspath']
assert paths and len(paths)==len(rows)
for p,row in zip(paths,rows):
    assert p.name==row['name'] and sha(p)==row['sha256'],p
print('OFFICIAL_ABI',o['sourceCommit'],o['mapped'],len(rows),'classpath entries')
PYABI
test -f "$R/renamer-2.0.4-all.jar" && test -f "$R/mappings.tsrg"
echo "86a5c5d35b87e19c3ea99ffdc6d8e12b2bca3067a646a40a9fd91b6dc0d9376c  $R/renamer-2.0.4-all.jar"|sha256sum -c
echo "bedbe39c5d32a2b2f59889b25eab290db3b0f5c82cdc3ece9ba24a28dfb16c15  $R/mappings.tsrg"|sha256sum -c
"$J/java" -version 2>&1|grep -E 'version "17\.'
test ! -e "$O"
mkdir "$O"; O="$(realpath "$O")";mkdir "$O/observer"
CP="$(cat "$C")";IFS=: read -r -a jars <<< "$CP";libs=()
for j in "${jars[@]}"; do test -f "$j";libs+=(--lib "$j");done
"$J/javac" -J-Xmx320m -J-XX:ActiveProcessorCount=1 -proc:none -cp "$M:$CP" -d "$O/observer" "$D/FirstHostCohort.java" "$D/NativeFixedHostObserver.java"
cp -r "$D/META-INF" "$O/observer/"
"$J/jar" --create --file "$O/observer-mapped.jar" -C "$O/observer" .
"$J/java" -Xmx380m -XX:ActiveProcessorCount=1 -jar "$R/renamer-2.0.4-all.jar" --input "$O/observer-mapped.jar" --output "$O/observer-srg.jar" --names "$R/mappings.tsrg" --lib "$M" "${libs[@]}" --disable-abstract-param >"$O/reobf.log" 2>&1
python -B - "$D" "$O" "$MSHA" "$OFFICIAL" "$OSHA" "$C" <<'PY'
import hashlib,json,sys
from pathlib import Path
d,o=map(Path,sys.argv[1:3]);sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
(o/'observer-manifest.json').write_text(json.dumps(dict(mapped=sys.argv[3],officialReceipt=sys.argv[5],sourceCommit=json.loads(Path(sys.argv[4]).read_text())['sourceCommit'],classpath=sha(Path(sys.argv[6])),observer=sha(o/'observer-srg.jar'),javaSources={n:sha(d/n) for n in ('FirstHostCohort.java','NativeFixedHostObserver.java')},metadata=sha(d/'META-INF/mods.toml')),indent=2)+'\n')
PY
sha256sum "$O/observer-srg.jar" "$O/observer-manifest.json"
