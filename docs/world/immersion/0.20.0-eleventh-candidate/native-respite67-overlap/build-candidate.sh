#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
w="$(realpath ..)";j="$(echo "$w"/qa-common/jdk/jdk-17*/bin)"
mapped="$(realpath "$1")";product="$(realpath "$3")"
[[ $(sha256sum "$mapped"|cut -d' ' -f1) == "$2" && $(sha256sum "$product"|cut -d' ' -f1) == "$4" ]]
mem(){ awk '/^MemAvailable:/{print $2}' /proc/meminfo; }
a=$(mem);sleep 2;b=$(mem);[[ "$a" -ge 3670016 && "$b" -ge 3670016 ]]
[[ ! -e overlay-classes && ! -e PRIVATE-Respite67Discrete-B.jar ]]
mkdir -p overlay-classes unit-A unit-B
cp="$mapped:$(echo "$w"/qa-common/compile/cp/*.jar | tr ' ' :)"
"$j/javac" -J-Xmx250m -J-XX:ActiveProcessorCount=1 -cp "$cp" -d overlay-classes RespiteWindow.java
"$j/javac" -J-Xmx200m -J-XX:ActiveProcessorCount=1 -d unit-A "$w/immersion-worktrees/integration/src/main/java/dev/riftstrata/world/echoes/RespiteWindow.java" RespiteOverlapProbe.java
"$j/javac" -J-Xmx200m -J-XX:ActiveProcessorCount=1 -d unit-B RespiteWindow.java RespiteOverlapProbe.java
"$j/java" -Xmx120m -XX:ActiveProcessorCount=1 -cp unit-A dev.riftstrata.world.echoes.RespiteOverlapProbe A | tee unit-A.log
"$j/java" -Xmx120m -XX:ActiveProcessorCount=1 -cp unit-B dev.riftstrata.world.echoes.RespiteOverlapProbe B | tee unit-B.log
"$j/jar" --create --file overlay-mapped.jar -C overlay-classes .
libs=();for l in "$mapped" "$w"/qa-common/compile/cp/*.jar;do libs+=(--lib "$l");done
"$j/java" -Xmx350m -XX:ActiveProcessorCount=1 -jar "$w/qa-common/compile/tools/renamer-2.0.4-all.jar" --input overlay-mapped.jar --output overlay-srg.jar --map "$w/qa-common/compile/tools/mappings.tsrg" --threads 1 "${libs[@]}" > candidate-remap.log 2>&1
python -B - "$product" <<'PY'
import zipfile,sys,hashlib,json
stock=sys.argv[1];out='PRIVATE-Respite67Discrete-B.jar'
names={'dev/riftstrata/world/echoes/RespiteWindow.class','dev/riftstrata/world/echoes/RespiteWindow$Zone.class'}
with zipfile.ZipFile(stock) as a,zipfile.ZipFile('overlay-srg.jar')as b,zipfile.ZipFile(out,'x')as z:
 assert names<=set(a.namelist()) and names<=set(b.namelist())
 for e in a.infolist():z.writestr(e,b.read(e.filename)if e.filename in names else a.read(e.filename))
with zipfile.ZipFile(stock)as a,zipfile.ZipFile(out)as b:
 assert a.namelist()==b.namelist() and b.testzip() is None
 assert {n for n in a.namelist() if a.read(n)!=b.read(n)}==names
print(hashlib.sha256(open(out,'rb').read()).hexdigest())
PY
