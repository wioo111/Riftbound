"""Strict changed-member whitelist; private candidate only."""
from pathlib import Path
from zipfile import ZipFile,ZIP_DEFLATED,ZipInfo
import hashlib,json,sys
D=Path(__file__).resolve().parent;P=D.parent;O=D/'build';stock=Path(sys.argv[1]);sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
assert sha(stock)==sys.argv[2] and sha(P/'full-sha256.patch')=='a72c4ca4f04237139f59fcba9dc1ea2dabb313ad7a2622a7f78e6aa25416f719'
R=P/'new/src/main/resources';OLD=P.with_name('rift133-full-ice-provisional')/'old/src/main/resources'
expected_res={
 'assets/riftstrata/lang/en_us.json','assets/riftstrata/lang/zh_cn.json',
 'data/riftstrata/structures/ancient/expansion_ice_temple_0.nbt','data/riftstrata/structures/ancient/expansion_ice_temple_1.nbt',
 'data/riftstrata/tags/worldgen/biome/has_structure/full_ice_temple.json',
 'data/riftstrata/worldgen/structure/expansion_ice_temple.json',
 'data/riftstrata/worldgen/processor_list/full_ice_seam_guard.json',
 'data/riftstrata/worldgen/structure_set/full_ice_temple.json',
 'data/riftstrata/worldgen/template_pool/ancient/expansion_ice_temple_0.json',
 'data/riftstrata/worldgen/template_pool/ancient/expansion_ice_temple_1.json'}
assert {f.relative_to(R).as_posix()for f in R.rglob('*')if f.is_file()}==expected_res
prefix=('dev/riftstrata/Riftstrata','dev/riftstrata/world/wayfinding/WayfindingTargets','dev/riftstrata/world/dungeon/FullIceTempleStructure','dev/riftstrata/world/dungeon/FullIceSeamGuard')
allowed=lambda n:any(n==p+'.class'or n.startswith(p+'$')and n.endswith('.class')for p in prefix)
out=O/'PRIVATE-full133-host-r3-54805-complete.jar';obs=O/'NEVER-SHIP-observer.jar'
with ZipFile(stock) as a,ZipFile(O/'production-srg.jar') as b,ZipFile(out,'x',compression=ZIP_DEFLATED) as z:
 assert a.testzip() is None and b.testzip() is None
 names=set(a.namelist()); cls={n for n in b.namelist()if n.endswith('.class')}
 assert all(allowed(n)for n in cls) and all(p+'.class'in cls for p in prefix)
 assert all(n in cls for n in names if allowed(n)), 'no removal of original nested class'
 for n in expected_res:
  old=OLD/n
  if old.exists():assert n in names and a.read(n)==old.read_bytes(),n
  else:assert n not in names,n
 replacements={name:b.read(name)for name in cls}|{name:(R/name).read_bytes()for name in expected_res}
 for info in a.infolist():z.writestr(info,replacements.get(info.filename,a.read(info.filename)))
 for name in sorted(set(replacements)-names):
  info=ZipInfo(name);info.compress_type=ZIP_DEFLATED;z.writestr(info,replacements[name])
with ZipFile(stock) as a,ZipFile(out) as z,ZipFile(obs) as observer:
 assert z.testzip() is None and observer.testzip() is None
 names=set(a.namelist());after=set(z.namelist())
 changed={n for n in names&after if a.read(n)!=z.read(n)};added=after-names
 assert names<=after and all(allowed(n)or n in expected_res for n in changed|added)
 assert added&expected_res=={n for n in expected_res if not(OLD/n).exists()}
 assert changed&expected_res=={n for n in expected_res if (OLD/n).exists()}
 assert not any('privateqa/'in n for n in after)
 assert {n for n in observer.namelist()if n.endswith('.class')}=={'privateqa/full133/FullIceDetachedProbe.class'}
 assert all(a.read(n)==z.read(n)for n in names if n not in changed)
 assert all(z.read(k)==(R/k).read_bytes()for k in expected_res)
 receipt=dict(base=sha(stock),mapped=sys.argv[3],candidate=sha(out),source_patch=sha(P/'full-sha256.patch'),observer=sha(obs),observer_source=sha(D/'FullIceDetachedProbe.java'),changed=sorted(changed),added=sorted(added),original_count=len(names),candidate_count=len(after))
(O/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n');print(json.dumps(receipt,indent=2))
