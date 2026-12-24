#!/usr/bin/env bash
set -euo pipefail
test "${1:-}" = --confirmed-light-slot
D=/tmp/rift-coffin295-arena-r4
M=/tmp/rift-final-c5499ad7-build/mapped.jar
C=qa-common/compile
echo "60eb02705297c13714c1665662a9af746ea9410048d089a0ebac015aefd0be4e  $M" | sha256sum -c
for i in 1 2; do test "$(awk '/^MemAvailable:/{print $2}' /proc/meminfo)" -ge 3670016; sleep 1; done
test "$(pgrep -xc java || true)" -eq 0
J="$PWD/qa-common/jdk/jdk-17.0.21.1+2/bin"; O="$D/build"
mkdir "$O"; mkdir "$O/classes"
"$J/javac" -J-Xmx300m -J-XX:ActiveProcessorCount=1 -proc:none -cp "$M:$C/cp/*" -d "$O/classes" "$D/Arena295.java"
mkdir "$O/classes/META-INF"
printf 'modLoader="javafml"\nloaderVersion="[47,48)"\nlicense="Private QA only"\n[[mods]]\nmodId="riftwild275qa"\nversion="1"\ndisplayName="Private Arena QA"\n' > "$O/classes/META-INF/mods.toml"
"$J/jar" --create --file "$O/observer-mapped.jar" -C "$O/classes" .
libs=();for j in "$C"/cp/*.jar;do libs+=(--lib "$j");done
"$J/java" -Xmx380m -XX:ActiveProcessorCount=1 -jar "$C/tools/renamer-2.0.4-all.jar" --input "$O/observer-mapped.jar" --output "$O/observer-srg.jar" --names "$C/tools/mappings.tsrg" --lib "$M" "${libs[@]}" >"$O/remap.log" 2>&1
sha256sum "$O/observer-srg.jar" | awk '{print $1}' > "$O/observer.sha256"
