#!/usr/bin/env bash
set -euo pipefail
D=/tmp/rift107-button-echo-r2
BASE=/tmp/rift-cold-king-build
C="$PWD/qa-common/compile"
J="$PWD/qa-common/jdk/jdk-17.0.21.1+2/bin"
for i in 1 2; do [ "$(awk '/^MemAvailable:/{print $2}' /proc/meminfo)" -ge 3670016 ]; sleep 2; done
echo "e35db17d64e2de80f2e0a44d2e1c6b6f4f12d776dfd27c20f869efb0dc99780c  $BASE/mapped.jar" | sha256sum -c
mkdir "$D/classes"
"$J/javac" -J-Xmx300m -J-XX:ActiveProcessorCount=1 -proc:none -cp "$BASE/mapped.jar:$C/cp/*" -d "$D/classes" "$D/RailButton107.java"
python -B - "$D" <<'INNER'
import sys,zipfile,pathlib
d=pathlib.Path(sys.argv[1])
with zipfile.ZipFile('qa-farrift62/cold-v1/NEVER-SHIP-Rift62ColdQA.jar') as a:
 p=d/'classes/META-INF';p.mkdir();(p/'mods.toml').write_bytes(a.read('META-INF/mods.toml'))
INNER
"$J/jar" --create --file "$D/observer-mapped.jar" -C "$D/classes" .
set --
for j in "$C"/cp/*.jar; do set -- "$@" --lib "$j"; done
"$J/java" -Xmx380m -XX:ActiveProcessorCount=1 -jar "$C/tools/renamer-2.0.4-all.jar" --input "$D/observer-mapped.jar" --output "$D/NEVER-SHIP-Observer.jar" --names "$C/tools/mappings.tsrg" --lib "$BASE/mapped.jar" "$@" > "$D/observer-remap.log" 2>&1
python -B - "$D" "$BASE/PRIVATE-IMMERSION-23e8a836-complete.jar" <<'INNER'
from pathlib import Path
import zipfile,sys,hashlib,json
d=Path(sys.argv[1]);stock=Path(sys.argv[2]);sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
assert sha(stock)=='92311d0e4df2789490bb6a5f923a47fcd4be5b76a74ff9208737fc4c444bc15a'
old=d.with_name('rift107-button-echo')
prior=json.loads((old/'build-receipt.json').read_text());out=d/'PRIVATE-107-B-complete.jar'
assert sha(out)==prior['candidate'] and sha(d/'RailwayRepairEcho.java')=='2d1b8cbf799e365a5095b6c8677dac03c8a036fe4c7bbb97f0a147073d2a8fa6'
with zipfile.ZipFile(stock) as a,zipfile.ZipFile(out) as b:
 assert b.testzip() is None
 diff={n for n in set(a.namelist())&set(b.namelist()) if a.read(n)!=b.read(n)}
 added=set(b.namelist())-set(a.namelist())
 assert diff=={'dev/riftstrata/world/echoes/RailwayRepairEcho.class'} and added=={'dev/riftstrata/world/echoes/RailwayRepairEcho$ButtonQuery.class'} and not set(a.namelist())-set(b.namelist())
 receipt={'source':sha(d/'RailButton107.java'),'stock':sha(stock),'candidate':sha(out),'observer':sha(d/'NEVER-SHIP-Observer.jar'),'changed':sorted(diff),'added':sorted(added)}
 (d/'build-receipt.json').write_text(json.dumps(receipt,indent=2)+'\n')
 print(receipt)
INNER
sha256sum "$D/NEVER-SHIP-Observer.jar" | awk '{print $1}' > "$D/observer.sha256"
