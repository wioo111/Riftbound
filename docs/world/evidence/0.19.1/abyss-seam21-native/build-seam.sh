#!/usr/bin/env bash
# Prepare only when root allocates a light Java window. Never starts Minecraft.
set -euo pipefail
cd "$(dirname "$0")/.."
D=qa-abyss21-breach
C=qa-common/compile
J=$(find qa-common/jdk -name javac | head -1)
test "$(awk '/MemAvailable/{print $2}' /proc/meminfo)" -ge 2800000
test ! -e "$D/NEVER-SHIP-BellBreach21-seam.jar"
python -B "$D/seam.py"
mkdir -p "$D/classes-seam"
"$J" -J-Xmx300m -J-XX:ActiveProcessorCount=1 -proc:none -cp "$C/cp/*" -d "$D/classes-seam" "$D"/src-seam/privateqa/abyssbreach/*.java
cp -R "$D/src-seam/META-INF" "$D/classes-seam/"
"${J%javac}jar" --create --file "$D/mapped-seam.jar" -C "$D/classes-seam" .
set --
for j in "$C"/cp/*.jar; do set -- "$@" --lib "$j"; done
"${J%javac}java" -Xmx380m -XX:ActiveProcessorCount=1 -jar "$C/tools/renamer-2.0.4-all.jar" \
 --input "$D/mapped-seam.jar" --output "$D/NEVER-SHIP-BellBreach21-seam.jar" --names "$C/tools/mappings.tsrg" "$@" > "$D/remap-seam.log" 2>&1
sha256sum "$D/NEVER-SHIP-BellBreach21-seam.jar"
