#!/usr/bin/env bash
set -euo pipefail
D=/tmp/rift107-old-natural-r3
BASE=/tmp/rift-cold-king-build
C="$PWD/qa-common/compile"
J="$PWD/qa-common/jdk/jdk-17.0.21.1+2/bin"
[[ "${1:-}" == --root-compile-slot ]] || exit 2
for i in 1 2; do [ "$(awk '/^MemAvailable:/{print $2}' /proc/meminfo)" -ge 3670016 ]; sleep 2; done
echo "e35db17d64e2de80f2e0a44d2e1c6b6f4f12d776dfd27c20f869efb0dc99780c  $BASE/mapped.jar" | sha256sum -c
mkdir "$D/classes"
"$J/javac" -J-Xmx300m -J-XX:ActiveProcessorCount=1 -proc:none -cp "$BASE/mapped.jar:$C/cp/*" -d "$D/classes" "$D/RailButton107.java"
python -B - "$D" <<'INNER'
import sys,zipfile,pathlib
d=pathlib.Path(sys.argv[1])
with zipfile.ZipFile('qa-farrift62/cold-v1/NEVER-SHIP-Rift62ColdQA.jar') as a:
 p=d/'classes/META-INF';p.mkdir();(p/'mods.toml').write_bytes(a.read('META-INF/mods.toml'))
INNER
"$J/jar" --create --file "$D/observer-mapped.jar" -C "$D/classes" .
set --
for j in "$C"/cp/*.jar; do set -- "$@" --lib "$j"; done
"$J/java" -Xmx380m -XX:ActiveProcessorCount=1 -jar "$C/tools/renamer-2.0.4-all.jar" --input "$D/observer-mapped.jar" --output "$D/NEVER-SHIP-Observer.jar" --names "$C/tools/mappings.tsrg" --lib "$BASE/mapped.jar" "$@" > "$D/observer-remap.log" 2>&1
sha256sum "$D/NEVER-SHIP-Observer.jar" | awk '{print $1}' > "$D/observer.sha256"
sha256sum "$D/RailButton107.java" | awk '{print $1}' > "$D/source.sha256"
