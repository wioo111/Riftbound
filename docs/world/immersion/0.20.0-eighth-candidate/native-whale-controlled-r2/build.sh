#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
w="$(realpath ../..)"
j="$(echo "$w"/qa-common/jdk/jdk-17*/bin)"
mapped="$(realpath "$1")"
[[ "$(sha256sum "$mapped" | cut -d' ' -f1)" == "$2" ]]
[[ "$mapped" == "$w/immersion-spec-20261224/qa-fc9acca0/mapped.jar" ]]
mem(){ awk '/^MemAvailable:/{print $2}' /proc/meminfo; }
a=$(mem);sleep 2;b=$(mem);[[ "$a" -ge 3670016 && "$b" -ge 3670016 ]] || exit 2
[[ ! -e classes && ! -e NEVER-SHIP-whale-follow8-r2.jar ]]
cp="$mapped:$(echo "$w"/qa-common/compile/cp/*.jar | tr ' ' :)"
mkdir -p classes
"$j/javac" -J-Xmx300m -J-XX:ActiveProcessorCount=1 -cp "$cp" -d classes WhaleFollowObserver.java > compile.log 2>&1
"$j/jar" --create --file mapped.jar -C classes .
libs=();for l in "$mapped" "$w"/qa-common/compile/cp/*.jar;do libs+=(--lib "$l");done
"$j/java" -Xmx380m -XX:ActiveProcessorCount=1 -jar "$w/qa-common/compile/tools/renamer-2.0.4-all.jar" --input mapped.jar --output remapped.jar --map "$w/qa-common/compile/tools/mappings.tsrg" --threads 1 "${libs[@]}" > remap.log 2>&1
python -B - <<'PY'
import zipfile
with zipfile.ZipFile('../NEVER-SHIP-immersion-scenes.jar') as old,zipfile.ZipFile('remapped.jar') as source,zipfile.ZipFile('NEVER-SHIP-whale-follow8-r2.jar','x') as out:
 for n in source.namelist():out.writestr(n,source.read(n))
 out.writestr('META-INF/mods.toml',old.read('META-INF/mods.toml'))
assert zipfile.ZipFile('NEVER-SHIP-whale-follow8-r2.jar').testzip() is None
PY
sha256sum NEVER-SHIP-whale-follow8-r2.jar
