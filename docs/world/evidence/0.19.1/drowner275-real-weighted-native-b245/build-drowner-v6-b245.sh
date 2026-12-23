#!/usr/bin/env bash
set -euo pipefail
p="$(cd "$(dirname "$0")" && pwd -P)"
root="$(cd "$p/../.." && pwd -P)"
d="$p/v6-seeded-native-src"
base="$root/qa-integrated-20261223/offline-62407f22-full/mapped.jar"
candidate="$root/qa-integrated-20261223/offline-62407f22-full/riftstrata-0.19.1-candidate-complete.jar"
jdk="$root/qa-common/jdk/jdk-17.0.21.1+2/bin"
lib="$root/qa-common/compile/cp"
renamer="$root/qa-common/compile/tools/renamer-2.0.4-all.jar"
mappings="$root/qa-common/compile/tools/mappings.tsrg"
src="$d/privateqa/wild275/Wild275Observer.java"
metadata="$p/../NEVER-SHIP-wild275-combat.jar"
out="$d/NEVER-SHIP-drowner-v6-b245.jar"
printf '%s  %s\n' \
  'b24535f0ca65caaec3efab5f711bb0225237595ded2ab26d9a2513d015d012b0' "$candidate" \
  '69070a1321b40c5314befaa28c1a130c9fb4bbd5690ee0587c285750ff14ce40' "$base" \
  'a92ed399803affb194d769a1b67329798ee60412dfc05084bb18bd9689985b47' "$src" | sha256sum -c -
test -x "$jdk/javac" && test -x "$jdk/java" && test -x "$jdk/jar"
test -f "$renamer" && test -f "$mappings" && test -f "$metadata"
mapfile -t jars < <(find -L "$lib" -type f -name '*.jar' | sort)
test "${#jars[@]}" -gt 20
test -f "$p/run-drowner-v6-b245.py"
printf 'READY deps=%d output=%s\n' "${#jars[@]}" "$out"
if [[ "${1:-}" == "--check-only" ]]; then exit 0; fi
[[ "${1:-}" == "--assigned-slot" ]] || { echo 'Explicit parent-assigned JVM slot argument required.' >&2; exit 2; }
a=$(awk '/MemAvailable:/{print $2}' /proc/meminfo); sleep 2; b=$(awk '/MemAvailable:/{print $2}' /proc/meminfo)
echo "COMPILE_GATE $a $b"
if [[ "$a" -lt 3670016 || "$b" -lt 3670016 ]]; then echo 'NO_START_GATE'; exit 2; fi
dir="$(mktemp -d "$d/build-b245-XXXXXX")"
echo "BUILD_DIR $dir"
mkdir -p "$dir/classes"
cp="$base"; args=()
for jar in "${jars[@]}"; do cp="$cp:$jar"; args+=(--lib "$jar"); done
"$jdk/javac" -J-Xmx256m -J-XX:ActiveProcessorCount=1 -proc:none -cp "$cp" -d "$dir/classes" "$src" 2>&1 | tee "$dir/javac.log"
"$jdk/jar" -J-Xmx128m -J-XX:ActiveProcessorCount=1 --create --file "$dir/mapped.jar" -C "$dir/classes" .
"$jdk/java" -Xmx256m -XX:ActiveProcessorCount=1 -jar "$renamer" --input "$dir/mapped.jar" --output "$dir/remapped.jar" --map "$mappings" --threads 1 --disable-abstract-param --lib "$base" "${args[@]}" > "$dir/remap.log" 2>&1
python3 - "$dir/remapped.jar" "$metadata" "$out" <<'PY'
import sys,zipfile,hashlib
from pathlib import Path
classes,meta,out=map(Path,sys.argv[1:])
tmp=out.with_name(out.name+'.new')
with zipfile.ZipFile(meta) as m,zipfile.ZipFile(classes) as c,zipfile.ZipFile(tmp,'w',compression=zipfile.ZIP_DEFLATED) as z:
 for n in ['META-INF/MANIFEST.MF','META-INF/mods.toml']:z.writestr(n,m.read(n))
 for n in c.namelist():
  if n.endswith('.class'):z.writestr(n,c.read(n))
with zipfile.ZipFile(tmp) as z:
 assert z.testzip() is None
 assert 'privateqa/wild275/Wild275Observer.class' in z.namelist()
 assert all(n.startswith('privateqa/wild275/') for n in z.namelist() if n.endswith('.class'))
tmp.replace(out)
print('PRIVATE_FIXTURE_SHA',hashlib.sha256(out.read_bytes()).hexdigest(),out)
PY
