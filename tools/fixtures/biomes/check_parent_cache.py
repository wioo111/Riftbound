"""Reference behavioral model of the bounded parent cache; no Forge/JVM required."""
import gc
import random
import threading
import weakref
from concurrent.futures import ThreadPoolExecutor

MASK=(1<<32)-1

class Sampler:
    def __init__(self,salt,hashcode):
        self.salt=salt
        self.hashcode=hashcode

def original(seed, sampler, site, x, z):
    # Toy parent logic: different samplers can disagree at exactly the same anchor.
    return (seed ^ sampler.salt ^ site ^ 193*x ^ 183*z)&1==1

class Scope:
    def __init__(self, seed):
        self.seed=seed
        self.slots=[None]*256
        self.count=0

    def query(self,sampler,site,x,z,barrier=None):
        h=sampler.hashcode
        h ^= h>>16
        index=(h ^ (z&MASK)*0x9E3779B9 ^ (x&MASK)*0x85EBCA6B ^
               (0x7FEB352D if site==0 else 0))&255
        hit=self.slots[index]
        if hit is not None and hit[:3] == (x,z,site) and hit[3]() is sampler:
            return hit[4]
        val=original(self.seed,sampler,site,x,z)
        self.count+=1
        if barrier: barrier.wait()
        self.slots[index]=(x,z,site,weakref.ref(sampler),val)
        return val

def run():
    refs=[Sampler(i,12345) for i in range(8)] # deliberate identical identity hashes
    a,b=Scope(12001),Scope(948122)
    one,two=refs[:2]
    assert original(a.seed,one,0,0,0) != original(a.seed,two,0,0,0)
    for sc in (a,b):
        for s in (one,two,one):
            assert sc.query(s,0,0,0)==original(sc.seed,s,0,0,0)
    # Same anchor in a hot generation call sequence: one original lookup, no cache approximation.
    initial=a.count
    for _ in range(2048):
        assert a.query(one,0,-17,4)==original(a.seed,one,0,-17,4)
    assert a.count-initial==1
    # Concurrent misses in the same slot publish independent immutable entries.
    collision=Scope(-50119)
    barrier=threading.Barrier(2)
    with ThreadPoolExecutor(2) as pool:
        fs=[pool.submit(collision.query,s,0,-1,0,barrier) for s in (one,two)]
        assert [f.result() for f in fs]==[original(collision.seed,s,0,-1,0) for s in (one,two)]
        rng=random.Random(35)
        cases=[(rng.choice(refs),rng.randrange(2),rng.randint(-80,80),rng.randint(-80,80)) for _ in range(16000)]
        got=list(pool.map(lambda p: collision.query(*p),cases))
    assert got==[original(collision.seed,*p) for p in cases]
    # Caches don't retain a NoiseChunk/sampler after the last genuine user.
    transient=Sampler(495,3432)
    a.query(transient,1,3,7)
    ref=weakref.ref(transient)
    del transient
    gc.collect()
    assert ref() is None and any(s and s[3] is ref for s in a.slots)
    assert sum(s is not None for s in collision.slots)<=256
    print("PASS model: 16,000 concurrent comparisons, forced identity-hash collision, scope/site/anchor isolation, weak lifetime; 2,048 hot calls took one lookup")

if __name__=="__main__": run()
