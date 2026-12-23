#!/usr/bin/env bash
# Prepare only when root allocates a light Java window. Never starts Minecraft.
set -euo pipefail
cd "$(dirname "$0")/.."
D=qa-abyss21-breach
C=qa-common/compile
J=$(find qa-common/jdk -name javac | head -1)
test "$(awk '/MemAvailable/{print $2}' /proc/meminfo)" -ge 2800000
test ! -e "$D/NEVER-SHIP-BellBreach21-r2.jar"
python -B "$D/preflight.py"
mkdir -p "$D/classes-r2"
"$J" -J-Xmx300m -J-XX:ActiveProcessorCount=1 -proc:none -cp "$C/cp/*" -d "$D/classes-r2" "$D"/src/privateqa/abyssbreach/*.java
cp -R "$D/src-r2/META-INF" "$D/classes-r2/"
"${J%javac}jar" --create --file "$D/mapped-r2.jar" -C "$D/classes-r2" .
set --
for j in "$C"/cp/*.jar; do set -- "$@" --lib "$j"; done
"${J%javac}java" -Xmx380m -XX:ActiveProcessorCount=1 -jar "$C/tools/renamer-2.0.4-all.jar" \
 --input "$D/mapped-r2.jar" --output "$D/NEVER-SHIP-BellBreach21-r2.jar" --names "$C/tools/mappings.tsrg" "$@" > "$D/remap-r2.log" 2>&1
sha256sum "$D/NEVER-SHIP-BellBreach21-r2.jar"
