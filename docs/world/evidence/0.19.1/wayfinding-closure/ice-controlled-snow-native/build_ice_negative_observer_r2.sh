#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
d=qa-route271-gui/ice-negative-r2-src
out="$d/build"; mkdir -p "$out/classes"
mapped="$PWD/qa-integrated-20261223/offline-f9364654-full/mapped.jar"
j="$PWD/qa-common/jdk/jdk-17.0.21.1+2/bin"; t="$PWD/qa-common/compile/tools"; lib="$PWD/qa-common/compile/cp"
libs=(--lib "$mapped"); for f in "$lib"/*.jar; do libs+=(--lib "$f"); done
"$j/javac" -J-Xmx260m -J-XX:ActiveProcessorCount=1 --release 17 -cp "$lib/*:$mapped" -proc:none -d "$out/classes" "$d/IceControlObserver.java"
"$j/jar" cf "$out/observer-mapped.jar" -C "$out/classes" .
"$j/java" -Xmx275m -XX:ActiveProcessorCount=1 -jar "$t/renamer-2.0.4-all.jar" --input "$out/observer-mapped.jar" --output "$out/observer-srg.jar" --names "$t/mappings.tsrg" --threads 1 "${libs[@]}" > "$out/remap.log" 2>&1
python3 - "$d" <<'PY'
from pathlib import Path
from zipfile import ZipFile
import sys,hashlib
d=Path(sys.argv[1]);o=d/'build/NEVER-SHIP-ice-negative-observer.jar'
with ZipFile(d/'build/observer-srg.jar') as src, ZipFile(o,'x') as dst:
 dst.write(d/'mods.toml','META-INF/mods.toml')
 for k in src.namelist():
  if k.endswith('.class'):dst.writestr(k,src.read(k))
print(hashlib.sha256(o.read_bytes()).hexdigest(),o)
PY
