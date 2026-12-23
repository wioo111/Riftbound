"""Create original Far Rift ambience Oggs; no input recordings or third-party assets."""
import argparse
import hashlib
import io
import math
from pathlib import Path
import struct
import subprocess
import wave

RATE=24000
ROOT=Path(__file__).resolve().parents[1]/'src/main/resources/assets/riftstrata/sounds/ambient/far_rift'
SPECS={
 'sky_isles': (68_208,3.6,[(420,1190,.75),(930,2010,.20)],.027),
 'void_wastes': (68_309,4.2,[(105,310,.74),(210,485,.22)],.023),
 'starlit_woods': (68_412,3.2,[(540,1070,.24),(1350,1960,.08)],.018,'chime'),
 'shattered_court': (68_506,3.7,[(90,290,.30),(360,700,.09)],.021,'stone'),
}

def write_pcm(seed,seconds,bands,target,signature=None):
    # 32-bit xorshift is used solely as repeatable band-limited audio noise.
    r=seed; samples=round(RATE*seconds)
    coeff=[(math.exp(-math.tau*low/RATE),math.exp(-math.tau*high/RATE),weight) for low,high,weight in bands]
    acc=[[0.,0.,0.,0.] for _ in bands]
    data=[]
    for i in range(samples):
        t=i/(samples-1); total=0.
        for l,(lo,hi,w) in enumerate(coeff):
            r^=(r<<13)&0xffffffff;r^=r>>17;r^=(r<<5)&0xffffffff
            x=r/2147483648.-1.
            # Two first-order lowpasses followed by two highpasses.
            f1,f2,g1,g2=acc[l]
            f1=hi*f1+(1-hi)*x; f2=hi*f2+(1-hi)*f1
            g1=lo*g1+(1-lo)*f2; q=f2-g1
            g2=lo*g2+(1-lo)*q; q-=g2
            acc[l]=[f1,f2,g1,g2]
            swell=.85+.15*math.sin(math.tau*((1.08+l*.47)*t+.12*l))
            total+=w*swell*q
        age=i/RATE
        if signature=='chime':
            # Three glassy attacks, gently detuned as the tone decays in the forest.
            for start,hz,loud in ((.29,611.,.055),(.97,774.,.042),(1.58,940.,.038)):
                v=age-start
                if v>=0:
                    attack=min(v/.035,1.);decay=math.exp(-5.4*v)
                    total+=loud*attack*decay*(math.sin(math.tau*(hz*v+1.5*v*v))+.24*math.sin(math.tau*hz*1.72*v))
        elif signature=='stone':
            # Two low masonry taps with an asymmetric, decaying late reflection.
            for start,hz,loud in ((.45,143.,.076),(.81,126.,.029),(1.30,166.,.058),(1.82,131.,.018)):
                v=age-start
                if v>=0:
                    attack=min(v/.019,1.);decay=math.exp(-11.7*v)
                    total+=loud*attack*decay*(math.sin(math.tau*hz*v)+.34*math.sin(math.tau*hz*2.28*v))
        envelope=math.sin(math.pi*t)**2
        data.append(total*envelope)
    gain=target/math.sqrt(sum(a*a for a in data)/samples)
    maximum=max(abs(x) for x in data)
    gain=min(gain,.13/maximum)
    values=[round(x*gain*32767) for x in data]
    assert values[0]==values[-1]==0 and max(map(abs,values))<=4260
    f=io.BytesIO()
    with wave.open(f,'wb') as out:
        out.setparams((1,2,RATE,samples,'NONE','not compressed'))
        out.writeframes(struct.pack(f'<{samples}h',*values))
    return f.getvalue()

def encode(wav):
    return subprocess.run(['ffmpeg','-nostdin','-hide_banner','-loglevel','error',
        '-fflags','+bitexact','-f','wav','-i','pipe:0','-map_metadata','-1','-c:a','libvorbis',
        '-q:a','3','-flags:a','+bitexact','-fflags','+bitexact','-f','ogg','pipe:1'],
        input=wav,check=True,stdout=subprocess.PIPE).stdout

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('--write',action='store_true')
    a=p.parse_args()
    for key,args in SPECS.items():
        out=ROOT/(key+'.ogg'); raw=encode(write_pcm(*args))
        if not raw.startswith(b'OggS'):p.error('unexpected audio encoder output')
        if not out.is_file() or out.read_bytes()!=raw:
            if not a.write:p.error('regenerate: '+key)
            out.parent.mkdir(parents=True,exist_ok=True);out.write_bytes(raw)
        print(hashlib.sha256(raw).hexdigest(),out.name)

if __name__=='__main__': main()
