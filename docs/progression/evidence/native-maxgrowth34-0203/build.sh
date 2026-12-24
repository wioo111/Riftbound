#!/usr/bin/env bash
set -euo pipefail
D="$PWD/qa-maxgrowth34-current-r2-ready"
BASE="/tmp/rift-final-0203-build/67929c86effe50d61ca017f30e7913b14fe1bb7110130f9cecf02601a9a4a902"
C="$PWD/qa-common/compile"
J="$PWD/qa-common/jdk/jdk-17.0.21.1+2/bin"
for i in 1 2; do [ "$(awk '/^MemAvailable:/{print $2}' /proc/meminfo)" -ge 3670016 ]; sleep 2; done
echo "9286a95f397a66c89899acd57cd44e9dca3d12d43b5079cccf116a59a3ec4952  $BASE/mapped.jar" | sha256sum -c
mkdir "$D/classes"
"$J/javac" -J-Xmx300m -J-XX:ActiveProcessorCount=1 -proc:none -cp "$BASE/mapped.jar:$C/cp/*" -d "$D/classes" "$D/Growth34.java"
python -B - "$D" <<'PY'
import sys,zipfile,pathlib
d=pathlib.Path(sys.argv[1])
with zipfile.ZipFile('qa-farrift62/cold-v1/NEVER-SHIP-Rift62ColdQA.jar') as a:
 p=d/'classes/META-INF';p.mkdir();(p/'mods.toml').write_bytes(a.read('META-INF/mods.toml'))
PY
"$J/jar" --create --file "$D/observer-mapped.jar" -C "$D/classes" .
set --
for j in "$C"/cp/*.jar; do set -- "$@" --lib "$j"; done
"$J/java" -Xmx380m -XX:ActiveProcessorCount=1 -jar "$C/tools/renamer-2.0.4-all.jar" --input "$D/observer-mapped.jar" --output "$D/NEVER-SHIP-Observer.jar" --names "$C/tools/mappings.tsrg" --lib "$BASE/mapped.jar" "$@" > "$D/observer-remap.log" 2>&1
sha256sum "$D/NEVER-SHIP-Observer.jar" | awk '{print $1}' > "$D/observer.sha256"
