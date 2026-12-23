#!/usr/bin/env bash
# Prepare only when root allocates a light Java window. Never starts Minecraft.
set -euo pipefail
cd "$(dirname "$0")/.."
D=qa-abyss21-breach
C=qa-common/compile
J=$(find qa-common/jdk -name javac | head -1)
test "$(awk '/MemAvailable/{print $2}' /proc/meminfo)" -ge 2800000
test ! -e "$D/NEVER-SHIP-BellBreach21-r3.jar"
python -B "$D/preflight_r2.py"
mkdir -p "$D/classes-r3"
"$J" -J-Xmx300m -J-XX:ActiveProcessorCount=1 -proc:none -cp "$C/cp/*" -d "$D/classes-r3" "$D"/src-r2/privateqa/abyssbreach/*.java
cp -R "$D/src-r2/META-INF" "$D/classes-r3/"
"${J%javac}jar" --create --file "$D/mapped-r3.jar" -C "$D/classes-r3" .
set --
for j in "$C"/cp/*.jar; do set -- "$@" --lib "$j"; done
"${J%javac}java" -Xmx380m -XX:ActiveProcessorCount=1 -jar "$C/tools/renamer-2.0.4-all.jar" \
 --input "$D/mapped-r3.jar" --output "$D/NEVER-SHIP-BellBreach21-r3.jar" --names "$C/tools/mappings.tsrg" "$@" > "$D/remap-r3.log" 2>&1
sha256sum "$D/NEVER-SHIP-BellBreach21-r3.jar"
