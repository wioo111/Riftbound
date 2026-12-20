"""Deterministic Bedrock geometry, box UV atlas and GeckoLib clips for Riftstrata."""
from pathlib import Path
from PIL import Image
import json, random

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / 'src/main/resources/assets/riftstrata'

rng = random.Random(41)
N = 512
regions = []
atlas = Image.new('RGB', (N, N), '#152432')
colors = dict(basalt='344760', edge='627d94', joint='172539', snow='c0ecf6',
              ice='51c2ee', light='a0fcff', bronze='ba8952', deep='23739f')
bones = {}
u = v = shelf = 0


def save(path, data):
    file = ASSETS / path
    file.parent.mkdir(exist_ok=True, parents=True)
    file.write_text(json.dumps(data, indent=2, ensure_ascii=False)+'\n', encoding='utf8')


def uv(size, mat):
    global u, v, shelf
    w, h, d = size
    width, height = 2*(w+d), h+d
    if u+width >= N:
        u, v, shelf = 0, v+shelf+2, 0
    assert v+height <= N
    base = bytes.fromhex(colors[mat])
    # Shade each face separately. Chipped edges, strata and crystal striations.
    for x, y, a, b, shade in [(d,0,w,d,20),(d+w,0,w,d,-18),(0,d,d,h,-6),
                              (d,d,w,h,0),(d+w,d,d,h,-9),(2*d+w,d,w,h,0)]:
        for j in range(b):
            for i in range(a):
                k = shade + rng.randrange(-9, 10)
                if mat in ('light','ice','deep'):
                    k += (1-j/b)*36 + (24 if (i+j//3)%5 == 0 else 0)
                else:
                    k += ((i//3*7+j//2*11)%17)-8
                    if rng.random() < .055:
                        k -= 19
                if j == 0: k += 24
                elif j == b-1: k -= 24
                elif i in (0,a-1): k += 9
                atlas.putpixel((u+x+i,v+y+j),tuple(max(0,min(255,int(c+k))) for c in base))
    regions.append((mat,(u,v,u+width,v+height)))
    start = [u,v]
    u += width+2
    shelf = max(shelf, height)
    return start


def bone(name, pivot, parent=None):
    bones[name] = dict(name=name, pivot=pivot, cubes=[])
    if parent: bones[name]['parent'] = parent


def box(name, center, size, mat, rot=None):
    cube = dict(origin=[x-s/2 for x,s in zip(center,size)], size=size, uv=uv(size,mat))
    if rot: cube.update(pivot=center,rotation=rot)
    bones[name]['cubes'].append(cube)


clips = {}
zero = [0,0,0]


def clip(name, duration, tracks, loop=False):
    result = {}
    for key, frames in tracks.items():
        joint, _, channel = key.partition('.')
        assert joint in bones and max(frames) <= duration
        result.setdefault(joint,{})[channel or 'rotation'] = {str(t/20):xyz for t,xyz in sorted(frames.items())}
    clips[name] = dict(loop=loop, animation_length=duration/20,bones=result)
