"""Original mono synthetic ordinary-whale vocalizations. No sampled material."""
from pathlib import Path
from math import sin, pi, exp
import array, random, subprocess, wave, tempfile
from rig import ASSETS
RATE=24000
def render(name, duration, base, rise, wobble):
    rng=random.Random(303+len(name))
    out=array.array('h'); phase=0.; breath=0.
    for i in range(round(duration*RATE)):
        t=i/RATE; x=t/duration
        envelope=min(1,t/.55)*min(1,(duration-t)/.8)*(.68+.28*sin(pi*x))
        f=base+rise*sin(pi*x)+wobble*sin(2*pi*.32*t)+3*sin(2*pi*.72*t)
        phase+=2*pi*f/RATE
        breath=.994*breath+.006*rng.uniform(-1,1)
        value=(.52*sin(phase)+.26*sin(phase*2+.2*sin(t))+
               .10*sin(phase*3+.7*sin(t*1.3))+.08*sin(phase*1.499)+.03*breath)
        out.append(round(max(-1,min(1,value*envelope)) * 26000))
    target=ASSETS/'sounds/entity'/f'floating_whale_{name}.ogg'
    with tempfile.TemporaryDirectory() as tmp:
        p=Path(tmp)/'voice.wav'
        with wave.open(str(p),'wb') as w:
            w.setnchannels(1); w.setsampwidth(2); w.setframerate(RATE); w.writeframes(out.tobytes())
        subprocess.run(['ffmpeg','-loglevel','error','-y','-i',str(p),'-c:a','libvorbis','-q:a','4',
                        '-serial_offset','303','-fflags','+bitexact',str(target)],check=True)
if __name__=='__main__':
    render('call',5.8,54,21,5)
    render('hurt',1.05,87,32,12)
    render('death',3.1,45,-9,3)
