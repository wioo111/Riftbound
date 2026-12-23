#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/../.."
D=qa-farrift63-spawn-worker/relog-edge; C=qa-common/compile
test "$2" = '--confirmed-light-slot'
PARAMS=$(python -B "$(dirname "$D")/pins.py" "$1" --shell)
eval "$PARAMS"
BASE=$PIN_JAR; EXPECT=$PIN_SHA; OUT="$D/build-peace-$PIN_TAG"
test "$(sha256sum "$BASE" | cut -d ' ' -f1)" = "$EXPECT"
test ! -e "$OUT"; test -s "$(dirname "$BASE")/mapped.jar"
for i in 1 2;do m=$(awk '/MemAvailable/{print $2}' /proc/meminfo);test "$m" -ge 3670016;sleep .8;done
PROD_MAP=$(dirname "$BASE")/mapped.jar
J=$(find qa-common/jdk -name javac |head -1); JB=$(dirname "$J")
mkdir -p "$OUT/classes"
"$J" -J-Xmx350m -J-XX:ActiveProcessorCount=1 -proc:none -cp "$PROD_MAP:$C/cp/*" -d "$OUT/classes" "$D/src-peace/privateqa/relog63/Relog.java"
cp -R "$D/src-peace/META-INF" "$OUT/classes/"
cp "$D/src-peace/pack.mcmeta" "$OUT/classes/"
"$JB/jar" --create --file "$OUT/mapped.jar" -C "$OUT/classes" .
set --
for j in "$C"/cp/*.jar; do set -- "$@" --lib "$j"; done
"$JB/java" -Xmx385m -XX:ActiveProcessorCount=1 -jar "$C/tools/renamer-2.0.4-all.jar" --input "$OUT/mapped.jar" --output "$OUT/NEVER-SHIP-WhaleRelog63.jar" --names "$C/tools/mappings.tsrg" --lib "$PROD_MAP" "$@" > "$OUT/remap.log" 2>&1
sha256sum "$BASE" "$OUT/NEVER-SHIP-WhaleRelog63.jar"
