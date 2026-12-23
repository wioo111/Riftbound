#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
D=qa-abyss33-revisit
C=qa-common/compile
J=$(find qa-common/jdk -name javac | head -1)
test "$(awk '/MemAvailable/{print $2}' /proc/meminfo)" -ge 2800000
artifact="$D/NEVER-SHIP-ConduitRevisit33-v2.jar"
test ! -e "$artifact"
python -B "$D/route.py" --write-private
mkdir -p "$D/classes"
"$J" -J-Xmx300m -J-XX:ActiveProcessorCount=1 -proc:none -cp "$C/cp/*" -d "$D/classes" "$D"/src/privateqa/abyssrevisit/*.java
cp -R "$D/src/META-INF" "$D/classes/"
"${J%javac}jar" --create --file "$D/mapped.jar" -C "$D/classes" .
set --
for j in "$C"/cp/*.jar; do set -- "$@" --lib "$j"; done
"${J%javac}java" -Xmx380m -XX:ActiveProcessorCount=1 -jar "$C/tools/renamer-2.0.4-all.jar" \
 --input "$D/mapped.jar" --output "$artifact" --names "$C/tools/mappings.tsrg" "$@" > "$D/remap-v2.log" 2>&1
"${J%javac}jar" --list --file "$artifact"
sha256sum "$artifact"
