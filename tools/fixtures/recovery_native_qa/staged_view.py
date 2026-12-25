"""Prepare an exact closed private synthetic world copy at the authored road for art inspection.

Only the copy's spawn XYZ/angle and spawnRadius change. Blocks, structures,
inventories, game mode and original world files are untouched. Not natural travel.
"""
from pathlib import Path
import gzip,io,json,math,shutil,struct,sys
from restore_toolchain import WORK,digest
from saved_upgrade import read_chunk
from run import tree
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'world'))
from check_abyss import nbt_lite
from collect_saved_population import palette
def edits(blob,patch):
    stream=io.BytesIO(blob);out=bytearray();touched=set()
    def take(n):
        assert 0<=n<=len(blob);v=stream.read(n);assert len(v)==n;return v
    def cp(n):v=take(n);out.extend(v);return v
    def u8():return cp(1)[0]
    def name():return cp(struct.unpack('>H',cp(2))[0]).decode()
    def val(t,path):
        if path in patch:
            want,v=patch[path];assert t==want and path not in touched;touched.add(path)
            if t==1:take(1);out.extend(struct.pack('>b',v))
            elif t in (3,5):take(4);out.extend(struct.pack('>i'if t==3 else'>f',v))
            elif t==8:take(struct.unpack('>H',take(2))[0]);s=v.encode();out.extend(struct.pack('>H',len(s))+s)
            else:raise ValueError(t)
        elif t in (1,2,3,4,5,6):cp((0,1,2,4,8,4,8)[t])
        elif t in(7,11,12):n=struct.unpack('>i',cp(4))[0];cp(n*{7:1,11:4,12:8}[t])
        elif t==8:cp(struct.unpack('>H',cp(2))[0])
        elif t==9:
            tt=u8();n=struct.unpack('>i',cp(4))[0];assert 0<=n<=len(blob)
            for i in range(n):val(tt,path+(i,))
        elif t==10:
            while (tt:=u8()):k=name();val(tt,path+(k,))
        else:raise ValueError(t)
    t=u8();assert t==10;name();val(t,());assert stream.read()==b''and touched==set(patch);return bytes(out)
def prepare(world,receipt,receipt_sha,rev,diagnostic=False,view="approach",stagedTour=False):
    assert view in ("approach","market","saloon-street","upper-walk")
    receipt=receipt.resolve(strict=True);assert digest(receipt)==receipt_sha and receipt.is_relative_to(WORK.resolve())and not world.exists()
    r=json.loads(receipt.read_bytes());assert r['bind']['source']==rev and r['mode']in('physical','cold')and (r['passed']or diagnostic) and r['clean']
    if not r['passed']:
        forensics=receipt.parent/'failed-independent-cold-anvil.json';f=json.loads(forensics.read_bytes())
        assert diagnostic and f['diagnosticOnly']and not f['passed']and f['nativeReceiptSHA']==receipt_sha and f['root']==r['root'] and f['actualSavedPieces']==r['pieceCount']
        assert f['exactFull']==len(r['footprint'])==f['expectedFootprint'] and f['checked']==r['witnessAudit']['expected']==r['witnessAudit']['observed'] and r['witnessAudit']['missing']==0
    orig=receipt.parent/'RecoveryBadlandsSynthetic';before=tree(orig);assert before==r['worldFiles']
    prefix=receipt.parent.name.rsplit('-',1)[0];assert prefix.endswith('fixed-seed') or prefix.split('-')[-1].isdigit();ar=receipt.parents[1]/(prefix+'-authored-world.json');art=json.loads(ar.read_bytes());desc=art['descriptor'];assert r['witnessSHA']==art['tsvSHA'] and r['digest']==desc['digest']
    ox,oy,oz=desc['origin'];rot=desc['rotation']
    src=WORK/('source-'+rev[:12])/'src/main/resources/data/riftstrata/badlands_production/integration.json';spec=json.loads(src.read_bytes());assert art['integrationSHA']==digest(src)and art['descriptor']['sourceCommit']==rev
    # Source artist's actual accessible lookout positions and sight lines. Open-sky
    # assertion below prevents vanilla first join from lifting the player onto a roof.
    aim=None
    if view in ("saloon-street","upper-walk"):
        feet,aim={"saloon-street":((96.5,35,151.5),(91.,44.,125.)),"upper-walk":((111.5,41,109.5),(133.,40.,105.))}[view]
        a,b,c=map(math.floor,feet)
    elif view=="market":
        support=spec['route_support_blocks']['west'][1]
        assert support==spec['route_support_blocks']['vault'][0] and support==spec['route_support_blocks']['ladder'][-1]
        a,b,c=support;b+=1
    else:a,b,c=map(math.floor,spec['approach_feet'])
    nx,nz,yaw={'NONE':(a,c,180.),'CLOCKWISE_90':(223-c,a,-90.),'CLOCKWISE_180':(223-a,223-c,0.),'COUNTERCLOCKWISE_90':(c,223-a,90.)}[rot]
    if aim:
        target_yaw=math.degrees(math.atan2(-(aim[0]-(a+.5)),aim[2]-(c+.5)))
        rot_yaw={"NONE":0,"CLOCKWISE_90":90,"CLOCKWISE_180":180,"COUNTERCLOCKWISE_90":-90}[rot]
        yaw=(target_yaw+rot_yaw+180)%360-180
    x,y,z=nx+ox,b+oy,nz+oz;ch=read_chunk(orig/'region',x//16,z//16);assert ch['Status']=='minecraft:full'
    sections={s['Y']:s.get('block_states')for s in ch['sections']}
    def state(h):
        v=sections.get(h//16);return palette(v,(h%16)*256+(z%16)*16+x%16,4)['Name']if v else'minecraft:air'
    airs={'minecraft:air','minecraft:void_air','minecraft:cave_air'};assert state(y-1)not in airs|{'minecraft:water','minecraft:lava'} and all(state(h)in airs for h in range(y,320)),('no clear actual player sky/feet/head',x,y,z)
    shutil.copytree(orig,world,ignore=shutil.ignore_patterns('session.lock'));assert tree(world)==before
    p=world/'level.dat';raw=gzip.decompress(p.read_bytes());old=nbt_lite(raw)['Data'];assert 'Player'not in old and not (world/'playerdata/29553319-af1c-3b7e-bdd8-36de7bfa00a1.dat').exists()
    patch={('Data','SpawnX'):(3,x),('Data','SpawnY'):(3,y),('Data','SpawnZ'):(3,z),('Data','SpawnAngle'):(5,yaw),('Data','GameRules','spawnRadius'):(8,'0')}
    if stagedTour:assert old['allowCommands']==0;patch[('Data','allowCommands')]=(1,1)
    new=edits(raw,patch);after=nbt_lite(new)['Data'];expect=dict(old,SpawnX=x,SpawnY=y,SpawnZ=z,SpawnAngle=yaw,GameRules={**old['GameRules'],'spawnRadius':'0'})
    if stagedTour:expect['allowCommands']=1
    assert after==expect;p.write_bytes(gzip.compress(new,mtime=0));snap=tree(world);assert {k for k in snap if snap[k]!=before[k]}=={'level.dat'}and tree(orig)==before
    return dict(source=rev,origin=desc['origin'],rotation=rot,enabledCommandsOnPrivateCopyOnly=stagedTour,originalSourceView=view,diagnosticOnly=bool(diagnostic),nativePhysicalPassed=bool(r['passed']),coldNativeReceipt=receipt_sha,nativeRoot=r['root'],expectedFeet=[x,y,z],expectedLocalLookAt=aim,yaw=yaw,actualSupport=state(y-1),clearSkyThroughY=319,changedCopyFiles=['level.dat'],unchangedOriginal=tree(orig)==before,scope='staged source-anchored view only; client default first join may override SpawnAngle. No general arrival or physical walking claim')
