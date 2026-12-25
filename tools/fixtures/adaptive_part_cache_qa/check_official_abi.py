#!/usr/bin/env python3
"""Read exact official mapped bytecode metadata without running JVM.
API existence only; not compile/remap/runtime proof.
"""
from pathlib import Path
import argparse,json,struct,zipfile,hashlib
from RUN import sha,source_pins
def parsed(blob):
    offset=0
    def take(n):
        nonlocal offset
        b=blob[offset:offset+n];assert len(b)==n;offset+=n;return b
    def u1():return take(1)[0]
    def u2():return struct.unpack('>H',take(2))[0]
    def u4():return struct.unpack('>I',take(4))[0]
    assert u4()==0xcafebabe;u2();u2();cp=[None]*u2();i=1
    while i<len(cp):
        tag=u1()
        if tag==1:cp[i]=take(u2()).decode('utf8','replace')
        elif tag in (3,4):take(4)
        elif tag in (5,6):take(8);i+=1
        elif tag in (7,8,16,19,20):cp[i]=u2()
        elif tag in (9,10,11,12,17,18):cp[i]=(u2(),u2())
        elif tag==15:take(3)
        else:raise ValueError(tag)
        i+=1
    u2();this=u2();super_id=u2();super_name=cp[cp[super_id]]if super_id else None
    for _ in range(u2()):u2()
    def members():
        out={}
        for _ in range(u2()):
            flags,name,desc=u2(),cp[u2()],cp[u2()];out[(name,desc)]=flags
            for _ in range(u2()):u2();take(u4())
        return out
    return dict(name=cp[cp[this]],super=super_name,fields=members(),methods=members())
def check(build,receipt_sha,classpath_sha):
    r=build/'official-receipt.json';assert sha(r)==receipt_sha;receipt=json.loads(r.read_text())
    mapped=build/'mapped.jar';prod=build/'private-complete.jar';cp=build/'compile-classpath.txt'
    assert sha(mapped)==receipt['mapped']and sha(prod)==receipt['production']and sha(cp)==classpath_sha
    paths=[mapped,*[Path(x)for x in cp.read_text().strip().split(':')]]
    zips=[zipfile.ZipFile(p)for p in paths]
    def cls(n):
        path=n+'.class'
        for z in zips:
            try:return parsed(z.read(path))
            except KeyError:continue
        raise KeyError(n)
    def method(n,m,d,public=True):
        seen=set()
        while n and n not in seen:
            seen.add(n);c=cls(n)
            flags=c['methods'].get((m,d))
            if flags is not None:
                assert not public or flags&1,(n,m,d,flags)
                return n
            n=c['super']
        raise AssertionError((n,m,d))
    q='dev/riftstrata/world/reshape/';mc='net/minecraft/'
    method(q+'AdaptiveSurfacePiece','<init>','(Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplateManager;Lnet/minecraft/world/level/levelgen/structure/PoolElementStructurePiece;Lnet/minecraft/world/level/ChunkPos;L'+q+'AdaptiveSurfacePiece$Family;Ljava/util/List;Ljava/util/List;Ljava/util/List;Ljava/util/List;Ljava/util/List;)V')
    for m,d in [('geometry','()Ljava/util/Optional;'),('validSurface','()Z'),('rootChunk','()Lnet/minecraft/world/level/ChunkPos;'),('waystationChildren','()Ljava/util/List;'),('royalWings','()Ljava/util/List;')]:
        method(q+'AdaptiveSurfacePiece',m,d,public=m!='geometry')
    method(q+'WaystationChild','of','(Ljava/lang/String;)Ljava/util/Optional;')
    method(q+'WaystationChild','exact','(Ljava/util/List;)Z')
    method(q+'RoyalCourtWing','canonical','()Ljava/util/List;')
    for n in ('WaystationChild','RoyalCourtWing'):
        for m,d in [('asset','()Ljava/lang/String;'),('size','()Lnet/minecraft/core/Vec3i;')]:method(q+n,m,d)
    method(q+'SurfaceRoute','<init>','(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;IIIL'+q+'SurfaceRoute$Mode;)V')
    method(mc+'server/MinecraftServer','getStructureManager','()Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplateManager;')
    method(mc+'world/level/levelgen/structure/templatesystem/StructureTemplateManager','get','(Lnet/minecraft/resources/ResourceLocation;)Ljava/util/Optional;')
    method(mc+'world/level/levelgen/structure/templatesystem/StructureTemplate','getSize','()Lnet/minecraft/core/Vec3i;')
    method(mc+'world/level/levelgen/structure/pools/StructureTemplatePool','getRandomTemplate','(Lnet/minecraft/util/RandomSource;)Lnet/minecraft/world/level/levelgen/structure/pools/StructurePoolElement;')
    method(mc+'world/level/levelgen/structure/pools/StructureTemplatePool','size','()I')
    method(mc+'world/level/levelgen/structure/pools/StructurePoolElement','getGroundLevelDelta','()I')
    method(mc+'world/level/levelgen/structure/pools/StructurePoolElement','getBoundingBox','(Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplateManager;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Rotation;)Lnet/minecraft/world/level/levelgen/structure/BoundingBox;')
    method(mc+'world/level/levelgen/structure/PoolElementStructurePiece','<init>','(Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplateManager;Lnet/minecraft/world/level/levelgen/structure/pools/StructurePoolElement;Lnet/minecraft/core/BlockPos;ILnet/minecraft/world/level/block/Rotation;Lnet/minecraft/world/level/levelgen/structure/BoundingBox;)V')
    method(mc+'core/BlockPos','asLong','(III)J')
    method(mc+'server/level/ServerChunkCache','getChunkNow','(II)Lnet/minecraft/world/level/chunk/LevelChunk;')
    method(mc+'server/level/ServerLevel','getForcedChunks','()Lit/unimi/dsi/fastutil/longs/LongSet;')
    method(mc+'server/MinecraftServer','halt','(Z)V')
    g=cls(q+'AdaptiveSurfacePiece$Geometry')
    for m,d in [('columns','()Ljava/util/Map;'),('residents','()Ljava/util/List;')]:assert (m,d)in g['methods']
    for n in ('Source','Resident'):assert ('local','()Lnet/minecraft/core/BlockPos;')in cls(q+'AdaptiveSurfacePiece$'+n)['methods']
    assert ('COMPOSITES','Ljava/util/List;')in cls(q+'AdaptiveSurfacePiece')['fields']
    mode='B'if ('parts','()Ljava/util/List;')in g['methods']else'A'
    if mode=='B':assert ('PARTS','Ljava/util/List;')in cls(q+'AdaptiveSurfacePiece')['fields']
    root=Path(__file__).resolve().parents[3]/'src/main/resources'
    pins=source_pins(prod);assert all(hashlib.sha256(__import__('gzip').decompress((root/n).read_bytes())).hexdigest()==h for n,h in pins.items())
    for z in zips:z.close()
    return dict(scope='exact official mapped bytecode method and data ABI existence; no Java compilation/runtime',arm=mode,source=receipt['sourceCommit'],mapped=receipt['mapped'],production=receipt['production'],actualSourceRawPins=len(pins))
if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('--build',type=Path,required=True);p.add_argument('--receipt-sha',required=True);p.add_argument('--classpath-sha',required=True);a=p.parse_args()
    print(json.dumps(check(a.build,a.receipt_sha,a.classpath_sha),indent=2))
