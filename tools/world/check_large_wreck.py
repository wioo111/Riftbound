"""Independent static raw NBT source proof: shaped wreck, source hazards, rewards and real exits."""
import gzip,sys,collections,hashlib,subprocess,json
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
import large_wreck as g,abyss
from wild_dungeon_loot import parse_spans
from generate_crafts_archaeology import number
D=((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1));SAFE={'water','bubble_column','air','spruce_sign','ladder','chain','spruce_trapdoor','spruce_slab'};WET={'water','bubble_column'}
def add(a,b):return tuple(x+y for x,y in zip(a,b))
def flood(states,starts):
    dist={p:0 for p in starts};q=collections.deque(starts)
    while q:
      p=q.popleft()
      for d in D:
       t=add(p,d)
       if t not in dist and states.get(t) in SAFE:dist[t]=dist[p]+1;q.append(t)
    return dist

def read(path):
    raw=gzip.decompress(path if isinstance(path,bytes) else path.read_bytes());t=parse_spans(raw);palette=t['palette'][1]
    cells={};props={};bes={}
    for b in t['blocks'][1]:
      p=tuple(map(number,b['pos'][1]));s=palette[number(b['state'][1])];assert p not in cells
      cells[p]=s['Name'][1].split(':')[-1];props[p]={k:v[1] for k,v in s.get('Properties',(None,{}))[1].items()}
      if 'nbt' in b:bes[p]=b['nbt'][1]
    return t,cells,props,bes

if __name__=='__main__':
    path=abyss.ROOT/'structures/abyss/large_wreck_hull.nbt';t,cells,props,bes=read(path);size=tuple(map(number,t['size'][1]));assert size==(88,34,33)
    extent=tuple(max(p[i] for p in cells)-min(p[i] for p in cells)+1 for i in range(3));assert 60<=extent[0]<=100 and 25<=extent[2]<=40 and extent[1]>=28
    # Genuine tapered cross-section and meaningful segmented decks; long center width and narrow bow/keel.
    widths={x:len({z for a,y,z in cells if a==x and y==18}) for x in (3,8,15,25,49,74,82)}
    assert widths[3]<widths[15]<widths[25] and widths[82]<widths[49]
    assert g.keel(2)>g.keel(8)>g.keel(16)==0 and g.keel(85)>g.keel(80)>0
    for x in range(8,81,8):assert cells[x,g.keel(x),16]=='stripped_spruce_log' and (x,g.keel(x)-1,16) not in cells
    for x in (20,32,44,56,64):
      for z in (14,18):assert cells[x,0,z]=='stripped_spruce_log'
    assert all(len({p for p,s in cells.items() if p[1]==y and s in ('spruce_planks','dark_oak_planks')})>100 for y in g.DECKS)
    start=(38,14,31);assert cells[start]=='water';seen=flood(cells,[start]);assert len(seen)>20000
    stern=(76,9,g.Z-g.half(76,9));assert cells[stern]=='water' and stern in seen
    exterior={(38,27,32),(76,27,4)};assert all(cells[p]=='water' and p in seen for p in exterior)
    assert all(cells[38,y,32]=='water' and (38,y,32) in seen for y in range(14,28))
    assert all(cells[76,y,4]=='water' and (76,y,4) in seen for y in range(9,28))
    for x,y,z,name in g.REWARDS:
      p=(x,y,z);assert bes[p]['LootTable'][1]=='riftstrata:chests/abyss/'+name
      assert any(add(p,d) in seen for d in D),(p,'unreachable')
      assert cells[x,y-1,z] not in SAFE
    for p,s in cells.items():
      if s=='spruce_sign':assert cells.get((p[0],p[1]-1,p[2])) not in SAFE|{None},(p,'unsupported sign')
    for p in ((31,19,16),(40,19,16),(64,19,16),(73,19,16),(30,8,11)):assert props[p]['waterlogged']=='true'
    assert bes[(31,8,11)]['id'][1]=='minecraft:brushable_block' and bes[(31,8,11)]['LootTable'][1]=='riftstrata:archaeology/wreck'
    assert cells[31,7,11] not in SAFE
    entities=t['entities'][1];assert len(entities)==len(g.HERMITS)==6
    for e in entities:
      p=tuple(map(number,e['blockPos'][1]));assert p in g.HERMITS and p in seen and e['nbt'][1]['id'][1]=='riftstrata:wreck_hermit'
      assert cells[p]=='water' and cells[p[0],p[1]-1,p[2]] not in SAFE and cells[p[0],p[1]+1,p[2]]=='water'
    # All air cells must resist same-height lateral or downward water intrusion in the authored envelope.
    air={p for p,s in cells.items() if s=='air'};assert len(air)>700
    for p in air:
      for d in (D[0],D[1],D[2],D[4],D[5]):assert cells.get(add(p,d)) not in WET|{None},(p,d,cells.get(add(p,d)))
    for x,z,floor,roof in g.REFUGES:assert (x,floor+2,z) in air and (x,floor+2,z) in seen
    assert (70,23,18) in air or (72,24,19) in air
    for x in g.RETURN_X:
      for lane,base,drag in ((x,'magma_block','true'),(x+2,'soul_sand','false')):
       assert cells[lane,3,16]==base and cells[lane,2,16] not in SAFE
       for y in range(4,27):assert cells[lane,y,16]=='bubble_column' and props[lane,y,16]['drag']==drag and (lane,y,16) in seen
       assert cells[x+1,4,16]=='water' and cells[lane,27,16]=='water' and (lane,27,16) in seen
    # Exact breath graph. Distances count source moves, not in-game seconds. Native first play remains required.
    exits={(x,27,16) for a in g.RETURN_X for x in (a,a+2)}|exterior;dist=flood(cells,air|exits)
    key_dist={tuple(p[:3]):min(dist.get(add(p[:3],d),10**6) for d in D) for p in g.REWARDS};assert max(key_dist.values())<=32 and dist[start]<=32 and dist[stern]<=35
    # Four independent signed world-height continuations: never overwrite the original hull.
    groups=[(range(35,40),range(14,19)),(range(68,73),range(14,19)),(range(37,40),range(31,33)),(range(76,78),range(3,6))]
    profiles=[(27,27,27,27),(27,41,59,29),(192,28,27,35),(383,383,383,383)]
    for levels in profiles:
      extension=set()
      for (xs,zs),top in zip(groups,levels):
       lane={(x,y,z) for x in xs for z in zs for y in range(28,top+1)}
       assert not (lane&cells.keys()) and not (lane&extension)
       assert len(lane)==len(xs)*len(zs)*(top-27)
       extension|=lane
      assert all(28<=p[1]<=max(levels) for p in extension)
      assert len(extension)==sum(len(xs)*len(zs)*(top-27) for (xs,zs),top in zip(groups,levels))
    assert not any((x,y,z) in cells for xs,zs in groups for x in xs for z in zs for y in range(28,34))
    # Native logical whole-hull reference safety, all signed rotations and allowed local translation profiles.
    count=0
    for root in ((0,0),(-456,486),(93,-112)):
      for r in range(4):
       rot=lambda x,z:((x,z),(-z,x),(-x,-z),(z,-x))[r]
       for dx,dz in [(0,0)]+[(k*a,k*b) for k in (16,32) for a,b in ((1,0),(-1,0),(0,1),(0,-1),(1,1),(-1,1),(1,-1),(-1,-1))]:
        ox,oz=rot(43,16)
        for x,z in ((0,0),(87,0),(0,32),(87,32)):
         u,v=rot(x,z);wx=root[0]*16+8+dx+u-ox;wz=root[1]*16+8+dz+v-oz
         assert abs(wx//16-root[0])<=5 and abs(wz//16-root[1])<=5
        count+=1
    # Independent exact historical source comparison, not the generator's component logic.
    rev='2c97cb99d52d1a1d086b406561fcece8f30da587d3b162c7066a69cfdbfa471f';asset='src/main/resources/data/riftstrata/structures/abyss/large_wreck_hull.nbt'
    oldtag,old,oldprops,oldbes=read(subprocess.check_output(['git','show',rev+':'+asset]));assert old.keys()<=cells.keys()
    def norm(n):
      if isinstance(n,dict):return {k:norm(v) for k,v in n.items()}
      if isinstance(n,list):return [norm(v) for v in n]
      if isinstance(n,tuple):return (n[0],norm(n[1]))
      return n
    assert norm(oldbes)==norm(bes) and norm(oldtag['entities'])==norm(t['entities'])
    inserted=set(cells)-set(old);changed={p for p in old if old[p]!=cells[p] or oldprops[p]!=props[p]}
    assert len(inserted)==73 and changed=={(x,h,z) for x,y in ((8,21),(10,20)) for z in (15,17) for h in range(19,y)}
    assert all(old[p]=='water' and cells[p]=='stripped_spruce_log' for p in changed)
    def solids(s):return {p for p,v in s.items() if v not in ('water','air','bubble_column')}
    def connected(sol,starts):
      seen=set(starts);q=collections.deque(starts)
      while q:
       p=q.popleft()
       for d in D:
        u=add(p,d)
        if u in sol and u not in seen:seen.add(u);q.append(u)
      return seen
    prevsol=solids(old);rem=set(prevsol);groups=[]
    while rem:
      a=connected(prevsol,[min(rem)]);groups.append(a);rem-=a
    groups.sort(key=lambda q:-len(q));root=connected(solids(cells),[min(groups[0])]);assert len(groups[0])==11234
    bands=[c for c in groups[1:] if len(c)>=19 and all(old[p] in ('stripped_spruce_log','dark_oak_planks','spruce_planks') for p in c)]
    assert len(bands)==11 and all(c<=root for c in bands) and inserted|changed<=root
    assert all((x,y,z) in root for x,y in ((8,21),(9,21),(10,20),(11,20)) for z in (15,16,17)) and (51,27,21) in root
    # Actual existing registry and recipe relationships; no free Boss reward or old pool removal.
    for key,items in {'cargo':{'riftstrata:rusted_iron_parts','riftstrata:scrap_copper_parts'},'hidden':{'riftstrata:glowberry_jam','riftstrata:crab_chowder'}}.items():
      rel=f'loot_tables/chests/abyss/large_wreck_{key}.json';prior=json.loads(subprocess.check_output(['git','show',rev+':src/main/resources/data/riftstrata/'+rel]));current=json.loads((abyss.ROOT/rel).read_bytes());assert current['pools'][:len(prior['pools'])]==prior['pools'];assert {e['name'] for v in current['pools'][len(prior['pools']):] for e in v['entries']}==items
    recipes=abyss.ROOT/'recipes/crafts_1';assert json.loads((recipes/'blast_54.json').read_bytes())['ingredient']['item']=='riftstrata:rusted_iron_parts';assert json.loads((recipes/'blast_55.json').read_bytes())['ingredient']['item']=='riftstrata:scrap_copper_parts'
    print('hull roots',len(root),'11 shell bands',sum(map(len,bands)),'new braces',len(inserted),'stair stringer wet substitutions',len(changed),'exact old BEs and entities',len(bes),len(entities),'existing salvage + vision + recovery')
    print('raw source SHA',hashlib.sha256(path.read_bytes()).hexdigest(),'typed rows',len(cells),'actual occupied extent',extent,'cross section widths',widths,'connected wet/air',len(seen),'air sealed rows',len(air),'loot',len(g.REWARDS),'original native births',len(entities),'key oxygen moves',key_dist,'breach',dist[start],'stern',dist[stern],'native bound cases',count,'all max breath moves',max(dist.values()))
