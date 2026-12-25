"""Recovery sea-city source: stock roots are immutable; new districts have explicit wet ports."""
import gzip,sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
import abyss
from wild_dungeon_loot import parse_spans
from generate_crafts_archaeology import replace,put_state,number
R=abyss.ROOT/'structures/abyss'
W='water'; P='prismarine_bricks'; D='dark_prismarine'; L='sea_lantern'; S='shroomlight'
PORTS=((5,5),(19,5),(5,19),(19,19))
NAMES=('archive','market','foundry','ossuary','relay')
def build(size):
    abyss.SIZE=size
    return abyss.Build(localized_signs=True)
def write(b,name): b.write('district/'+name)
def bell(b,x,z,kind):
    for xx in range(x-3,x+4):
      for zz in range(z-3,z+4):
       for y in range(2,8):
        edge=abs(xx-x)==3 or abs(zz-z)==3
        m=P if edge or y in (2,7) else W if y==3 else 'air'
        if edge and y in (4,5) and (xx==x or zz==z):m='glass'
        b.put(xx,y,zz,m)
    for xx in range(x-1,x+2):
      for zz in range(z-1,z+2): b.put(xx,2,zz,W)
    for xx in range(x-2,x+3):b.put(xx,3,z+2,D)
    b.chest(x,4,z+2,kind)
    b.put(x-2,4,z+2,L);b.put(x+2,4,z+2,S)
def body(i):
    b=build((25,27,25)); name=NAMES[i]
    for x in range(25):
      for z in range(25):
        main=abs(x-12)<=2 or abs(z-12)<=2
        spoke=any((abs(x-a)<=2 and min(c,12)<=z<=max(c,12)) or (abs(z-c)<=2 and min(a,12)<=x<=max(a,12)) for a,c in PORTS)
        if main or spoke:
          b.put(x,0,z,D);b.put(x,1,z,P if (x+z)%5 else L)
          b.fill(x,x,2,6,z,z,W)
    for a,c in PORTS:
      for x in range(a-2,a+3):
       for z in range(c-2,c+3):
        for y in range(2,11):
         rim=max(abs(x-a),abs(z-c))==2
         b.put(x,y,z,P if (rim and y>=6) or ((x,z)==(a,c) and y==10) else W)
    if i==0:
      for x in range(7,18):
       for z in (21,22,23):
        if abs(x-12)<=2:continue
        b.put(x,1,z,D)
        for y in range(2,5+int(z==23)):b.put(x,y,z,'bookshelf' if y%2 else P)
      for x in (7,17):
       for y in range(2,9):b.put(x,y,21,D)
      for x in range(7,18):b.put(x,8,21,P if x%2 else L)
    elif i==1:
      for x in (2,22):
       for z in (9,15):
        for y in range(2,7):b.put(x,y,z,'stripped_dark_oak_log',axis='y')
      for x in (1,2,3,21,22,23):
       for z in (8,9,15,16):b.put(x,7,z,'dark_oak_planks' if x%2 else D)
      for x,z in ((2,10),(22,14)):b.put(x,3,z,L)
    elif i==2:
      for x,z,h in ((2,9,12),(3,15,8),(21,9,10),(22,15,14)):
       for y in range(1,h):b.put(x,y,z,'polished_basalt',axis='y')
       b.put(x,h,z,L);b.put(x,1,z+1,'blackstone')
      for z in (8,16):
       for x in range(7,18):
        if abs(x-12)>2:b.put(x,7,z,'polished_blackstone_bricks')
    elif i==3:
      for z in (8,16):
       for x in (7,9,15,17):
        h=5 if x in (7,17) else 9
        for y in range(2,h):b.put(x,y,z,'bone_block',axis='y')
       for x in range(9,16):b.put(x,9,z,'bone_block',axis='x')
      for x,z in ((2,9),(22,15)):b.put(x,2,z,'chiseled_stone_bricks');b.put(x,3,z,L)
    else:
      for x in range(7,18):
       for z in range(7,18):
        if max(abs(x-12),abs(z-12))==5 and abs(x-12)>2 and abs(z-12)>2:
         b.put(x,8,z,P if (x+z)%2 else L)
      for x,z in ((7,7),(17,7),(7,17),(17,17)):
       for y in range(2,8):b.put(x,y,z,D)
    for x,z,kind in ((5,12,'supply'),(19,12,'wreck' if i in (0,3) else 'thermal' if i==2 else 'city_v013')):
      bell(b,x,z,kind)
      for xx in range(x-1,x+2):
       for zz in range(z-1,z+2):b.put(xx,1,zz,W)
      for xx in (x-3,x+3):
       for yy in (2,3):
        for zz in range(z-1,z+2):b.put(xx,yy,zz,W)
    # Every lower mouth has exact wet clearance; the root tower only on the first body.
    if i==0:
      for x in range(10,15):
       for z in range(0,5):
        for y in range(2,27):
         wall=x in (10,14) or z in (0,4)
         if z==0 and 24<=y<=26 and 11<=x<=13:wall=False
         if z in (0,4) and 2<=y<=4 and 11<=x<=13:wall=False
         b.put(x,y,z,P if wall else W)
    # Retained authored bed and navigable volume follow each district's distinct profile.
    # Never replace a prior route, facade, source chest, refuge or upward port.
    for x in range(25):
      for z in range(25):
       dx,dz=abs(x-12),abs(z-12)
       if i==0: inside=dx<=11 and dz<=11 and dx+dz<=19; ceiling=16-((dx+dz)//6)
       elif i==1:inside=dx*dx+dz*dz<=145 or dz<=4;ceiling=13+int(dx>=7)*4
       elif i==2:inside=dx<=10 and dz<=12 and dx+dz<=20;ceiling=18+int(dx>6)*4
       elif i==3:inside=dx+dz<=18;ceiling=21-max(dx,dz)//2
       else:inside=dx*dx+dz*dz<=145;ceiling=20-(dx*dx+dz*dz)//25
       if not inside:continue
       # Actual masonry terrace beneath the specific authored volume. No foundation blanket outside it.
       if (x,0,z) not in b.blocks:b.put(x,0,z,D)
       if (x,1,z) not in b.blocks:b.put(x,1,z,P if (x+2*z)%6 else L)
       # The 20 shaft cells have their own independent typed ownership above y10.
       for y in range(2,ceiling+1):
        if y>=11 and any(max(abs(x-a),abs(z-c))<=2 for a,c in PORTS):continue
        if (x,y,z) not in b.blocks:b.put(x,y,z,W)
    if i==0:
      # Additional separate archive salvage in the outer reading terrace (not a refuge or path cell).
      b.put(8,1,21,D);b.put(8,2,21,'barrel',abyss.tagmap({'id':abyss.strtag('minecraft:barrel'),'LootTable':abyss.strtag('riftstrata:chests/abyss/wreck')}),facing='up',open='false')
    return b

def shaft(up):
    b=build((5,27,5));mat=S if up else L
    for y in range(27):
      for x in range(5):
       for z in range(5):
        rim=max(abs(x-2),abs(z-2))==2
        if y>=25:m=W if not rim else mat if (x,z) in ((0,2),(4,2)) else P
        elif rim:m=W if y in (0,1,2) and (x==2 or z==2) else mat if y%7==0 else P
        elif (x,z)==(2,2):m=('soul_sand' if up else 'magma_block') if y==0 else 'bubble_column'
        else:m=W
        b.put(x,y,z,m,**({'drag':'false' if up else 'true'} if m=='bubble_column' else {}))
    return b

def gallery():
    b=build((5,5,25))
    for z in range(25):
      for x in range(5):
       for y in range(5):
        m=D if y==0 else (L if z%6==0 and x in (0,4) else P) if y==4 or x in (0,4) else W
        b.put(x,y,z,m)
    return b

def turn(faces):
    b=build((5,5,5))
    for x in range(5):
      for z in range(5):
       for y in range(5):
        edge=x in (0,4) or z in (0,4)
        mouth=1<=z<=3 and ((x==0 and 'w' in faces) or (x==4 and 'e' in faces)) or 1<=x<=3 and ((z==0 and 'n' in faces) or (z==4 and 's' in faces))
        b.put(x,y,z,D if y==0 else L if y==4 and (x,z)==(2,2) else P if y==4 or edge and not mouth else W)
    return b

def palace_return():
    b=build((5,5,9))
    for z in range(9):
      for x in range(5):
       for y in range(5):
        if y==0:m=('magma_block' if x==1 else 'soul_sand') if z==1 and x in (1,3) else D
        elif x in (0,4) or y==4 and z>2:m=P if y!=4 or x not in (0,4) else L
        elif z==1 and x in (1,3):m='bubble_column'
        else:m=W
        b.put(x,y,z,m,**({'drag':'true' if x==1 else 'false'} if m=='bubble_column' else {}))
    return b

def marker():
    b=build((1,4,1));b.put(0,0,0,D);b.put(0,1,0,P);b.put(0,2,0,'chiseled_stone_bricks');b.put(0,3,0,S);return b

def root_alias(root_id):
    raw=gzip.decompress((R/(root_id+'.nbt')).read_bytes());t=parse_spans(raw)
    pal=t['palette'][1];rows=t['blocks'][1]
    occupied={tuple(map(number,b['pos'][1])):b for b in rows}
    def key(p):return p['Name'][1],tuple(sorted((k,v[1]) for k,v in p.get('Properties',(None,{}))[1].items()))
    keys=[key(p) for p in pal];extra=[];added=[];changes=[];changed=set()
    path={(x,y,z):abyss.state(W) for x in range(14,17) for y in range(36,39) for z in range(14,29)}
    path.update({(x,y,z):abyss.state(W) for x in range(3,17) for y in (36,37) for z in (13,14,15)})
    # Restored local paired down/up source lane at historical old root (14/16,z21).
    # Only explicit original natural rock at the three-high lower crossover is converted.
    cut={(x,y,z) for x,z in ((16,20),(16,19),(14,19),(14,20)) for y in range(17,20)}
    for q in cut:path[q]=abyss.state(W)
    for x in (14,16):
      path[x,15,21]=abyss.state(D)
      path[x,16,21]=abyss.state('soul_sand' if x==14 else 'magma_block')
      for y in range(17,26):path[x,y,21]=abyss.state('bubble_column',drag='false' if x==14 else 'true')
      for z in (21,22,23):
       for y in (26,27):path[x,y,z]=abyss.state(W)
    for x in (13,17):
      path[x,25,22]=abyss.state(S if x==13 else L)
    for q,k in sorted(path.items()):
        if k not in keys:
          keys.append(k);n,props=k;entry={'Name':abyss.strtag(n)}
          if props:entry['Properties']=abyss.tagmap({a:abyss.strtag(b) for a,b in props})
          extra.append(abyss.payload(10,entry))
        if q in occupied:
          old=occupied[q];prior=keys[number(old['state'][1])][0]
          assert q in cut and 'nbt' not in old and prior in {'minecraft:tuff','minecraft:cobbled_deepslate','minecraft:deepslate_tiles'},(root_id,q,prior)
          end=old['state'][3];changes.append((end-4,end,number_to_bytes(keys.index(k))));changed.add(q)
        else:added.append(abyss.payload(10,{'pos':abyss.seq(3,*q),'state':abyss.integer(keys.index(k))}))
    assert changed==cut,(root_id,changed^cut)
    for field,count,values in (('palette',len(pal),extra),('blocks',len(rows),added)):
      at,new=put_state(raw,field,count+len(values));changes.extend(((at,at+4,new),(t[field][3],t[field][3],b''.join(values))))
    out=replace(raw,changes);q=parse_spans(out)
    assert len(q['blocks'][1])==len(rows)+len(added) and q['size'][1]==t['size'][1]
    def span(d,n):return d[min(v[2] for v in n.values()):max(v[3] for v in n.values())+1]
    for field in ('palette','blocks','entities'):
      for a,b in zip(t[field][1],q[field][1]):
       if field=='blocks' and tuple(map(number,a['pos'][1])) in changed:continue
       assert span(raw,a)==span(out,b)
    (R/(root_id+'_route.nbt')).write_bytes(gzip.compress(out,compresslevel=9,mtime=0))
    print(root_id,'original rows kept',len(rows)-len(changed),'exact crossover rock cuts',len(changed),'new rows',len(added))
def number_to_bytes(i):return i.to_bytes(4,'big',signed=True)
if __name__=='__main__':
    for i in range(5):
      b=body(i); write(b,'body_'+NAMES[i])
    for up in (True,False):write(shaft(up),'shaft_up' if up else 'shaft_down')
    write(gallery(),'gallery')
    for f in ('ws','wn','sw','se','es','en','ne','nw'):write(turn(f),'turn_'+f)
    write(marker(),'marker');write(palace_return(),'palace_return')
    for k in ('trench_living','thermal_living','trench_living_wreck_pocket'):root_alias(k)
    abyss.SIZE=(31,53,29)
