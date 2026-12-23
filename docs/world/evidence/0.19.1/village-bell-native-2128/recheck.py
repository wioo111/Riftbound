"""Recoverable GUI audio-path control vs native #279 village cue: no gameplay actions."""
import os
for k in ('OPENBLAS_NUM_THREADS','OMP_NUM_THREADS','MKL_NUM_THREADS'):os.environ[k]='1'
from pathlib import Path
import hashlib,json,subprocess,sys
import numpy as np
from scipy.signal import fftconvolve,resample_poly
D=Path(sys.argv[1]); R=Path(sys.argv[2]); AS=R/'gui-qa-new/assets'
ident='minecraft/sounds/block/bell/resonate.ogg'
data=json.loads((AS/'indexes/5.json').read_text())['objects'][ident]
src=AS/'objects'/data['hash'][:2]/data['hash']
sha=lambda s:hashlib.sha256(s).hexdigest()
assert hashlib.sha1(src.read_bytes()).hexdigest()==data['hash']
hz=int(subprocess.check_output(['ffprobe','-v','error','-select_streams','a:0','-show_entries','stream=sample_rate','-of','csv=p=0',str(src)]))
assert hz==48000
pitches=(.64,.90,1.)
def extract(pitch):
    ff=['ffmpeg','-threads','1','-nostdin','-loglevel','error','-i',str(src),'-af',f'asetrate={round(hz*pitch)},aresample=6000','-f','s16le','-ac','1','-']
    w=np.frombuffer(subprocess.check_output(ff),'<i2').astype(np.float32);w-=w.mean();w/=np.linalg.norm(w)
    return w
refs={str(p):extract(p) for p in pitches}
def score(q,t):
    if len(q)<len(t):return dict(status='recording shorter than reference',reference_sec=len(t)/6000)
    if not np.any(q):return dict(corr=0.,status='digital silence',reference_sec=len(t)/6000)
    e=np.cumsum(np.r_[0.,q*q].astype(np.float64));
    corr=fftconvolve(q,t[::-1],mode='valid')/np.sqrt(np.maximum(e[len(t):]-e[:-len(t)],len(t)*64))
    i=int(np.argmax(corr)); return dict(corr=round(float(corr[i]),6),start_sec=i/6000,end_sec=(i+len(t))/6000,
        pcm_start_frame=round(i*44100/6000),pcm_end_exclusive=round((i+len(t))*44100/6000))
labels=('bell-native','diagnostic-vanilla','diagnostic-alias','diagnostic-custom','diagnostic-reload','bell-recovered')
rows={}
for n in labels:
    p=D/f'village279-{n}.pcm'; raw=p.read_bytes(); assert len(raw)%4==0
    d=np.frombuffer(raw,'<i2').reshape(-1,2).astype(np.float32)
    q=resample_poly(d.mean(1),20,147);q-=np.median(q)
    rows[n]=dict(sha=sha(raw),frames=len(d),seconds=len(d)/44100,raw_peak=int(np.max(np.abs(d))),
        nonzero_samples=int(np.count_nonzero(d)),templates={k:score(q,t) for k,t in refs.items()})
assert all(rows[k]['nonzero_samples']==0 and rows[k]['raw_peak']==0 for k in labels[:4])
# The diagnostic capture starts earlier than the command and truncates the full tail.
# Verify 1.667s of onset at pitch .90, retaining the lower full-tail score transparently.
v=np.frombuffer(subprocess.check_output(['ffmpeg','-loglevel','error','-threads','1','-i',str(src),'-f','s16le','-ac','1','-ar','6000','-']),'<i2').astype(np.float32)
intro=np.interp(np.arange(10000)*.9,np.arange(len(v)),v).astype(np.float32)
intro-=intro.mean();intro/=np.linalg.norm(intro)
q=resample_poly(np.frombuffer((D/'village279-diagnostic-reload.pcm').read_bytes(),'<i2').reshape(-1,2).astype(np.float32).mean(1),20,147)
q-=np.median(q);rows['diagnostic-reload']['matched_intro_0.90']=score(q,intro)
assert rows['diagnostic-reload']['matched_intro_0.90']['corr']>.95
s=rows['bell-recovered']['templates']['0.64']; assert s['corr']>.9 and abs(s['start_sec']-6.260333)<.02
assert all(rows['bell-recovered']['templates'][x]['corr']<s['corr']-.3 for x in ('0.9','1.0'))
print(json.dumps(dict(scope='private local runtime QA; no original vanilla audio asset in bundle; diagnostics not native gameplay proof',
    native_bell_pitch_in_production=.64, comparison_pitches=pitches,source_minecraft_asset_id=ident,
    source_vanilla_asset_sha1=data['hash'],asset_rate=hz,raw_format='stereo 44100Hz signed PCM16LE',
    analysis='6kHz averaged mono normalized waveform crosscorrelation, exact source pitch fixed .64 by production; .90 is diagnostic control, 1.00 is additional comparison',
    trials=rows),indent=2))
