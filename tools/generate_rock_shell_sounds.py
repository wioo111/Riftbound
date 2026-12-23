"""Original stone-contact/noise synthesis for ordinary rock shell, no samples."""
from pathlib import Path
from math import sin,pi,exp
import array,random,subprocess,tempfile,wave
from rig import ASSETS
RATE=24000
def synth(name,duration,impacts,scrape):
    rng=random.Random(305+len(name));pcm=array.array('h');slow=0.;fast=0.
    for i in range(round(RATE*duration)):
        t=i/RATE;noise=rng.uniform(-1,1)
        slow=.93*slow+.07*noise;fast=.58*fast+.42*noise
        texture=(fast-slow)*scrape*(.45+.55*sin(pi*t/duration))*(.6+.4*sin(2*pi*9*t)**2)
        tone=0.
        for start,amp,f in impacts:
            dt=t-start
            if dt>=0:tone+=amp*exp(-dt*19)*(sin(2*pi*f*dt)+.38*sin(2*pi*f*2.07*dt)+fast*.8)
        v=(texture*.8+tone*.48)*min(1,t/.01)*min(1,(duration-t)/.07)
        pcm.append(round(max(-1,min(1,v))*22000))
    with tempfile.TemporaryDirectory() as tmp:
        path=Path(tmp)/'sound.wav'
        with wave.open(str(path),'wb') as w:
            w.setnchannels(1);w.setsampwidth(2);w.setframerate(RATE);w.writeframes(pcm.tobytes())
        subprocess.run(['ffmpeg','-loglevel','error','-y','-i',str(path),'-c:a','libvorbis','-q:a','4',
                        '-serial_offset','305','-fflags','+bitexact',str(ASSETS/'sounds/entity'/f'rock_shell_{name}.ogg')],check=True)
if __name__=='__main__':
    synth('scrape',.63,[(.04,.6,95),(.18,.36,145),(.37,.28,104)],.83)
    synth('pebbles',.58,[(0,.5,150),(.11,.41,180),(.19,.34,220),(.31,.24,175),(.42,.14,250)],.22)
    synth('hurt',.37,[(0,.83,92),(.07,.32,119)],.48)
    synth('death',.94,[(0,.68,65),(.23,.57,87),(.41,.33,101),(.62,.2,125)],.56)
