"""Read a finished private client capture and score one actual natural sound template."""
import argparse, hashlib, json, os, subprocess
from pathlib import Path
for k in ('OPENBLAS_NUM_THREADS','OMP_NUM_THREADS','MKL_NUM_THREADS'):os.environ[k]='1'
import numpy as np
from scipy.signal import fftconvolve,resample_poly,find_peaks
D=Path(__file__).resolve().parent
RATE=44100; WORK=6000
REL=Path('src/main/resources/assets/riftstrata/sounds/ambient/far_rift')
A=next((parent/REL for parent in (D,*D.parents) if (parent/REL).is_dir()), None)
S=('sky_isles','void_wastes','starlit_woods','shattered_court')
h=lambda d:hashlib.sha256(d).hexdigest()
p=argparse.ArgumentParser();p.add_argument('raw',type=Path)
p.add_argument('expected',choices=S[2:]);p.add_argument('--assets',type=Path,default=A,help='directory containing four reference OGG files');p.add_argument('--subtitle',type=Path)
p.add_argument('--biome',type=Path);p.add_argument('--health',type=Path);p.add_argument('--pending',action='store_true')
a=p.parse_args()
if a.assets is None or not all((a.assets/(label+'.ogg')).is_file() for label in S):
    p.error('provide --assets with all four OGG reference files')
before=a.raw.stat()
assert 4*RATE*5<before.st_size<4*RATE*600,'capture must contain >5s and <10m'
read_count=before.st_size//4*4
with a.raw.open('rb') as f:blob=f.read(read_count)
after=a.raw.stat(); assert len(blob)==read_count
if not a.pending:
    assert (before.st_size,before.st_mtime_ns)==(after.st_size,after.st_mtime_ns) and before.st_size%4==0,'wait for recorder stop'
data=np.frombuffer(blob,'<i2').reshape(-1,2)
raw=0.5*(data[:,0].astype(np.float32)+data[:,1].astype(np.float32))
q=resample_poly(raw,20,147);q-=np.median(q)
e=np.cumsum(np.r_[0.,q*q].astype(np.float64)); all_results={}
for label in S:
    file=a.assets/(label+'.ogg')
    template=np.frombuffer(subprocess.check_output(['ffmpeg','-threads','1','-nostdin','-loglevel','error','-i',str(file),'-f','s16le','-ac','1','-ar','6000','-']),'<i2').astype(np.float32)
    count=len(template);template-=template.mean();template/=np.linalg.norm(template)
    energy=e[count:]-e[:-count]
    corr=fftconvolve(q,template[::-1],mode='valid')/np.sqrt(np.maximum(energy,count*64))
    peak=int(np.argmax(corr))
    strong,_=find_peaks(corr,height=.8,distance=count*.85)
    def point(i):
        return dict(corr=round(float(corr[i]),6),start_seconds=float(i/WORK),end_seconds=float((i+count)/WORK),
            start_capture_frame=round(i*RATE/WORK),end_capture_frame_exclusive=round((i+count)*RATE/WORK))
    all_results[label]=dict(source_sha256=h(file.read_bytes()),best=point(peak),strong=[point(int(i)) for i in strong])
expected=all_results[a.expected]['best']
negative=max(d['best']['corr'] for k,d in all_results.items() if k!=a.expected)
images={role:{'name':f.name,'sha256':h(f.read_bytes()),'mtime_ns':f.stat().st_mtime_ns}
        for role,f in {'subtitle':a.subtitle,'biome':a.biome,'pulse_health':a.health}.items() if f}
result=dict(capture=a.raw.name,finished=not a.pending,sha256=h(blob),frames=len(raw),seconds=len(raw)/RATE,
    raw_format='s16le stereo 44100Hz',comparison_format='averaged mono polyphase 6000Hz',
    nonzero_fraction=round(float(np.mean(raw!=0)),6),peak_pcm=float(np.max(abs(raw))),
    expected=a.expected,expected_best=expected,largest_other_template=negative,
    positive_audio=expected['corr']>=.8 and expected['corr']-negative>=.5,
    references=all_results,linked_files=images)
print(json.dumps(result,indent=2))
