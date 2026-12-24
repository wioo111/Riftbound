#!/usr/bin/env bash
set -euo pipefail
test "${1:-}" = --confirmed-light-slot
D=/tmp/rift61-hydrothermal-capped-r2
P=/tmp/rift271-firsttrail-veto/PRIVATE-271-B-complete.jar
M=/tmp/rift-final-c5499ad7-build/mapped.jar
B=/tmp/rift61-hydrothermal-capped/build/PRIVATE-capped-vent-B.jar
C=qa-common/compile
echo "775c2508dcc27d019680bc04596f13844e4095b2c127826d4ba0c3363d6eef58  $P" | sha256sum -c
echo "60eb02705297c13714c1665662a9af746ea9410048d089a0ebac015aefd0be4e  $M" | sha256sum -c
echo "5d99103c999695c2354d290cf6d617ad198e4f1b6e42d8db57a6b85ec964a527  $B" | sha256sum -c
for i in 1 2; do test "$(awk '/^MemAvailable:/ {print $2}' /proc/meminfo)" -ge 3670016; sleep 1; done
test "$(pgrep -xc java || true)" -eq 0
J="$PWD/qa-common/jdk/jdk-17.0.21.1+2/bin"; O="$D/build"
mkdir "$O"; mkdir "$O/observer"
"$J/javac" -J-Xmx300m -J-XX:ActiveProcessorCount=1 -proc:none -cp "$M:$C/cp/*" -d "$O/observer" "$D/VentNative.java"
mkdir "$O/observer/META-INF"
cp /tmp/rift-old-noise61/archive-312-ab/mods.toml "$O/observer/META-INF/"
cp /tmp/rift-old-noise61/archive-312-ab/pack.mcmeta "$O/observer/"
"$J/jar" --create --file "$O/observer-mapped.jar" -C "$O/observer" .
libs=();for j in "$C"/cp/*.jar;do libs+=(--lib "$j");done
"$J/java" -Xmx380m -XX:ActiveProcessorCount=1 -jar "$C/tools/renamer-2.0.4-all.jar" --input "$O/observer-mapped.jar" --output "$O/observer-srg.jar" --names "$C/tools/mappings.tsrg" --lib "$M" "${libs[@]}" >"$O/observer-srg.log" 2>&1
ln -s "$B" "$O/PRIVATE-capped-vent-B.jar"
sha256sum "$P" "$M" "$O/PRIVATE-capped-vent-B.jar" "$O/observer-srg.jar" | tee "$O/SHA256SUMS"
