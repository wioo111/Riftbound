#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
D=qa-presence-brain-observer-253; C=qa-common/compile
BASE=$(realpath "$1"); EXPECT=$2
test "$3" = '--confirmed-light-slot'
test "$(sha256sum "$BASE" | cut -d ' ' -f1)" = "$EXPECT"
test ! -e "$D/build"
for i in 1 2;do m=$(awk '/MemAvailable/{print $2}' /proc/meminfo);test "$m" -ge 3670016;sleep .8;done
PROD_MAP=$(dirname "$BASE")/mapped.jar
test -s "$PROD_MAP"
J=$(find qa-common/jdk -name javac |head -1); JB=$(dirname "$J")
mkdir -p "$D/build/pclass" "$D/build/oclass"
"$J" -J-Xmx385m -J-XX:ActiveProcessorCount=1 -proc:none -cp "$PROD_MAP:$C/cp/*" -d "$D/build/pclass" "$D/src/dev/riftstrata/client/BrainRenderer.java"
"$J" -J-Xmx345m -J-XX:ActiveProcessorCount=1 -proc:none -cp "$PROD_MAP:$C/cp/*" -d "$D/build/oclass" "$D/observer/privateqa/brain253/BrainWatch.java"
cp -R "$D/observer/META-INF" "$D/build/oclass/"
"$JB/jar" --create --file "$D/build/prod-mapped.jar" -C "$D/build/pclass" .
"$JB/jar" --create --file "$D/build/obs-mapped.jar" -C "$D/build/oclass" .
set --
for j in "$C"/cp/*.jar; do set -- "$@" --lib "$j"; done
for m in prod obs; do
 "$JB/java" -Xmx385m -XX:ActiveProcessorCount=1 -jar "$C/tools/renamer-2.0.4-all.jar" \
 --input "$D/build/$m-mapped.jar" --output "$D/build/$m-forward.jar" --names "$C/tools/mappings.tsrg" \
 --lib "$PROD_MAP" "$@" > "$D/build/$m-remap.log" 2>&1
done
python -B "$D/overlay.py" "$BASE" "$EXPECT"
