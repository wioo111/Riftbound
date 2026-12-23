"""Run relative to the isolated Mat QA root; read-only analysis."""
import os
os.environ["OPENBLAS_NUM_THREADS"]="1"
import uuid,gzip,struct,json,hashlib,subprocess
from pathlib import Path
from zipfile import ZipFile
import sys
sys.path.insert(0,str(Path.cwd()))
import numpy as np
from scipy.signal import fftconvolve
from read_entity import nbt,scan
h=lambda x:hashlib.sha256(x).hexdigest()
jar=next(Path('instance/mods').glob('*.jar')); prov=h(jar.read_bytes())
assert prov=='b24535f0ca65caaec3efab5f711bb0225237595ded2ab26d9a2513d015d012b0'
R=6000
def mono(p,data=None):
 return np.frombuffer(subprocess.check_output(['ffmpeg','-nostdin','-loglevel','error','-threads','1','-i',p,'-vn','-f','f32le','-ar',str(R),'-ac','1','-'],input=data),np.float32).astype(float)
a=mono('mat-live.mkv'); a-=np.median(a); energy=np.cumsum(np.r_[0.,a*a]); matches=[]
with ZipFile(jar) as z:
 for asset,cases in [('warning',[(.61,'REFLECT cue'),(.81,'PULSE cue')]),('release',[(.65,'PULSE release'),(.96,'REFLECT release')]),('shatter',[(.57,'shatter control')])]:
  d=z.read(f'assets/riftstrata/sounds/matriarch/{asset}.ogg'); q=mono('pipe:0',d)
  for pitch,label in cases:
   t=np.interp(np.arange(0,len(q),pitch),np.arange(len(q)),q);t-=np.mean(t);t/=np.linalg.norm(t)
   n=len(t);sig=energy[n:]-energy[:-n];cor=fftconvolve(a,t[::-1],mode='valid')/np.sqrt(np.maximum(sig,1e-12));i=int(np.argmax(cor))
   matches.append({'asset':asset,'asset_sha256':h(d),'exact_source_pitch':pitch,'tag':label,'correlation':round(float(cor[i]),6),'seconds':round(i/R,4)})
world=Path('instance/saves/Matriarch64Playback'); actor=world/'playerdata/64646400-0000-4000-8000-000000000064.dat'; player=nbt(gzip.decompress(actor.read_bytes()))
out={'production':prov,'paired_video':h(Path('mat-live.mkv').read_bytes()),'recorded_RMS':float(np.sqrt(np.mean(a*a))),'matches':matches,'player_sha':h(actor.read_bytes()),'player_uuid':str(uuid.UUID(bytes=struct.pack('>4i',*player['UUID']))),'player_health':player['Health'],'pos':player['Pos'],'arrows':[(e['id'],e['Count']) for e in player['Inventory'] if 'arrow' in e['id']],'boss':scan(world/'entities','6769967b-104e-4826-a1e8-821fa9c4d57e')}
print(json.dumps(out,indent=2))
