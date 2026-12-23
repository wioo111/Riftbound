#!/bin/bash
set -euo pipefail
D=$(cd "$(dirname "$0")";pwd);W=$PWD
for s in 1 2;do awk '/^MemAvailable:/ {exit !($2>=3670016)}' /proc/meminfo;sleep 1;done
B="$W/qa-integrated-20261223/offline-58ef0b26-full"
M="$B/mapped.jar";P="$B/riftstrata-0.19.1-candidate-complete.jar"
printf '%s  %s\n' 48d4861324f02e6866b5e97a373b0673d61078dc5b8bf09f9d0fc7b3bc0e0317 "$M" 07a71bb5f3f1050e5a4b13d45b7ff35d4d509ad5ee8cc9c5f0f6d177459e8b56 "$P" |sha256sum -c -
J="$W/qa-common/jdk/jdk-17.0.21.1+2/bin"
mapfile -t deps < <(find "$W/qa-common/compile/cp" -name '*.jar'|sort)
cp="$M:$(IFS=:;echo "${deps[*]}")"
cd "$D";mkdir build;mkdir build/classes
"$J/javac" -J-Xmx235m -J-XX:ActiveProcessorCount=1 -proc:none --release 17 -cp "$cp" -d build/classes Riftstrata.java CrimsonLairCue.java CrimsonCueNative20.java >build/javac.log 2>&1
(cd build/classes;zip -qr ../mapped.jar dev privateqa)
art=();for f in "$M" "${deps[@]}";do art+=(--lib "$f");done
"$J/java" -Xmx260m -XX:ActiveProcessorCount=1 -jar "$W/qa-common/compile/tools/renamer-2.0.4-all.jar" --input build/mapped.jar --output build/remapped.jar --map "$W/qa-common/compile/tools/mappings.tsrg" --threads 1 "${art[@]}" >build/art.log 2>&1
python -B - "$P" <<'PY'
from pathlib import Path
import sys,zipfile,json,hashlib
base=Path(sys.argv[1]); cue=Path('build/CrimsonCue20-B-PRIVATE.jar'); observer=Path('build/Observer.jar')
with zipfile.ZipFile('build/remapped.jar') as z:
 entries={n:z.read(n) for n in z.namelist() if n.endswith('.class')}
 k={'dev/riftstrata/Riftstrata.class','dev/riftstrata/world/CrimsonLairCue.class'}
 assert set(entries)-k=={'privateqa/crimson20/CrimsonCueNative20.class','privateqa/crimson20/CrimsonCueNative20$Actor.class'}
 assert k<=entries.keys()
with zipfile.ZipFile(base) as src,zipfile.ZipFile(cue,'x',compression=zipfile.ZIP_DEFLATED) as out:
 assert 'dev/riftstrata/world/CrimsonLairCue.class' not in src.namelist()
 for z in src.infolist():out.writestr(z,entries[z.filename] if z.filename in k else src.read(z.filename))
 out.writestr('dev/riftstrata/world/CrimsonLairCue.class',entries['dev/riftstrata/world/CrimsonLairCue.class'])
with zipfile.ZipFile(base) as s,zipfile.ZipFile(cue) as z:
 assert z.testzip() is None and set(z.namelist())-set(s.namelist())=={'dev/riftstrata/world/CrimsonLairCue.class'}
 assert {n for n in s.namelist() if s.read(n)!=z.read(n)}=={'dev/riftstrata/Riftstrata.class'}
with zipfile.ZipFile('/tmp/rift35-west/CrimsonWest35-PRIVATE.jar') as t,zipfile.ZipFile(observer,'x',compression=zipfile.ZIP_DEFLATED) as o:
 o.writestr('META-INF/mods.toml',t.read('META-INF/mods.toml').replace(b'crimsonwest35qa',b'crimsoncuenative20qa'))
 for n in sorted(entries.keys()-k):o.writestr(n,entries[n])
def h(p):return hashlib.sha256(p.read_bytes()).hexdigest()
result=dict(a=h(base),b=h(cue),observer=h(observer),production_delta=sorted(k))
Path('build/receipt.json').write_text(json.dumps(result,indent=2)+'\n');print(result)
PY
