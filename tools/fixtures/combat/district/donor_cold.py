"""Strict independent, read-only marine source → saved Anvil oracle. Consumes the *official production JAR*."""
from collections import Counter
from pathlib import Path
import gzip, hashlib, json, sys, zipfile
import cold
from cold import need
import full_layout
sys.path.insert(0,str(cold.ROOT/'tools/fixtures/far_rift_life'))
from collect_saved_population import read_chunk,palette
FIXED=7105814753089342048;ROOT=(-456,486);RID='riftstrata:abyss_trench'
FEET=[(x,y,z) for x,y in ((3,28),(7,24),(11,20),(15,16),(19,12),(23,8))for z in(8,20)]+[(27,4,14),(14,15,21),(16,15,21)]
LIQ={'water','lava','bubble_column','seagrass','tall_seagrass','kelp','kelp_plant'};WET=LIQ-{'lava'}
BED=set('stone granite diorite andesite cobblestone deepslate tuff dirt coarse_dirt rooted_dirt grass_block podzol mycelium clay sandstone red_sandstone calcite smooth_basalt basalt magma_block obsidian dripstone_block sculk infested_stone infested_deepslate ice packed_ice blue_ice snow_block moss_block mud terracotta bedrock'.split())|{p+'terracotta' for p in ('white_','orange_','magenta_','light_blue_','yellow_','lime_','pink_','gray_','light_gray_','cyan_','purple_','blue_','brown_','green_','red_','black_')}|{p+n+'_ore' for p in ('','deepslate_')for n in ('coal','iron','copper','gold','redstone','lapis','diamond','emerald')}
# Neighbour joins, for exactly these nonmoving source materials; report every differing key.
JOINS={'dark_oak_fence':{'west','north','east','south'},'prismarine_wall':{'west','north','east','south','up'},'redstone_wire':{'west','north','east','south'}}
def text_value(s):
    a=json.loads(s)
    return a if isinstance(a,str) else a.get('text') if isinstance(a,dict) and set(a)=={'text'} else a

def block_equal(want,got):
    name=want['Name'].removeprefix('minecraft:');other=got['Name'].removeprefix('minecraft:');p=want.get('Properties',{});q=got.get('Properties',{})
    if name=='water':return (other in WET and q.get('level','0')=='0'), ('wet-equivalent:'+other if other!=name else '')
    if name!=other:return False,''
    if name=='bubble_column' and p.get('drag','true')!=q.get('drag','true'):return False,''
    different={k for k,v in p.items()if q.get(k)!=v}
    return different<=JOINS.get(name,set()),','.join(sorted(different))

def be_equal(want,got):
    if not got or not want.get('id') or got.get('id')!=want.get('id'):return False
    for k,v in want.items():
        if k in ('front_text','back_text'):
            real=got.get(k,{})
            if real.get('color','black')!=v.get('color','black') or bool(real.get('has_glowing_text',False))!=bool(v.get('has_glowing_text',False)):return False
            for msg in ('messages','filtered_messages'):
                if msg in v and list(map(text_value,v[msg]))!=list(map(text_value,real.get(msg,[]))):return False
        elif k not in ('x','y','z') and got.get(k,False if k=='is_waxed' else None)!=v:return False
    return True

def transformed(piece,point):
    x,y,z=point;r=piece['rotation'];need(r in ('NONE','COUNTERCLOCKWISE_90'),'unsupported marine rotation '+r)
    return (piece['PosX']+(x if r=='NONE' else z),piece['PosY']+y,piece['PosZ']+(z if r=='NONE' else -x))

def require_roster(pieces):
    root=pieces[0];u=root['MarineAsset'].split(':')[1];need(u in ('abyss/trench_living_route','abyss/thermal_living_route','abyss/trench_living_wreck_pocket_route'),'stock route variants only')
    cx,cy,cz=root['PosX']+15,root['PosY'],root['PosZ']+14;need((cx,cz)==(ROOT[0]*16+8,ROOT[1]*16+8),'root not centered in native origin')
    actual=[(p['MarineRole'],p['MarineAsset'].split(':')[1],p['rotation'],p['PosX']-cx,p['PosY']-cy,p['PosZ']-cz)for p in pieces]
    for sign in (-1,1):
        if actual==full_layout.expected(u,sign):return sign
        exp=[('ROOT',u,'NONE',-15,0,-14)];cs=[(0,27),(40*sign,67),(80*sign,27),(40*sign,-13),(80*sign,-53)];ks=[(40*sign,27),(80*sign,67),(80*sign,-13),(40*sign,-53)]
        def add(role,name,x,y,z,rot='NONE'):exp.append((role,'abyss/district/'+name,rot,x,y,z))
        for (x,z),name in zip(cs,('archive','market','foundry','ossuary','relay')):
            add('BODY','body_'+name,x-12,12,z-12)
            for dx,dz in ((5,5),(19,5),(5,19),(19,19)):add('SHAFT','shaft_'+('up'if dx==5 else 'down'),x-14+dx,23,z-14+dz)
        for c,n,k in zip(cs,cs[1:],ks):
            def face(p):return ('w'if p[0]<k[0]else'e')if p[0]!=k[0]else('n'if p[1]<k[1]else's')
            add('TURN','turn_'+face(c)+face(n),k[0]-2,13,k[1]-2)
            for x,z in (c,n):
                if x==k[0]:
                    lo=min(z+(13 if z<k[1]else -13),k[1]+(-3 if z<k[1]else 3));add('GALLERY','gallery',x-2,13,lo)
                    for i in (5,12,19):add('MARKER','marker',x+4,13,lo+i)
                else:
                    need(z==k[1],'nonstraight routing');lo=min(x+(13 if x<k[0]else -13),k[0]+(-3 if x<k[0]else 3));add('GALLERY','gallery',lo,13,z+2,'COUNTERCLOCKWISE_90')
                    for i in (5,12,19):add('MARKER','marker',lo+i,13,z+4)
        if actual==exp:return sign
    raise ValueError('serialized start diverges from both 62-part native layouts')

def exact_geometry(jar,pieces):
    out={};feet=set();hist=Counter();asset_hashes={};tables={};bbs=[];require_roster(pieces);full=pieces[1]['MarineAsset'].endswith('_full')
    for piece in pieces:
        role=piece['MarineRole'];asset=piece['MarineAsset'];need(asset.startswith('riftstrata:abyss/'),'foreign template')
        k=asset.split(':',1)[1]
        if k not in tables:
            raw=jar.read('data/riftstrata/structures/'+k+'.nbt');asset_hashes[k]=hashlib.sha256(raw).hexdigest();tables[k]=cold.nbt_lite(gzip.decompress(raw))
        t=tables[k];d=t['size'];p0=transformed(piece,(0,0,0));p1=transformed(piece,tuple(i-1 for i in d));a=[min(i,j)for i,j in zip(p0,p1)];b=[max(i,j)for i,j in zip(p0,p1)];top=piece['MarineUpper'];need((a[1]+48<=top<=a[1]+383 if role=='ROOT' else top==b[1]) and piece['BB']==a+[b[0],max(top,b[1]),b[2]],('typed bounds',asset));bbs.append(piece['BB'])
        for row in t['blocks']:
            pos=row['pos'];q=transformed(piece,pos);s=t['palette'][row['state']];need(q not in out,('source cells overlap',asset,q))
            if piece['rotation']!='NONE':need(role=='GALLERY' and not s.get('Properties'),('rotated directional source requires new independent mapping',s))
            out[q]=(s,row.get('nbt'));hist[role]+=1
            name=s['Name'].split(':')[-1]
            if role not in ('ROOT','SHAFT') and pos[1]==0 and name not in LIQ|{'air','void_air','cave_air'} and s.get('Properties',{}).get('waterlogged','false')!='true':feet.add((q,'dark_prismarine'))
        if role=='ROOT':
            for v in FEET:feet.add((transformed(piece,v),'cobbled_deepslate'))
            for y in range(49,top-piece['PosY']+1):
                for x in range(3,6):
                    for z in range(7,10):
                        q=transformed(piece,(x,y,z));need(q not in out,('root extension overlaps source',q));out[q]=({'Name':'minecraft:water'},None);hist['EXTRA']+=1
    need(hist['BODY']>(75000 if full else 40000) and hist['ROOT']>8000 and hist['SHAFT']==20*675 and hist['TURN']==4*(343 if full else 125) and hist['MARKER']==24*(8 if full else 4) and len(feet)>150,'insufficient authored source')
    if full:need(hist['GALLERY']==49*sum(int(p['MarineAsset'].rsplit('_',1)[1])for p in pieces if p['MarineRole']=='GALLERY') and sum(hist.values())>=121000,'full city galleries / footprint')
    else:need(hist['GALLERY']==8*625,'legacy compact galleries')
    footprint={(cx,cz) for x,y,z,X,Y,Z in bbs for cx in range(x//16,X//16+1)for cz in range(z//16,Z//16+1)}
    if full:need(max(q[0]for q in out)-min(q[0]for q in out)+1>=180 and max(q[2]for q in out)-min(q[2]for q in out)+1>=180 and len(footprint)>=78,'full actual footprint not covered')
    return out,feet,hist,asset_hashes,footprint

def audit(world,jarpath,warm):
    need(warm['seed']==FIXED and warm['startPieces']==62,'unexpected donor');raw=read_chunk(world/'region',*ROOT);need(raw is not None,'no natural fixed root');cold.start_ref(world,FIXED,ROOT)
    st=raw['structures']['starts'][RID];need(warm['origin']==[st['Children'][0][k]for k in ('PosX','PosY','PosZ')],'source moved')
    layout='full' if st['Children'][1]['MarineAsset'].endswith('_full')else'compact';need(warm['layout']==layout,'native layout differs from requested proof')
    with zipfile.ZipFile(jarpath) as jar:authored,feet,hist,assets,foot=exact_geometry(jar,st['Children'])
    need(foot==set(map(tuple,warm['footprint'])) and warm['checked']==len(foot)==len(warm['footprint']),'incomplete observer footprint')
    packed=(ROOT[0]&0xffffffff)|((ROOT[1]&0xffffffff)<<32);chunks={};bes={};errors=[];diffs=Counter();nbe=0;support=0;beds=Counter()
    for q in foot:
        c=read_chunk(world/'region',*q);need(c and c['DataVersion']==3465 and c['Status']=='minecraft:full' and (c['xPos'],c['zPos'])==q,('current FULL',q))
        need(q==ROOT or packed in (i&((1<<64)-1) for i in c['structures']['References'].get(RID,[])),('foreign/absent reference',q));chunks[q]={s['Y']:s.get('block_states') for s in c['sections']}
        for be in c['block_entities']:
            xyz=tuple(be[k]for k in ('x','y','z'));need(xyz not in bes,('duplicate block entity',xyz));bes[xyz]=be
    def state(p):
        x,y,z=p;s=chunks[x//16,z//16].get(y//16);need(s is not None,('no saved exact section',p));return palette(s,(y&15)*256+(z&15)*16+(x&15),4)
    for q,(src,be) in authored.items():
        got=state(q);ok,why=block_equal(src,got)
        if not ok:
            diffs['unexpected state']+=1
            if len(errors)<100:errors.append(('state',q,src,got))
        elif why:diffs[why]+=1
        if be:
            nbe+=1
            if not be_equal(be,bes.get(q)):
                diffs['wrong block entity']+=1
                if len(errors)<100:errors.append(('block entity',q,be,bes.get(q)))
    for (x,start,z),fill in feet:
        for y in range(start-1,-65,-1):
            q=(x,y,z);s=state(q);name=s['Name'].removeprefix('minecraft:')
            if name==fill and not s.get('Properties'):support+=1;continue
            if name in BED and s.get('Properties',{}).get('waterlogged','false')=='false' and q not in bes:beds[name]+=1;break
            diffs['unexpected foundation']+=1
            if len(errors)<100:errors.append(('foundation',q,fill,s))
            break
        else:diffs['unrooted']+=1;errors.append(('unrooted',(x,start,z)))
    roster=cold.immutable_snap(world,FIXED,ROOT)
    return dict(layout=layout,passed=not errors and len(roster)==15 and len(feet)==sum(beds.values()),fixedRoot=list(ROOT),seed=FIXED,full=len(foot),authoredOrExtendedChecks=len(authored),typedBlockEntityChecks=nbe,sourceRowsByRole=dict(hist),foundations=len(feet),shaftFillChecks=support,bedContacts=dict(beds),legalOrInvalidChanges=dict(diffs),residents=len(roster),errors=errors,assets=assets)
