#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
w="$(realpath ..)"
j=$(echo "$w"/qa-common/jdk/jdk-17*/bin)
mapped="$(realpath "$1")"
[[ "$(sha256sum "$mapped" | cut -d' ' -f1)" == "$2" ]]
cp="$mapped:$(echo "$w"/qa-common/compile/cp/*.jar | tr ' ' :)"
mkdir -p classes
"$j/javac" -J-Xmx380m -J-XX:ActiveProcessorCount=1 -cp "$cp" -d classes FourCache260.java > compile.log 2>&1
"$j/jar" --create --file mapped.jar -C classes .
libs=(); for l in "$mapped" "$w"/qa-common/compile/cp/*.jar; do libs+=(--lib "$l"); done
"$j/java" -Xmx420m -XX:ActiveProcessorCount=1 -jar "$w/qa-common/compile/tools/renamer-2.0.4-all.jar" --input mapped.jar --output remapped.jar --map "$w/qa-common/compile/tools/mappings.tsrg" --threads 1 "${libs[@]}" > remap.log 2>&1
python -B - <<'PY'
import zipfile
p='../qa-wildlife-20261223/wild255-negative-v2/dog-only/NEVER-SHIP-dog255-path-control.jar'
with zipfile.ZipFile(p) as old,zipfile.ZipFile('remapped.jar') as source,zipfile.ZipFile('NEVER-SHIP-abyss50-ratio948.jar','w') as o:
 for n in source.namelist():o.writestr(n,source.read(n))
 o.writestr('META-INF/mods.toml',old.read('META-INF/mods.toml').replace(b'[0.19.1]',b'[0.20.0]').replace(b'riftwild275qa',b'fourcache260qa'))
assert zipfile.ZipFile('NEVER-SHIP-abyss50-ratio948.jar').testzip() is None
PY
sha256sum NEVER-SHIP-abyss50-ratio948.jar
