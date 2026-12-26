#!/usr/bin/env python3
"""Pinned actual Forge mapped + SRG Bee decorator ABI. No JVM or game launch."""
import argparse,hashlib,sys,struct,zipfile
from pathlib import Path
ROOT=Path(__file__).resolve().parents[3]
sys.path.insert(0,str(ROOT/'tools'))
from check_wayfinding_merchant_abi import Klass,Reader
B='net/minecraft/world/level/levelgen/feature/treedecorators/BeehiveDecorator'
C=B.rsplit('/',1)[0]+'/TreeDecorator$Context'
P='net/minecraft/core/BlockPos';D='net/minecraft/core/Direction'
DESC=f'(L{C};L{P};)Z'
PIN={'mapped':'e0d56098a54d451668bb0b0ad2d880e5f594808e4db75372b5e00d488034ca53','srg':'3c7c0855b74aa386fd190870515e53d79bc3b7e3b8364b86f43507fa49a6e28a'}
PLACE_SHAPE='25,182,58,25,185,25,180,149,155,177,25,182,58,25,182,58,25,185,154,25,3,185,192,182,4,100,25,3,185,192,182,4,96,184,167,25,3,185,192,182,4,96,25,6,185,96,25,25,185,4,100,185,192,182,184,54,25,185,21,186,185,186,185,184,185,192,58,25,185,153,177,25,184,25,185,25,186,185,185,58,25,182,153,177,25,25,182,192,178,182,178,178,182,192,182,25,182,25,182,192,178,185,25,186,182,177'
NAMES={'mapped':('lambda$place$5','isAir','relative','WORLDGEN_FACING','place','setBlock','getBlockEntity'),'srg':('m_226020_','m_226059_','m_121945_','f_202294_','m_214187_','m_226061_','m_141902_')}
def sha(b):return hashlib.sha256(b).hexdigest()
def member(k,i):
    _,cl,nt=k.cp[i];_,n,d=k.cp[nt]
    return k.cp[k.cp[cl][1]],k.cp[n],k.cp[d]
def instructions(code):
    p=0
    while p<len(code):
        pc=p;op=code[p];p+=1
        if op in (0xaa,0xab):
            p+=(4-p%4)%4;p+=4
            if op==0xaa:a,b=struct.unpack_from('>ii',code,p);p+=8+4*(b-a+1)
            else:n=struct.unpack_from('>i',code,p)[0];p+=4+8*n
        elif op==0xc4:p+=5 if code[p]==0x84 else 3
        elif op in (0x10,0x12,0xa9,0xbc) or 0x15<=op<=0x19 or 0x36<=op<=0x3a:p+=1
        elif op in (0x11,0x13,0x14,0x84,0xbb,0xbd,0xc0,0xc1,0xc6,0xc7) or 0x99<=op<=0xa8 or 0xb2<=op<=0xb8:p+=2
        elif op==0xc5:p+=3
        elif op in (0xb9,0xba,0xc8,0xc9):p+=4
        assert p<=len(code);yield pc,op,code[pc+1:p]
def extras(raw,k):
    """Read exact Code attributes and BootstrapMethods without class loading."""
    r=Reader(raw);r.take(8);n=r.u(2);i=1;handles={}
    while i<n:
        t=r.u(1)
        if t==1:r.take(r.u(2))
        elif t in (3,4):r.take(4)
        elif t in (5,6):r.take(8);i+=1
        elif t in (7,8,16,19,20):r.take(2)
        elif t in (9,10,11,12,17,18):r.take(4)
        elif t==15:handles[i]=(15,r.u(1),r.u(2))
        else:raise AssertionError(t)
        i+=1
    r.take(6);r.take(r.u(2)*2);codes={}
    for g in (0,1):
        for _ in range(r.u(2)):
            flags,name,desc=r.u(2),k.cp[r.u(2)],k.cp[r.u(2)]
            for _ in range(r.u(2)):
                a=k.cp[r.u(2)];b=r.take(r.u(4))
                if g and a=='Code':
                    c=Reader(b);stack,locals_=c.u(2),c.u(2);c.take(c.u(4));codes[name,desc]=(stack,locals_,c.u(2))
    boot=None
    for _ in range(r.u(2)):
        a=k.cp[r.u(2)];b=r.take(r.u(4))
        if a=='BootstrapMethods':
            q=Reader(b);boot=[]
            for _ in range(q.u(2)):
                q.u(2);boot.append([q.u(2)for _ in range(q.u(2))])
    assert boot is not None;return codes,boot,handles

def check(p,mode):
    with zipfile.ZipFile(p)as z:
        raw=z.read(B+'.class');assert sha(raw)==PIN[mode],(mode,sha(raw));k=Klass(raw);codes,boot,handles=extras(raw,k)
        pred,air,relative,facing,place,setter,be=NAMES[mode]
        flags,code=k.methods[pred,DESC];assert flags==0x100a and codes[pred,DESC]==(3,2,0)
        rows=list(instructions(code));assert [(i,op)for i,op,_ in rows]==[(0,0x2a),(1,0x2b),(2,0xb6),(5,0x99),(8,0x2a),(9,0x2b),(10,0xb2),(13,0xb6),(16,0xb6),(19,0x99),(22,4),(23,0xa7),(26,3),(27,0xac)]
        row={i:(op,a)for i,op,a in rows};ref=lambda i:member(k,int.from_bytes(row[i][1][:2],'big'))
        assert ref(2)==ref(16)==(C,air,f'(L{P};)Z')
        assert ref(10)==(B,facing,f'L{D};') and ref(13)==(P,relative,f'(L{D};)L{P};')
        assert all(i+int.from_bytes(row[i][1],'big',signed=True)==target for i,target in ((5,26),(19,26),(23,27)))
        init=list(instructions(k.methods['<clinit>','()V'][1]));writes=[j for j,(pc,op,a) in enumerate(init)if op==0xb3 and member(k,int.from_bytes(a,'big'))==(B,facing,f'L{D};')];assert len(writes)==1
        _,op,a=init[writes[0]-1];assert op==0xb2 and member(k,int.from_bytes(a,'big'))==(D,'SOUTH',f'L{D};')
        body=list(instructions(k.methods[place,f'(L{C};)V'][1]));links=[];sets=[];begets=[];shuffles=[]
        def normalized(op):
            if 0x1a<=op<=0x2d:return 0x15+(op-0x1a)//4
            if 0x3b<=op<=0x4e:return 0x36+(op-0x3b)//4
            return 0x12 if op in (0x13,0x14) else 0xa7 if op==0xc8 else op
        assert ','.join(str(normalized(op))for _,op,_ in body)==PLACE_SHAPE
        for j,(pc,op,a)in enumerate(body):
            if op==0xba:
                _,bs,_=k.cp[int.from_bytes(a[:2],'big')]
                for n in boot[bs]:
                    v=handles.get(n)
                    if v is not None and v[0]==15 and member(k,v[2])==(B,pred,DESC):
                        assert v[1]==6;links.append(j)
            if op==0xb8 and member(k,int.from_bytes(a[:2],'big'))==('java/util/Collections','shuffle','(Ljava/util/List;)V'):shuffles.append(j)
            if op in (0xb6,0xb9):
                v=member(k,int.from_bytes(a[:2],'big'))
                if v==(C,setter,f'(L{P};Lnet/minecraft/world/level/block/state/BlockState;)V'):sets.append(j)
                if v==('net/minecraft/world/level/LevelSimulatedReader',be,f'(L{P};Lnet/minecraft/world/level/block/entity/BlockEntityType;)Ljava/util/Optional;'):begets.append(j)
        assert len(shuffles)==len(links)==len(sets)==len(begets)==1 and shuffles[0]<links[0]<sets[0]<begets[0]
        assert [member(k,int.from_bytes(body[links[0]+i][2][:2],'big')) for i in (1,2)]==[('java/util/stream/Stream','filter','(Ljava/util/function/Predicate;)Ljava/util/stream/Stream;'),('java/util/stream/Stream','findFirst','()Ljava/util/Optional;')]
        # Context level is a simple direct field getter; no acquisition.
        context=Klass(z.read(C+'.class'));name='level'if mode=='mapped'else'm_226058_';assert context.calls(name,'()Lnet/minecraft/world/level/LevelSimulatedReader;')==[]
        print(f'PASS {mode} class {PIN[mode]} exact 14 predicate instructions, SOUTH, positive pc22, original shuffle/filter/findFirst/setter/BE binding')

def main():
    p=argparse.ArgumentParser();p.add_argument('--mapped',type=Path,required=True);p.add_argument('--srg',type=Path,required=True);a=p.parse_args()
    check(a.mapped,'mapped');check(a.srg,'srg')
    js=(ROOT/'src/main/resources/coremods/riftstrata_authored_worldgen_guard.js').read_text();assert PLACE_SHAPE in js;assert all(t in js for t in ('riftstrataLostVillageBeeCandidate','validatePredicate(m)','a.length===14','allowNativeBeeCandidate',"A.mapMethod('m_226020_')",'node.methods.set(methodIndex,cloned)','RIFTSTRATA_LOST_VILLAGE_BEE_HOOK_HOLD','method.accept(cloned)'))
    # Control-flow model only: old false stays false; unknown/missing ownership
    # leaves an eligible native candidate untouched. No new list/random draw.
    from itertools import product
    def native_candidate(air,south,proof):return air and south and not proof
    for air,south,proof in product((False,True),repeat=3):
        got=native_candidate(air,south,proof);assert got==(False if not(air and south) else not proof)
    assert next((i for i,(a,b,c)in enumerate([(True,True,True),(True,False,False),(True,True,False)])if native_candidate(a,b,c)),None)==2
    assert next((i for i,(a,b,c)in enumerate([(True,True,True),(True,False,False)])if native_candidate(a,b,c)),None)is None
    print('PASS source transform ABI and candidate model; no actual ASM/JVM/Forge transform or native bee placement measured')
if __name__=='__main__':main()
