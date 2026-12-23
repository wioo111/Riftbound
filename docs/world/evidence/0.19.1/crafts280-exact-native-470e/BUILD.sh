#!/usr/bin/env bash
set -euo pipefail
D=$(cd "$(dirname "$0")" && pwd); W=$(cd "$D/../.." && pwd)
[[ $# == 5 && $1 == --lightweight-slot-allocated ]] || { echo "usage: bash BUILD.sh --lightweight-slot-allocated PRODUCTION_JAR PRODUCTION_SHA SNAPSHOT_MAPPED_JAR NEW_PRIVATE_BUILD_DIR";exit 2; }
A=$(realpath -e "$2"); ASHA=$3; M=$(realpath -e "$4"); O=$(realpath -m "$5")
[[ "$ASHA" =~ ^[a-f0-9]{64}$ ]]
[[ $(sha256sum "$A" | cut -d' ' -f1) == "$ASHA" ]]
[[ "$O" == "$D/"* && ! -e "$O" ]]
J="$W/qa-common/jdk/jdk-17.0.21.1+2/bin"; T="$W/qa-common/compile/tools"
python -B - "$A" "$M" "$ASHA" "$D/expected-105.txt" <<'PY'
import hashlib,json,sys,zipfile
from pathlib import Path
a,m=map(Path,sys.argv[1:3]); ah=sys.argv[3]
assert m.name=='mapped.jar' and m.parent==a.parent
r=json.loads((m.parent/'receipt.json').read_text())
assert r['complete_sha256']==ah and r.get('source_commit') and r.get('full_checks')
rows=Path(sys.argv[4]).read_text().splitlines()
assert len(rows)==105 and len({x.split()[1] for x in rows})==105
with zipfile.ZipFile(a) as z,zipfile.ZipFile(m) as mm:
 assert z.testzip() is None and mm.testzip() is None and 'dev/riftstrata/Riftstrata.class' in mm.namelist()
 for line in rows:
  num,k,ser,item,count=line.split()
  v=json.loads(z.read('data/riftstrata/recipes/'+k.split(':',1)[1]+'.json'))
  result=v.get('result')
  expected=v['base']['item'] if result is None else (result if isinstance(result,str) else result['item'])
  n=1 if result is None else (v.get('count',1) if isinstance(result,str) else result.get('count',1))
  assert (v['type'],expected,n)==(ser,item,int(count)),line
 print('PRODUCTION_STATIC_105',r['source_commit'],'mapped_sha',hashlib.sha256(m.read_bytes()).hexdigest())
PY
mem(){ awk '/^MemAvailable:/{print $2}' /proc/meminfo; }
gate(){ local m; m=$(mem); if ((m<3670016)); then echo "HOLD compiler memory $m <3670016"; exit 2; fi; }
gate; sleep 2; gate
mkdir -p "$O/classes/META-INF"
cp "$D/mods.toml" "$O/classes/META-INF/mods.toml"
libs=("$M" "$W"/qa-common/compile/cp/*.jar)
cp=$(IFS=:;printf '%s' "${libs[*]}")
"$J/javac" -J-Xmx300m -J-XX:ActiveProcessorCount=1 --release 17 -proc:none -encoding UTF-8 -cp "$cp" -d "$O/classes" "$D/FinalRecipes.java" >"$O/javac.log" 2>&1
(cd "$O/classes"; python -B -m zipfile -c "$O/observer-mapped.jar" *)
args=(); for f in "${libs[@]}"; do args+=(--lib "$f"); done
gate
"$J/java" -Xmx325m -XX:ActiveProcessorCount=1 -jar "$T/renamer-2.0.4-all.jar" --input "$O/observer-mapped.jar" --output "$O/NEVER-SHIP-CRAFTS280-OBSERVER.jar" --map "$T/mappings.tsrg" --threads 1 --disable-abstract-param "${args[@]}" >"$O/observer-remap.log" 2>&1
python -B - "$D" "$A" "$M" "$O" <<'PY'
import hashlib,json,sys,zipfile
from pathlib import Path
d,a,m,o=map(Path,sys.argv[1:]); obs=o/'NEVER-SHIP-CRAFTS280-OBSERVER.jar'
with zipfile.ZipFile(obs) as z:
 assert z.testzip() is None and 'META-INF/mods.toml' in z.namelist()
 assert [n for n in z.namelist() if n.endswith('.class')]==['privateqa/crafts280/FinalRecipes.class']
h=lambda q:hashlib.sha256(q.read_bytes()).hexdigest()
r=json.loads((m.parent/'receipt.json').read_text())
proof=dict(production_sha=h(a),mapped_sha=h(m),source_commit=r['source_commit'],observer_sha=h(obs),
 source_sha=h(d/'FinalRecipes.java'),expected_sha=h(d/'expected-105.txt'),expected_count=105,production_unchanged=True)
assert proof['production_sha']==r['complete_sha256']
(o/'receipt.json').write_text(json.dumps(proof,indent=2)+'\n')
print(json.dumps(proof))
PY
