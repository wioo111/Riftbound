#!/usr/bin/env bash
set -euo pipefail
base="$(pwd)"
root="$base/immersion-worktrees/integration"
out="/tmp/rift-antler-threat-build"
test "$(git -C "$root" rev-parse --short HEAD)" = 68c9e77f
test -z "$(git -C "$root" status --porcelain)"
mkdir -p "$out/classes"
jdk="$base/qa-common/jdk/jdk-17.0.21.1+2/bin"
cp="$base/qa-common/compile/cp"
tools="$base/qa-common/compile/tools"
find "$root/src/main/java" -name '*.java' -print|LC_ALL=C sort > "$out/sources.txt"
"$jdk/javac" -J-Xmx640m -J-XX:ActiveProcessorCount=2 --release 17 -encoding UTF-8 -proc:none -cp "$cp/*" -d "$out/classes" @"$out/sources.txt" > "$out/compile.log" 2>&1
python - "$out" <<'PY'
from pathlib import Path
from zipfile import ZipFile,ZIP_DEFLATED,ZipInfo
import sys
d=Path(sys.argv[1]);c=d/'classes';files=sorted(c.rglob('*.class'))
assert len(files)>=650
with ZipFile(d/'mapped.jar','x',ZIP_DEFLATED) as z:
 for f in files:
  k=f.relative_to(c).as_posix();assert k.startswith('dev/riftstrata/');info=ZipInfo(k,(1980,1,1,0,0,0));info.compress_type=ZIP_DEFLATED;z.writestr(info,f.read_bytes())
print('Compiled clean class count:',len(files))
PY
libs=();for f in "$cp"/*.jar;do libs+=(--lib "$f");done
"$jdk/java" -Xmx420m -XX:ActiveProcessorCount=2 -jar "$tools/renamer-2.0.4-all.jar" --input "$out/mapped.jar" --output "$out/reobf.jar" --map "$tools/mappings.tsrg" --threads 2 "${libs[@]}" > "$out/remap.log" 2>&1
"$jdk/javap" -p -classpath "$out/reobf.jar" dev.riftstrata.client.RayRenderer > "$out/bridge.txt"
grep -q 'm_5523_(net.minecraft.world.entity.Entity' "$out/bridge.txt"
python - "$base" "$root" "$out" <<'PY'
from pathlib import Path
from zipfile import ZipFile,ZIP_DEFLATED,ZipInfo
import sys,hashlib,re,json,subprocess
def fixed(z,n,data):
 info=ZipInfo(n,(1980,1,1,0,0,0))
 info.compress_type=ZIP_DEFLATED
 z.writestr(info,data)
base,root,out=map(Path,sys.argv[1:])
baseline=base/'qa-repo/artifacts/riftstrata-0.19.1-complete.jar'
def h(f):return hashlib.sha256(f.read_bytes()).hexdigest()
assert h(baseline)=='a0eb564ab5e5f2636f559e4c88e92bb7cf9761ab69c702d05767c543a42cf2e4'
props=dict(l.split('=',1) for l in (root/'gradle.properties').read_text().splitlines() if '=' in l and not l.startswith('#'))
res=root/'src/main/resources'; thin=out/'thin.jar'
with ZipFile(baseline) as old,ZipFile(out/'reobf.jar') as new:
 (out/'geckolib.jar').write_bytes(old.read('META-INF/jarjar/geckolib-forge-1.20.1-4.8.6.jar'))
 classnames=[x for x in new.namelist() if x.endswith('.class')]
 assert len(classnames)>=650 and len(set(classnames))==len(classnames)
 assert all(n.startswith('dev/riftstrata/') and not any(bad in n.lower() for bad in ('privateqa','testfixture','observer','never-ship')) for n in classnames)
 with ZipFile(thin,'x',ZIP_DEFLATED) as z:
  manifest=old.read('META-INF/MANIFEST.MF')
  marker=b'Implementation-Version: 0.19.1'
  assert manifest.count(marker)==1
  fixed(z,'META-INF/MANIFEST.MF',manifest.replace(marker,b'Implementation-Version: '+props['mod_version'].encode()))
  for n in sorted(classnames):fixed(z,n,new.read(n))
  for f in sorted(res.rglob('*')):
   if not f.is_file():continue
   n=f.relative_to(res).as_posix()
   assert n!='META-INF/MANIFEST.MF'
   data=f.read_bytes()
   if n in ('pack.mcmeta','META-INF/mods.toml'):
    data=re.sub(r'\$\{([^}]+)\}',lambda m:props[m[1]],data.decode()).encode()
    expected=old.read(n)
    if n=='META-INF/mods.toml':
     marker=b'version="0.19.1"'
     assert expected.count(marker)==1
     expected=expected.replace(marker,b'version="'+props['mod_version'].encode()+b'"')
    assert data.rstrip()==expected.rstrip()
   fixed(z,n,data)
cand=out/'PRIVATE-IMMERSION-65c51f16-complete.jar'
subprocess.run([sys.executable,"-B",str(root/'tools/package_riftstrata_single.py'),str(thin),str(out/'geckolib.jar'),str(root/'licenses/McLib-MIT.txt'),str(cand),'--version',props['mod_version'],'--input-sha256',h(thin)],check=True)
with ZipFile(cand) as z:
 assert z.testzip() is None
 allnames=set(z.namelist())
 assert set(classnames)=={x for x in allnames if x.endswith('.class')}
 expected={f.relative_to(res).as_posix() for f in res.rglob('*') if f.is_file()}
 assert expected<=allnames
 print('New production resource count:',len(expected))
receipt={'source':subprocess.check_output(['git','-C',str(root),'rev-parse','HEAD']).decode().strip(),'private':True,'classes':len(classnames),'resources':len(expected),'bytes':cand.stat().st_size,'sha256':h(cand)}
(out/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n');print(receipt)
PY
test "$(git -C "$root" rev-parse --short HEAD)" = 68c9e77f
test -z "$(git -C "$root" status --porcelain)"
