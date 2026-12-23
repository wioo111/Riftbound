#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
D=qa-farrift63-route-worker; C=qa-common/compile
BASE=$(realpath "$1"); EXPECT=$2
test "$3" = '--confirmed-light-slot'
test "$(sha256sum "$BASE" | cut -d ' ' -f1)" = "$EXPECT"
test ! -e "$D/build-r3"; test -s "$(dirname "$BASE")/mapped.jar"
python -B "$D/check_source.py"
for i in 1 2;do m=$(awk '/MemAvailable/{print $2}' /proc/meminfo);test "$m" -ge 3670016;sleep .8;done
PROD_MAP=$(dirname "$BASE")/mapped.jar
J=$(find qa-common/jdk -name javac |head -1); JB=$(dirname "$J")
mkdir -p "$D/build-r3/classes"
"$J" -J-Xmx350m -J-XX:ActiveProcessorCount=1 -proc:none -cp "$PROD_MAP:$C/cp/*" -d "$D/build-r3/classes" "$D/src/privateqa/farrift63/FarWalk.java"
cp -R "$D/src/META-INF" "$D/build-r3/classes/"
"$JB/jar" --create --file "$D/build-r3/mapped.jar" -C "$D/build-r3/classes" .
set --
for j in "$C"/cp/*.jar; do set -- "$@" --lib "$j"; done
"$JB/java" -Xmx385m -XX:ActiveProcessorCount=1 -jar "$C/tools/renamer-2.0.4-all.jar" --input "$D/build-r3/mapped.jar" --output "$D/build-r3/NEVER-SHIP-FarRift63.jar" --names "$C/tools/mappings.tsrg" --lib "$PROD_MAP" "$@" > "$D/build-r3/remap.log" 2>&1
sha256sum "$BASE" "$D/build-r3/NEVER-SHIP-FarRift63.jar"
