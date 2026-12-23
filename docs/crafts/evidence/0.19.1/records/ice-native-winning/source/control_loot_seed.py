"""Read-only reconstruction of MC 1.20.1 WorldgenRandom for three naturally opened ice temples.
The values are prior actual natural chest loot seeds, not modified test inputs.
Prediction is only a selection filter; the next genuine world must independently
generate the original structure and open the native container.
"""
MASK=(1<<64)-1
GOLDEN_RATIO=0x9E3779B97F4A7C15
SILVER_RATIO=0x6A09E667F3BCC909

def mix(x):
    x=(x^(x>>30))*0xBF58476D1CE4E5B9&MASK
    x=(x^(x>>27))*0x94D049BB133111EB&MASK
    return x^(x>>31)

def rotate(x,n): return ((x<<n)|(x>>(64-n)))&MASK
def signed32(x): return x-(1<<32) if x>>31 else x
def signed64(x): return x-(1<<64) if x>>63 else x
class Xoroshiro:
    def __init__(self,seed):
        a=seed&MASK^SILVER_RATIO
        self.lo=mix(a)
        self.hi=mix((a+GOLDEN_RATIO)&MASK)
    def raw(self):
        lo,hi=self.lo,self.hi
        out=(rotate((lo+hi)&MASK,17)+lo)&MASK
        hi^=lo
        self.lo=(rotate(lo,49)^hi^(hi<<21))&MASK
        self.hi=rotate(hi,28)
        return out
    def next32(self): return signed32(self.raw()>>32)
    def nextlong(self): return ((self.next32()<<32)+self.next32())&MASK

def seed_for_chest(world_seed,x,z,structure_index=37,step=4):
    r=Xoroshiro(world_seed)
    a,b=r.nextlong()|1,r.nextlong()|1
    deco=(((x//16*16)*a+(z//16*16)*b)^world_seed)&MASK
    r=Xoroshiro((deco+structure_index+10000*step)&MASK)
    return signed64(r.nextlong())

controls=[
    (-50119,5437,3648,2351166111727656350),
    (2066779,-14048,11652,-2966314285399456073),
    (120793123,-36755,13747,-2358188945345496409),
]
for world,x,z,observed in controls:
    predicted=seed_for_chest(world,x,z)
    assert predicted==observed, (predicted,observed)
    print(f"observed input world={world}, native chest x/z=({x},{z}); exact predicted signed loot seed={predicted}")
print("3/3 historical unopened natural chest seed controls exact. No new natural acquisition claimed.")
