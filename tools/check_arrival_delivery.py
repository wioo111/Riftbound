"""Compare the shipped, decoded assets and data graph across a content-preserving release."""
from io import BytesIO
from pathlib import Path
from zipfile import ZipFile
import json, hashlib, sys, subprocess, array, math
from PIL import Image

def rgba(blob):
    with Image.open(BytesIO(blob)) as im:
        return im.size,im.convert('RGBA').tobytes()

def compare(old,new):
    for p in old,new:
        print(p.name,p.stat().st_size,hashlib.sha256(p.read_bytes()).hexdigest())
    with ZipFile(old) as a, ZipFile(new) as b:
        assert b.testzip() is None
        names=[n for n in a.namelist() if n.startswith(('data/','assets/')) and not n.endswith('/')]
        assert not set(names)-set(b.namelist())
        for n in names:
            before,after=a.read(n),b.read(n)
            if before==after: continue
            if n.endswith('.png'): assert rgba(before)==rgba(after),n
            elif n.endswith('.json'):
                x,y=json.loads(before),json.loads(after)
                if '/lang/' in n or n.endswith('/sounds.json'):
                    assert all(y.get(k)==v for k,v in x.items()),n
                else: assert x==y,n
            else: raise AssertionError(n)
        print('PASS all',len(names),'old assets and data entries preserved, including',
              sum(n.endswith('.png') for n in names),'decoded textures')
        atlas=json.loads(b.read('assets/riftstrata/animations/arrivals.animation.json'))['animations']
        assert len(atlas)==10
        hashes=set()
        for key,clip in atlas.items():
            audio=b.read('assets/riftstrata/sounds/'+key.replace('.','_')+'.ogg')
            assert audio.startswith(b'OggS') and audio[39]==1 and int.from_bytes(audio[40:44],'little')==44100
            pcm=array.array('h',subprocess.check_output(['ffmpeg','-v','error','-i','pipe:0','-f','s16le','-'],input=audio))
            hashes.add(hashlib.sha256(pcm.tobytes()).digest())
            peak=max(map(abs,pcm))
            rms=math.sqrt(sum(x*x for x in pcm)/len(pcm))
            seconds=len(pcm)/44100
            assert abs(seconds-clip['animation_length'])<.03 and 1000<peak<32767 and rms>500,key
            print(f'{key} mono 44100Hz decoded={seconds:.3f}s animation={clip["animation_length"]:.3f}s peak={peak} rms={rms:.0f}')
        assert len(hashes)==10
        print('PASS ten distinct mono cues and clip durations')

if __name__=='__main__': compare(*map(Path,sys.argv[1:]))
