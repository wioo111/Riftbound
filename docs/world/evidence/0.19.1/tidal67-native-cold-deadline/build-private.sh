#!/usr/bin/env bash
set -euo pipefail
D=/tmp/rift67-fish/r7-cold-fixed
C="$PWD/qa-common/compile"
BASE="$PWD/qa-integrated-20261223/offline-0f85153e-full"
J="$PWD/qa-common/jdk/jdk-17.0.21.1+2/bin"
for i in 1 2; do [ "$(awk '/^MemAvailable:/{print $2}' /proc/meminfo)" -ge 3670016 ]; sleep 2; done
mkdir "$D/classes"
"$J/javac" -J-Xmx300m -J-XX:ActiveProcessorCount=1 -proc:none -cp "$BASE/mapped.jar:$C/cp/*" -d "$D/classes" "$D/TidalEcho.java"
"$J/jar" --create --file "$D/mapped.jar" -C "$D/classes" .
set --
for j in "$C"/cp/*.jar; do set -- "$@" --lib "$j"; done
"$J/java" -Xmx380m -XX:ActiveProcessorCount=1 -jar "$C/tools/renamer-2.0.4-all.jar" --input "$D/mapped.jar" --output "$D/forward.jar" --names "$C/tools/mappings.tsrg" --lib "$BASE/mapped.jar" "$@" > "$D/remap.log" 2>&1
python -B - "$D" "$BASE/riftstrata-0.19.1-candidate-complete.jar" <<'PY'
from pathlib import Path
from zipfile import ZipFile
from hashlib import sha256
import sys,json,shutil
d,a=map(Path,sys.argv[1:]);p=d/'PRIVATE-only-TidalEcho-complete.jar'
name='dev/riftstrata/world/echoes/TidalEcho.class'
with ZipFile(a) as s,ZipFile(d/'forward.jar') as f,ZipFile(p,'w') as o:
 b=f.read(name)
 assert b'm_143340_' in b and b'isPositionEntityTicking' not in b
 for i in s.infolist():o.writestr(i,b if i.filename==name else s.read(i.filename))
with ZipFile(a) as s,ZipFile(p) as o:
 assert s.namelist()==o.namelist() and o.testzip() is None
 assert [i for i in s.namelist() if s.read(i)!=o.read(i)]==[name]
h=lambda p:sha256(p.read_bytes()).hexdigest()
diag=Path('/tmp/rift67-fish/r6-cold-readout')
for q in ['observer.sha256','TidalFish67-PRIVATE.jar']:shutil.copyfile(diag/q,d/q)
s=(diag/'tidal-owner.py').read_text().replace('117b5eeb34689d492e7f57b8396a5c366e93b054daf5484b5d23a917dc12f372',h(p)).replace('25970','25971')
compile(s,str(d/'tidal-owner.py'),'exec');(d/'tidal-owner.py').write_text(s)
m=dict(base=h(a),candidate=h(p),observer=h(d/'TidalFish67-PRIVATE.jar'),changes=[name],patch=h(d/'production.patch'))
(d/'manifest.json').write_text(json.dumps(m,indent=2)+'\n')
print(json.dumps(m))
PY
