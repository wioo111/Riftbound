#!/bin/bash
set -euo pipefail
cd /workspace/scratch/8b668d397669
d="$PWD/qa-wildlife-20261223/drowner-shore-fix"
base="$PWD/qa-integrated-20261223/offline-1df3d6d7-full"
J="$PWD/qa-common/jdk/jdk-17.0.21.1+2/bin"
a="$base/riftstrata-0.19.1-candidate-complete.jar"
echo 'ef53192377a1c3f8f222b703f1003ef7fbeac91771a02263a1449248d3df1c82  '"$a" | sha256sum -c -
awk '/MemAvailable/{print; if($2<2600000)exit 1}' /proc/meminfo
mkdir -p "$d/patch-classes"
"$J/javac" -J-Xmx256m -J-XX:ActiveProcessorCount=1 --release 17 -encoding UTF-8 -proc:none -cp "$base/mapped.jar:qa-common/compile/cp/*" -d "$d/patch-classes" "$d/src/main/java/dev/riftstrata/world/wildlife/LongNightHabitat.java" "$d/src/main/java/dev/riftstrata/world/wildlife/LongNightBeast.java"
"$J/jar" --create --file "$d/patch-mapped.jar" -C "$d/patch-classes" .
"$J/java" -Xmx300m -XX:ActiveProcessorCount=1 -jar qa-common/compile/tools/renamer-2.0.4-all.jar --input "$d/patch-mapped.jar" --output "$d/patch-remapped.jar" --map qa-common/compile/tools/mappings.tsrg --threads 1 --disable-abstract-param --lib "$base/mapped.jar" $(for f in "$PWD"/qa-common/compile/cp/*.jar; do printf -- '--lib %s ' "$f"; done) >"$d/patch-remap.log" 2>&1
python - <<'PY'
from zipfile import ZipFile
from pathlib import Path
from hashlib import sha256
import json
d=Path('qa-wildlife-20261223/drowner-shore-fix')
base=Path('qa-integrated-20261223/offline-1df3d6d7-full')
a=base/'riftstrata-0.19.1-candidate-complete.jar'
b=d/'PRIVATE-drowner-shore-complete.jar'
replace={'dev/riftstrata/world/wildlife/LongNightHabitat.class','dev/riftstrata/world/wildlife/LongNightBeast$Drowner.class'}
with ZipFile(a) as old,ZipFile(d/'patch-remapped.jar') as patch,ZipFile(b,'x') as z:
 assert replace<=set(patch.namelist())
 for info in old.infolist():
  name=info.filename
  z.writestr(info,patch.read(name) if name in replace else old.read(name))
with ZipFile(a) as old,ZipFile(b) as n:
 assert n.testzip() is None
 assert set(old.namelist())==set(n.namelist())
 changed={name for name in old.namelist() if old.read(name)!=n.read(name)}
 assert changed==replace,changed
def sha(f):return sha256(Path(f).read_bytes()).hexdigest()
o={'baseline_source':'1df3d6d76a6bdf8c526e13133f06b36995cdcbca392ae484d660a4faf2408924','baseline_sha':sha(a),'private_candidate_sha':sha(b),'patch_sha':sha(d/'drowner-shallow-water.patch'),'two_changed_class_entries':sorted(changed),'private_candidate':True}
(d/'private-build-receipt.json').write_text(json.dumps(o,indent=2)+'\n')
print(o)
PY
"$J/javap" -p -c -classpath "$a" 'dev.riftstrata.world.wildlife.LongNightBeast$Drowner' >"$d/old-drowner.javap"
"$J/javap" -p -c -classpath "$d/PRIVATE-drowner-shore-complete.jar" 'dev.riftstrata.world.wildlife.LongNightBeast$Drowner' >"$d/new-drowner.javap"
"$J/javap" -p -c -classpath "$d/PRIVATE-drowner-shore-complete.jar" 'dev.riftstrata.world.wildlife.LongNightHabitat' >"$d/new-habitat.javap"
