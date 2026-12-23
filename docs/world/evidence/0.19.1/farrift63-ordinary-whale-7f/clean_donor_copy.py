from pathlib import Path
import sys,gzip,json,hashlib,struct
D=Path(__file__).resolve().parent;R=D.parent
sys.path.insert(0,str(R/'qa-repo/tools/fixtures/far_rift_life'))
from collect_saved_population import nbt_lite
REL=Path('dimensions/riftstrata/far_rift/data/chunks.dat')
EXPECTED_OLD=Path(D/'archive-7f-guard-hold/cold-guard.json')
def h(p):return hashlib.sha256(p).hexdigest()
def normalized(a,b,report):
 old=json.loads(EXPECTED_OLD.read_text())['donor_and_copy_same']
 def read(rel):
  A=(a/rel).read_bytes();B=(b/rel).read_bytes();assert A==B
  return gzip.decompress(B),h(B)
 oldf,of=read(REL); f=nbt_lite(oldf); forced=f['data']['Forced'];assert len(forced)==36 and of==old['saved_ticket_file_sha']
 nbt_header=b'\x0c\x00\x06Forced'
 segment=nbt_header+struct.pack('>i',len(forced))+b''.join(struct.pack('>q',x) for x in forced)
 assert oldf.count(segment)==1
 newf=oldf.replace(segment,nbt_header+struct.pack('>i',0))
 target=dict(f,data=dict(f['data'],Forced=[]));assert nbt_lite(newf)==target
 oldl,ol=read(Path('level.dat'));doc=nbt_lite(oldl)['Data']; assert doc['GameRules']['doDaylightCycle']=='false' and doc['GameRules']['doMobSpawning']=='true'
 key=b'\x08\x00\x0fdoDaylightCycle'
 segment=key+b'\x00\x05false';assert oldl.count(segment)==1
 newl=oldl.replace(segment,key+b'\x00\x04true')
 original=nbt_lite(oldl);expected=original['Data']['GameRules'];expected['doDaylightCycle']='true';assert nbt_lite(newl)==original
 out={}
 for rel,before,after,compressed_before in [(REL,oldf,newf,of),(Path('level.dat'),oldl,newl,ol)]:
  dat=gzip.compress(after,mtime=0);(b/rel).write_bytes(dat);assert gzip.decompress((b/rel).read_bytes())==after
  out[rel.as_posix()]={'compressed_original_sha':compressed_before,'compressed_only_copy_sha':h(dat),'raw_original_sha':h(before),'raw_only_copy_sha':h(after),'raw_lengths':[len(before),len(after)]}
 untouched={(str(f.relative_to(a)),h(f.read_bytes())) for f in a.rglob('*') if f.is_file() and f.name!='session.lock' and f.relative_to(a).as_posix() not in out}
 changed={(str(f.relative_to(b)),h(f.read_bytes())) for f in b.rglob('*') if f.is_file() and f.name!='session.lock' and f.relative_to(b).as_posix() not in out}
 assert untouched==changed
 report.write_text(json.dumps(dict(files=out,unchanged_other_members=len(untouched),historical_forced_ticket_longs=forced,forced_after=[],clock_rule='doDaylightCycle false → true only; saved Time/DayTime untouched',existing_entities_and_terrain_unchanged=True),indent=2)+'\n')
