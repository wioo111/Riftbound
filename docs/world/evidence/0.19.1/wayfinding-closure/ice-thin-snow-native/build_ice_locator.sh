#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
root="$PWD"; run="$root/qa-route271-gui/ice-locator-build"
base="$root/qa-gui-sequence/Full-route271-latest/instance/mods/riftstrata-0.19.1-candidate-complete.jar"
mapped="$root/qa-integrated-20261223/offline-f9364654-full/mapped.jar"
j="$root/qa-common/jdk/jdk-17.0.21.1+2/bin"; t="$root/qa-common/compile/tools"; libraries="$root/qa-common/compile/cp"
[[ $(sha256sum "$base" |cut -d' ' -f1) == 484a53f67e8b4683f1c38e4edcf009b20076ef97980c702d6876d48a763aefc2 ]]
test ! -e "$run"; mkdir "$run"
x=src/main/java/dev/riftstrata/world/wayfinding/WayfindingTargets.java
mkdir -p "$run/$(dirname "$x")" "$run/patch" "$run/observer"
cmp "$root/qa-integrated-20261223/offline-f9364654-full/source/$x" "$root/qa-repo/$x"
cp "$root/qa-repo/$x" "$run/$x"
(cd "$run"; patch -p1 < "$root/qa-route271-gui/ice-v1-thin-snow-candidate.patch")
declare -a libs=(--lib "$mapped"); for f in "$libraries"/*.jar; do libs+=(--lib "$f"); done
for kind in patch observer; do
 if [[ "$kind" == patch ]]; then src="$run/$x"; else src="$root/qa-repo/tools/fixtures/wayfinding/WayfindingObserver.java"; fi
 "$j/javac" -J-Xmx260m -J-XX:ActiveProcessorCount=1 --release 17 -cp "$libraries/*:$mapped" -proc:none -d "$run/$kind" "$src"
 "$j/jar" cf "$run/$kind-mapped.jar" -C "$run/$kind" .
 "$j/java" -Xmx275m -XX:ActiveProcessorCount=1 -jar "$t/renamer-2.0.4-all.jar" --input "$run/$kind-mapped.jar" --output "$run/$kind-srg.jar" --names "$t/mappings.tsrg" --threads 1 "${libs[@]}" > "$run/$kind-remap.log" 2>&1
done
python - "$root" "$run" "$base" <<'PY'
import sys,hashlib,json
from pathlib import Path
from zipfile import ZipFile
r,d,a=map(Path,sys.argv[1:])
key='dev/riftstrata/world/wayfinding/WayfindingTargets.class'
b=d/'NEVER-SHIP-ice-closure-B.jar'
obs=d/'NEVER-SHIP-native-locator.jar'
with ZipFile(a) as src,ZipFile(d/'patch-srg.jar') as fixed,ZipFile(b,'x') as out:
 for info in src.infolist():out.writestr(info,fixed.read(key) if info.filename==key else src.read(info.filename))
with ZipFile(a) as src,ZipFile(b) as fixed:
 assert src.namelist()==fixed.namelist() and fixed.testzip() is None
 assert [k for k in src.namelist() if not k.endswith('/') and src.read(k)!=fixed.read(k)]==[key]
with ZipFile(d/'observer-srg.jar') as src,ZipFile(obs,'x') as out:
 out.write(r/'qa-repo/tools/fixtures/wayfinding/mods.toml','META-INF/mods.toml')
 for k in src.namelist():
  if k.endswith('.class'):out.writestr(k,src.read(k))
res={str(f.name):hashlib.sha256(f.read_bytes()).hexdigest() for f in (a,b,obs)}
(d/'build-receipt.json').write_text(json.dumps(res,indent=2)+'\n')
print(res)
PY
