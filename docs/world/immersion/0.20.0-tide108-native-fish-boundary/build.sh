#!/bin/bash
set -euo pipefail
D=$(cd "$(dirname "$0")";pwd);W=$(pwd);C="$W/qa-common/compile";J="$W/qa-common/jdk/jdk-17.0.21.1+2/bin"
M=/tmp/rift-cold-king-build/mapped.jar
echo "e35db17d64e2de80f2e0a44d2e1c6b6f4f12d776dfd27c20f869efb0dc99780c  $M"|sha256sum -c
for i in 1 2;do test "$(awk '/^MemAvailable:/{print $2}' /proc/meminfo)" -ge 3670016;sleep 1;done
test ! -e "$D/build";mkdir -p "$D/build/classes"
"$J/javac" -J-Xmx350m -J-XX:ActiveProcessorCount=1 --release 17 -proc:none -cp "$M:$C/cp/*" -d "$D/build/classes" "$D/src/SeepSwimFixture.java" > "$D/build/compile.log" 2>&1
cp -r "$D/src/META-INF" "$D/src/pack.mcmeta" "$D/build/classes/"
"$J/jar" --create --file "$D/build/mapped.jar" -C "$D/build/classes" .
libs=();for j in "$C"/cp/*.jar;do libs+=(--lib "$j");done
"$J/java" -Xmx385m -XX:ActiveProcessorCount=1 -jar "$C/tools/renamer-2.0.4-all.jar" --input "$D/build/mapped.jar" --output "$D/build/NEVER-SHIP-Tide108FishBoundary.jar" --names "$C/tools/mappings.tsrg" --lib "$M" "${libs[@]}" > "$D/build/remap.log" 2>&1
sha256sum "$D/build/NEVER-SHIP-Tide108FishBoundary.jar"
