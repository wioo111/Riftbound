"""Original mono cues. Run manually with FFmpeg/libvorbis to regenerate shipped Ogg files."""
from rig import ASSETS, save
from math import sin,pi,exp
import random,subprocess,array
rng=random.Random(302)
folder=ASSETS/'sounds'
folder.mkdir(exist_ok=True)
index={}
for key,length,base,glide in [('lock',.32,820,720),('call',1.25,295,-102),('rush',.56,210,-150),('molt',1.65,175,360)]:
    name='ray_'+key
    pcm=array.array('h')
    noise=0
    rate=44100
    for n in range(int(length*rate)):
        t=n/rate
        x=t/length
        noise=noise*.91+rng.uniform(-.18,.18)
        phase=2*pi*(base*t+.5*glide*t*x)+sin(31*t)*.47
        env=min(1,t*90)*(1-x)**1.4
        if key=='lock':
            amp=(sin(phase)+.4*sin(phase*1.5))*(.18+.82*abs(sin(2*pi*x)))
        elif key=='rush':
            amp=(noise*2+.2*sin(phase))*sin(pi*x)
        elif key=='molt':
            amp=.44*sin(phase)+.55*sin(phase*1.5)+.36*sin(phase*2.52)+.21*sin(phase*4)
        else:
            amp=(sin(phase)+.32*sin(phase*2.01)+.2*sin(.5*phase))*(.65+.35*sin(13*t))
        pcm.append(round(29000*max(-1,min(1,env*amp))))
    subprocess.run(['ffmpeg','-loglevel','error','-y','-f','s16le','-ar',str(rate),'-ac','1','-i','-',
        '-c:a','libvorbis','-q:a','5','-fflags','+bitexact',str(folder/(name+'.ogg'))],input=pcm.tobytes(),check=True)
    index[name]=dict(subtitle='riftstrata.'+name,sounds=['riftstrata:'+name])
save('sounds.json',index)
