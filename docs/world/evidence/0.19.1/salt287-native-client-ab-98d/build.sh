#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
D=qa-salt287-native
C=qa-common/compile
BASE=qa-integrated-20261223/offline-1047bbfe-full/riftstrata-0.19.1-candidate-complete.jar
EXPECT=98d39e2041c4a04246d5f798509b02368908c4570f542639f077497a3e99ff19
test "$1" = '--confirmed-light-slot'
test "$(sha256sum "$BASE" | cut -d ' ' -f1)" = "$EXPECT"
test ! -e "$D/build"
for i in 1 2;do m=$(awk '/MemAvailable/{print $2}' /proc/meminfo);printf 'BUILD_MEM %s\n' "$m";test "$m" -ge 3670016;sleep 1;done
PROD_MAP=$(dirname "$BASE")/mapped.jar
test "$(sha256sum "$PROD_MAP" | cut -d ' ' -f1)" = '5647aed28ab1348d9c88e501e386717a81ca3d02431ae340bfa51698da3c73e7'
J=$(find qa-common/jdk -name javac | head -1); JB=$(dirname "$J")
mkdir -p "$D/build/pclass" "$D/build/oclass"
"$J" -J-Xmx385m -J-XX:ActiveProcessorCount=1 -proc:none -cp "$PROD_MAP:$C/cp/*" -d "$D/build/pclass" $(find "$D/src" -name '*.java' | sort)
"$J" -J-Xmx345m -J-XX:ActiveProcessorCount=1 -proc:none -cp "$PROD_MAP:$C/cp/*" -d "$D/build/oclass" "$D/observer/privateqa/salt287/SaltWatch.java"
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
