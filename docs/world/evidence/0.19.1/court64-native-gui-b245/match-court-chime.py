"""Independent offline correlation with the actual exact-package Court sound asset."""
import os
os.environ['OPENBLAS_NUM_THREADS']='1'
from pathlib import Path
from zipfile import ZipFile
from scipy.signal import fftconvolve
import subprocess,numpy as np,json,hashlib
w=Path('/workspace/scratch/8b668d397669')
j=w/'qa-integrated-20261223/offline-62407f22-full/riftstrata-0.19.1-candidate-complete.jar'
h=lambda x:hashlib.sha256(x).hexdigest()
assert h(j.read_bytes())=='b24535f0ca65caaec3efab5f711bb0225237595ded2ab26d9a2513d015d012b0'
with ZipFile(j) as z:asset=z.read('assets/riftstrata/sounds/entity/court_lord_chime.ogg')
R=6000
def mono(p, data=None):
 return np.frombuffer(subprocess.check_output(['ffmpeg','-nostdin','-loglevel','error','-threads','1','-i',str(p),'-vn','-f','f32le','-ar',str(R),'-ac','1','-'],input=data),np.float32).astype(np.float64)
audio=mono('court-native.mkv');tone=mono('pipe:0',asset);audio-=np.median(audio)
energy=np.cumsum(np.r_[0.,audio*audio]); results=[]
for pitch in (.75,.8,1.,1.25,1.5,1.65):
 t=np.interp(np.arange(0,len(tone),pitch),np.arange(len(tone)),tone);t-=np.mean(t);t/=np.linalg.norm(t)
 n=len(t); sig=energy[n:]-energy[:-n]; cor=fftconvolve(audio,t[::-1],mode='valid')/np.sqrt(np.maximum(sig,1e-12))
 ix=int(np.argmax(cor));results.append(dict(pitch=pitch,correlation=round(float(cor[ix]),6),seconds=round(ix/R,4)))
print(json.dumps(dict(production=h(j.read_bytes()),asset_sha=h(asset),results=results,identify_feint=results[0]['correlation']>=.8 and results[0]['correlation']-max(x['correlation'] for x in results[1:])>=.5),indent=2))
