"""Original crystalline-wing sound, procedural sine/filtered-noise only."""
from pathlib import Path
from math import sin, pi, exp
import array, random, subprocess, tempfile, wave
from rig import ASSETS
RATE=24000
def synth(name,duration,base,clicks):
    rng=random.Random(304+len(name));out=array.array('h');filtered=0
    for i in range(round(RATE*duration)):
        t=i/RATE
        f=0.
        for onset,weight in clicks:
            dt=t-onset
            if dt>=0:
                f+=weight*exp(-dt*12)*(sin(2*pi*base*dt)+.47*sin(2*pi*base*1.58*dt)+.2*sin(2*pi*base*2.29*dt))
        filtered=.86*filtered+.14*rng.uniform(-1,1)
        fade=min(1,t/.008)*min(1,(duration-t)/.055)
        value=f*.35+filtered*.32*exp(-t*9)
        out.append(round(max(-1,min(1,value*fade))*19000))
    with tempfile.TemporaryDirectory() as tmp:
        wav=Path(tmp)/'voice.wav'
        with wave.open(str(wav),'wb') as w:
            w.setnchannels(1);w.setsampwidth(2);w.setframerate(RATE);w.writeframes(out.tobytes())
        subprocess.run(['ffmpeg','-loglevel','error','-y','-i',str(wav),'-c:a','libvorbis','-q:a','4',
                        '-serial_offset','304','-fflags','+bitexact',str(ASSETS/'sounds/entity'/f'crystal_butterfly_{name}.ogg')],check=True)
if __name__=='__main__':
    synth('wings',.49,1150,[(0,.6),(.095,.35),(.2,.24)])
    synth('perch',.32,1420,[(0,.64),(.035,.2)])
    synth('hurt',.30,1630,[(0,.78),(.055,.35)])
    synth('death',.58,760,[(0,.62),(.18,.37),(.29,.16)])
