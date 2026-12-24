#!/usr/bin/env bash
set -euo pipefail
D=/tmp/rift271-firsttrail-veto
[[ $# == 5 && "$1" == --root-compile-slot ]] || { echo "usage: BUILD.sh --root-compile-slot MAPPED MAPSHA PROD PRODSHA"; exit 2; }
MAP=$(realpath "$2"); MAPSHA=$3; PROD=$(realpath "$4"); PRODSHA=$5
C="$PWD/qa-common/compile"
J="$PWD/qa-common/jdk/jdk-17.0.21.1+2/bin"
for i in 1 2; do [ "$(awk '/^MemAvailable:/{print $2}' /proc/meminfo)" -ge 3670016 ]; sleep 2; done
echo "$MAPSHA  $MAP" | sha256sum -c
echo "$PRODSHA  $PROD" | sha256sum -c
mkdir "$D/prod-classes" "$D/classes"
"$J/javac" -J-Xmx300m -J-XX:ActiveProcessorCount=1 -proc:none -cp "$MAP:$C/cp/*" -d "$D/prod-classes" "$D/FirstTrail.java"
"$J/javac" -J-Xmx300m -J-XX:ActiveProcessorCount=1 -proc:none -cp "$MAP:$C/cp/*" -d "$D/classes" "$D/TrailProbe.java"
python -B - "$D" <<'INNER'
import sys,zipfile,pathlib
d=pathlib.Path(sys.argv[1])
p=d/'classes/META-INF';p.mkdir();(p/'mods.toml').write_text('modLoader="javafml"\nloaderVersion="[47,48)"\nlicense="Private QA only"\n[[mods]]\nmodId="trail271qa"\nversion="1"\ndisplayName="Private first trail observer"\n')
INNER
"$J/jar" --create --file "$D/production-mapped.jar" -C "$D/prod-classes" .
"$J/jar" --create --file "$D/observer-mapped.jar" -C "$D/classes" .
set --
for j in "$C"/cp/*.jar; do set -- "$@" --lib "$j"; done
"$J/java" -Xmx380m -XX:ActiveProcessorCount=1 -jar "$C/tools/renamer-2.0.4-all.jar" --input "$D/production-mapped.jar" --output "$D/production-patch.jar" --names "$C/tools/mappings.tsrg" --lib "$MAP" "$@" > "$D/production-remap.log" 2>&1
"$J/java" -Xmx380m -XX:ActiveProcessorCount=1 -jar "$C/tools/renamer-2.0.4-all.jar" --input "$D/observer-mapped.jar" --output "$D/NEVER-SHIP-Observer.jar" --names "$C/tools/mappings.tsrg" --lib "$MAP" "$@" > "$D/observer-remap.log" 2>&1
python -B - "$D" "$PROD" "$PRODSHA" "$MAPSHA" <<'INNER'
from pathlib import Path
import zipfile,sys,hashlib,json
d=Path(sys.argv[1]);stock=Path(sys.argv[2]);sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
assert sha(stock)==sys.argv[3]
names={'dev/riftstrata/world/longnight/FirstTrail.class','dev/riftstrata/world/longnight/FirstTrail$SiteClue.class'}
out=d/'PRIVATE-271-B-complete.jar'
with zipfile.ZipFile(stock) as a, zipfile.ZipFile(d/'production-patch.jar') as r, zipfile.ZipFile(out,'x') as b:
 assert {x for x in r.namelist() if x.endswith('.class')}==names
 for i in a.infolist():b.writestr(i,r.read(i.filename) if i.filename in names else a.read(i.filename))
 for n in names-set(a.namelist()):b.writestr(n,r.read(n),compress_type=zipfile.ZIP_DEFLATED)
with zipfile.ZipFile(stock) as a,zipfile.ZipFile(out) as b:
 assert b.testzip() is None
 diff={n for n in set(a.namelist())&set(b.namelist()) if a.read(n)!=b.read(n)}
 added=set(b.namelist())-set(a.namelist())
 assert diff and diff<=names and not added and not set(a.namelist())-set(b.namelist())
 receipt={'mapped':sys.argv[4],'production_source':sha(d/'FirstTrail.java'),'observer_source':sha(d/'TrailProbe.java'),'stock':sha(stock),'candidate':sha(out),'observer':sha(d/'NEVER-SHIP-Observer.jar'),'changed':sorted(diff),'added':sorted(added)}
 (d/'build-receipt.json').write_text(json.dumps(receipt,indent=2)+'\n')
 print(receipt)
INNER
sha256sum "$D/NEVER-SHIP-Observer.jar" | awk '{print $1}' > "$D/observer.sha256"
