#!/usr/bin/env bash
set -euo pipefail
test "${1:-}" = --confirmed-light-slot
D=$(dirname "$(realpath "$0")")
S=qa-integrated-20261223/offline-312eca18-full
P="$S/riftstrata-0.19.1-candidate-complete.jar"; M="$S/mapped.jar"; C=qa-common/compile
echo "0a8a6c0b003cc45023a2745eccf3b8085cfa247bab735d641da30bc3e1dcf729  $P" | sha256sum -c
echo "635a0f119ce3d136292e388fd882e882e1bcfd6be14ee7f3c7fdaae5d6486456  $M" | sha256sum -c
for i in 1 2; do test "$(awk '/^MemAvailable:/ {print $2}' /proc/meminfo)" -ge 3670016; sleep .8; done
J=$(dirname "$(find qa-common/jdk -name javac -print -quit)")
path=src/main/java/dev/riftstrata/world/landforms; O="$D/build-312"
test ! -e "$O"; mkdir -p "$O/source/$path" "$O/observer" "$O/changed" "$O/outer/dev/riftstrata/world/landforms"
classes=(CaveLandform UndergroundLake CaveCascade GlacierCave)
files=()
for k in "${classes[@]}";do
 f="$path/$k.java";git -C qa-repo show "312eca18:$f" > "$O/source/$f"; files+=("$O/source/$f")
done
(cd "$O/source"; patch --batch --forward --fuzz=0 -p1 < "$D/old-noise-four.patch")
"$J/javac" -J-Xmx350m -J-XX:ActiveProcessorCount=1 -proc:none -cp "$M:$C/cp/*" -d "$O/changed" "${files[@]}"
"$J/javac" -J-Xmx350m -J-XX:ActiveProcessorCount=1 -proc:none -cp "$M:$C/cp/*" -d "$O/observer" "$D/src/privateqa/oldnoise61/GuardNative.java"
cp -R "$D/src/META-INF" "$D/src/pack.mcmeta" "$O/observer/"
for k in "${classes[@]}";do cp "$O/changed/dev/riftstrata/world/landforms/$k.class" "$O/outer/dev/riftstrata/world/landforms/";done
"$J/jar" --create --file "$O/outer-mapped.jar" -C "$O/outer" .
"$J/jar" --create --file "$O/observer-mapped.jar" -C "$O/observer" .
libs=()
for j in "$C"/cp/*.jar;do libs+=(--lib "$j");done
for kind in outer observer;do
 "$J/java" -Xmx385m -XX:ActiveProcessorCount=1 -jar "$C/tools/renamer-2.0.4-all.jar" --input "$O/$kind-mapped.jar" --output "$O/$kind-srg.jar" --names "$C/tools/mappings.tsrg" --lib "$M" "${libs[@]}" >"$O/$kind-srg.log" 2>&1
done
python -B - "$P" "$O" <<'PY'
import copy,io,sys
from pathlib import Path
from zipfile import ZipFile
p,o=map(Path,sys.argv[1:]); dest=o/'PRIVATE-312-old-noise-B.jar'
allowed={'dev/riftstrata/world/landforms/'+x+'.class' for x in ('CaveLandform','UndergroundLake','CaveCascade','GlacierCave')}
with ZipFile(p) as a,ZipFile(o/'outer-srg.jar') as overlay:
 assert a.testzip() is None and overlay.testzip() is None
 assert {x for x in overlay.namelist() if x.endswith('.class')}==allowed
 with ZipFile(dest,'x') as b:
  for entry in a.infolist():
   name=entry.filename
   b.writestr(copy.copy(entry),overlay.read(name) if name in allowed else a.read(name))
 with ZipFile(dest) as b:
  assert b.testzip() is None and set(a.namelist())==set(b.namelist())
  assert {n for n in a.namelist() if a.read(n)!=b.read(n)}==allowed
with ZipFile(o/'observer-srg.jar') as fixture:
 assert fixture.testzip() is None
 names={n for n in fixture.namelist() if n.endswith('.class')}
 assert names=={'privateqa/oldnoise61/GuardNative'+x+'.class' for x in ('','$NoWriteRegion','$TerrainRead')}
 assert 'META-INF/mods.toml' in fixture.namelist() and 'pack.mcmeta' in fixture.namelist()
PY
sha256sum "$P" "$M" "$O/PRIVATE-312-old-noise-B.jar" "$O/observer-srg.jar" | tee "$O/SHA256SUMS"
