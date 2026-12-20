"""Deterministic original Wyrm geometry, UV materials, emissive masks and item sprites."""
from pathlib import Path
from PIL import Image, ImageDraw
import json, random

ROOT=Path(__file__).resolve().parents[2]
ASSETS=ROOT/'src/main/resources/assets/riftstrata'
DATA=ROOT/'src/main/resources/data/riftstrata'
N=512
rng=random.Random(9481)
tiles={}
bones={}
atlases=[Image.new('RGBA',(N,N),(14,23,34,255)) for _ in range(2)]
masks=[Image.new('RGBA',(N,N),(0,0,0,0)) for _ in range(2)]
u=v=row=0
palette={
 'hide':((25,38,55),(32,37,57)), 'plate':((39,56,72),(57,48,69)),
 'inner':((19,25,41),(32,24,45)), 'edge':((63,93,111),(101,73,85)),
 'membrane':((24,73,97),(53,45,84)), 'claw':((111,145,146),(165,111,102)),
 'signal':((56,189,222),(237,118,42)), 'iris':((174,240,250),(255,202,105)),
 'gill':((34,122,151),(156,61,92)), 'mark':((155,94,51),(209,67,48))
}
lights={'signal','iris','gill'}

def write(base,path,data):
 out=base/path
 out.parent.mkdir(parents=True,exist_ok=True)
 out.write_text(json.dumps(data,indent=2,ensure_ascii=False)+'\n',encoding='utf-8',newline='\n')

def uv(dims,material):
 global u,v,row
 key=(tuple(dims),material)
 if key in tiles:return tiles[key]
 w,h,d=dims
 width,height=2*(w+d),h+d
 if u+width+1>=N:u,v,row=0,v+row+2,0
 assert v+height+1<N,('UV atlas overflow',key,u,v,width,height)
 start=[u,v];tiles[key]=start
 for fx,fy,a,b,shade in [(d,0,w,d,15),(d+w,0,w,d,-13),(0,d,d,h,-6),
  (d,d,w,h,3),(d+w,d,d,h,-9),(2*d+w,d,w,h,0)]:
  for j in range(b):
   for i in range(a):
    # Plate strata follow a local brick pattern; pigment and edge scratches are original.
    jitter=rng.randint(-6,5)+shade+((i//3*5+j//4*3)%12)-6
    if i in (0,a-1) or j==0:jitter+=12
    if j==b-1:jitter-=5
    if material=='membrane':jitter+=10 if (i+(j//2))%5==0 else -6
    if material in lights:jitter+=10 if (i+j)%4==0 else 0
    for idx in range(2):
     color=tuple(min(255,max(0,c+jitter)) for c in palette[material][idx])+(255,)
     pos=(u+fx+i,v+fy+j)
     atlases[idx].putpixel(pos,color)
     if material in lights:
      if material!='gill' or (j+i)%4<3:masks[idx].putpixel(pos,color)
 row=max(row,height);u+=width+2
 return start

def bone(name,pivot,parent=None):
 cfg=dict(name=name,pivot=pivot,cubes=[])
 if parent is not None:cfg['parent']=parent
 bones[name]=cfg

def box(name,at,dims,material,rotation=None):
 box=dict(origin=[x-s/2 for x,s in zip(at,dims)],size=dims,uv=uv(dims,material))
 if rotation is not None:box.update(pivot=at,rotation=rotation)
 bones[name]['cubes'].append(box)

bone('heading',[0,0,0])
bone('skull',[0,0,0],'heading')
box('skull',[0,1,3],[26,17,25],'hide')
box('skull',[0,6,7],[23,11,24],'plate',[-9,0,0])
box('skull',[0,1,20],[16,10,12],'plate',[-10,0,0])
box('skull',[0,-1,25],[12,7,5],'edge')
box('skull',[0,9,-1],[10,7,10],'mark',[-21,0,0])
box('skull',[0,12,-5],[5,8,10],'edge',[-28,0,0])
box('skull',[0,12,4],[4,3,10],'signal')
box('skull',[0,-4,16],[13,4,12],'inner')
bone('jaw',[0,-5,2],'skull')
box('jaw',[0,-8,12],[19,6,21],'plate')
box('jaw',[0,-6,23],[16,3,6],'edge')

for side,s in [('port',1),('starboard',-1)]:
 for i in range(4):
  box('jaw',[s*(6.8+i*.26),-4,11+i*3.7],[2,4,2],'claw',[0,0,s*9])
  box('skull',[s*(7.5+i*.52),-4,10+i*3.8],[2,4,2],'claw',[0,0,-s*9])
 box('skull',[s*11,3,12],[5,6,11],'inner',[0,-s*18,-s*4])
 box('skull',[s*12.8,3,14],[2,4,8],'gill',[0,-s*18,0])
 box('skull',[s*14.2,3.7,16],[2,3,4],'iris',[0,-s*19,0])
 for i in range(3):
  box('skull',[s*(13.0+i*.22),-.5-i*1.7,3-i*2],[2,2,7],'signal',[0,s*12,s*13])
 bone('ruff_'+side,[s*11,3,-7],'skull')
 box('ruff_'+side,[s*16,5,-9],[12,4,9],'plate',[0,s*31,s*29])
 box('ruff_'+side,[s*21,7,-15],[13,2,8],'membrane',[0,s*31,s*34])
 box('ruff_'+side,[s*25,8,-17],[8,2,3],'signal',[0,s*35,s*39])
 box('ruff_'+side,[s*19,2,-16],[12,2,7],'claw',[0,s*55,s*8])
 box('ruff_'+side,[s*19,-4,-13],[10,3,4],'mark',[0,s*32,-s*20])

for i in range(16):
 key=f'section_{i}'
 bone(key,[0,0,0])
 width=22 if i<4 else 20 if i<9 else 17 if i<12 else 14 if i<14 else 10 if i==14 else 7
 height=14 if i<4 else 13 if i<9 else 11 if i<12 else 9 if i<14 else 7 if i==14 else 6
 box(key,[0,0,0],[width,height,27 if i<15 else 24],'hide')
 box(key,[0,0,-9],[max(5,width-4),max(4,height-3),12],'inner')
 box(key,[0,height/2-1,3],[max(5,width-5),4,22 if i<15 else 17],'plate',[9,0,0])
 box(key,[0,-height/2+1,-1],[max(4,width-8),3,23 if i<15 else 16],'membrane')
 box(key,[0,height/2+1,3],[2,2,14 if i<15 else 8],'signal')
 if i<14:
  box(key,[0,height/2+2,-6],[4,5,11],'edge',[-32,0,0])
 for side,s in [('p',1),('s',-1)]:
  x=width/2-.6
  box(key,[x*s,-1,2],[2,3,15 if i<15 else 9],'gill',[0,s*7,0])
  fin='fin_'+side+str(i)
  bone(fin,[x*s,0,0],key)
  length=15 if i<3 else 12 if i<9 else 8 if i<14 else 9
  box(fin,[(x+length*.42)*s,1,-2],[length,3,15 if i<7 else 11],'membrane',[0,s*24,s*14])
  box(fin,[(x+length*.72)*s,3,-5],[max(4,length-3),2,3],'edge',[0,s*31,s*10])
  if i in (0,3,7,11,15):
   box(fin,[(x+length*.65)*s,2,-6],[max(3,length-5),1,2],'signal',[0,s*29,s*14])
  if i==15:
   box(fin,[s*8,3,-11],[14,2,12],'membrane',[0,s*39,s*22])
   box(fin,[s*12,4,-18],[12,2,4],'claw',[0,s*39,s*22])

write(ASSETS,'geo/eidolon_wyrm.geo.json',{'format_version':'1.12.0','minecraft:geometry':[{
 'description':{'identifier':'geometry.eidolon_wyrm','texture_width':N,'texture_height':N,
                'visible_bounds_width':58,'visible_bounds_height':50,'visible_bounds_offset':[0,0,0]},
 'bones':list(bones.values())}]})
clips={}
def clip(name,ticks,loop,jaw,fin,ruff,base=None):
 data={'jaw':{'rotation':{str(t/20):[a,0,0] for t,a in jaw}},
       'ruff_port':{'rotation':{str(t/20):[0,0,a] for t,a in ruff}},
       'ruff_starboard':{'rotation':{str(t/20):[0,0,-a] for t,a in ruff}}}
 if base is not None:data['skull']={'rotation':{str(t/20):[x,0,z] for t,x,z in base}}
 for i in range(16):
  attenuation=round(1+i*.022,3)
  for side,s in [('p',1),('s',-1)]:
   data['fin_'+side+str(i)]={'rotation':{str(t/20):[0,0,round(s*a*attenuation,2)] for t,a in fin}}
 clips['animation.eidolon.'+name]=dict(loop=loop,animation_length=ticks/20,bones=data)

clip('swim',36,True,[(0,3),(18,7),(36,3)],[(0,-6),(11,15),(24,-15),(36,-6)],[(0,4),(18,-7),(36,4)])
clip('coil',34,True,[(0,3),(16,12),(34,3)],[(0,14),(17,-9),(34,14)],[(0,-9),(19,9),(34,-9)])
clip('bite',32,False,[(0,3),(8,17),(15,27),(22,39),(26,12),(32,2)],
 [(0,-4),(12,22),(22,-26),(31,5)],[(0,1),(12,24),(22,-12),(32,3)])
clip('cast',44,False,[(0,4),(8,18),(14,21),(24,29),(32,12),(44,3)],
 [(0,4),(14,28),(24,34),(34,12),(44,-5)],[(0,1),(12,28),(22,37),(44,-3)])
clip('shed',48,False,[(0,4),(14,24),(25,42),(32,25),(48,5)],
 [(0,3),(14,-24),(25,42),(32,26),(48,-8)],[(0,3),(14,-22),(25,44),(32,20),(48,5)],
 [(0,0,0),(14,-12,-5),(25,7,4),(48,0,0)])
clip('flinch',9,False,[(0,5),(3,14),(9,3)],[(0,3),(3,-21),(9,2)],[(0,3),(3,-21),(9,2)],
 [(0,0,0),(3,-9,9),(9,0,0)])
clip('fall',20,False,[(0,8),(10,28),(20,39)],[(0,-6),(10,23),(20,48)],[(0,0),(10,-10),(20,-21)],
 [(0,0,0),(10,-14,8),(20,15,29)])
write(ASSETS,'animations/eidolon_wyrm.animation.json',dict(format_version='1.8.0',animations=clips))
for i,suffix in enumerate(('', '_rage')):
 p=ASSETS/'textures/entity'/f'eidolon_wyrm{suffix}.png'
 p.parent.mkdir(parents=True,exist_ok=True)
 atlases[i].save(p)
 masks[i].save(p.with_name(p.stem+'_glowmask.png'))

def item(name,paints):
 im=Image.new('RGBA',(32,32),(0,0,0,0))
 stroke=ImageDraw.Draw(im)
 for color,points in paints: stroke.polygon(points,fill='#'+color)
 p=ASSETS/'textures/item'/f'{name}.png';p.parent.mkdir(exist_ok=True,parents=True);im.save(p)
 write(ASSETS,f'models/item/{name}.json',dict(parent='minecraft:item/generated',textures={'layer0':f'riftstrata:item/{name}'}))
item('abyssal_conch',[('132331',[(2,25),(5,12),(17,2),(25,3),(31,9),(27,23),(13,28),(7,31)]),
 ('356777',[(4,25),(7,14),(18,4),(23,6),(27,10),(26,19),(15,23),(9,30)]),
 ('b66536',[(9,23),(12,12),(19,7),(24,9),(25,14),(19,20),(13,22)]),
 ('76dbed',[(9,13),(19,5),(23,7),(15,9),(12,15)]),('dba75d',[(14,15),(18,11),(22,12),(20,17),(16,17)])])
item('eidolon_scale',[('192434',[(2,26),(9,12),(17,5),(30,2),(28,15),(22,22),(12,28)]),
 ('29495e',[(3,25),(10,14),(18,7),(28,4),(23,14),(21,22),(12,26)]),
 ('47bad4',[(9,23),(15,13),(26,6),(20,14),(14,19)]),('b88a55',[(12,24),(20,18),(24,14),(22,21)])])
item('abyssal_focus',[('172824',[(2,28),(17,12),(19,8),(28,1),(31,5),(26,14),(21,18),(6,31)]),
 ('526b65',[(4,28),(18,13),(22,12),(23,15),(6,30)]),
 ('37a6c8',[(17,13),(21,6),(28,2),(29,6),(23,14),(21,17)]),
 ('d0ffff',[(22,10),(24,6),(28,4),(27,7),(24,11)]),('b99554',[(15,14),(18,11),(22,15),(19,19)])])
write(ASSETS,'models/item/eidolon_wyrm_spawn_egg.json',dict(parent='minecraft:item/template_spawn_egg'))
def recipe(name,pattern,key,unlock):
 write(DATA,f'recipes/{name}.json',dict(type='minecraft:crafting_shaped',pattern=pattern,
   key={k:dict(item=v) for k,v in key.items()},result=dict(item=f'riftstrata:{name}')))
 write(DATA,f'advancements/{name}_recipe.json',dict(criteria={'find':dict(trigger='minecraft:inventory_changed',
    conditions=dict(items=[dict(items=[unlock])]))},rewards=dict(recipes=[f'riftstrata:{name}'])))
recipe('abyssal_conch',['SPS','PEP','SAS'],dict(S='minecraft:prismarine_shard',P='minecraft:prismarine_crystals',
 E='minecraft:ender_pearl',A='minecraft:amethyst_shard'),'minecraft:prismarine_shard')
recipe('abyssal_focus',[' SA','SPS','C  '],dict(S='riftstrata:eidolon_scale',A='minecraft:amethyst_shard',
 P='minecraft:prismarine_crystals',C='minecraft:copper_ingot'),'riftstrata:eidolon_scale')
write(DATA,'loot_tables/entities/eidolon_wyrm.json',dict(type='minecraft:entity',pools=[
 dict(rolls=1,conditions=[dict(condition='minecraft:killed_by_player')],entries=[dict(type='minecraft:item',
 name='riftstrata:eidolon_scale',functions=[dict(function='minecraft:set_count',count=dict(type='minecraft:uniform',min=3,max=5))])])]))
write(DATA,'loot_tables/entities/eidolon_young.json',dict(type='minecraft:entity',pools=[]))
write(DATA,'advancements/abyssal_silence.json',dict(parent='minecraft:adventure/root',display=dict(
 icon=dict(item='riftstrata:eidolon_scale'),title=dict(translate='riftstrata.wyrm.kill'),
 description=dict(translate='riftstrata.wyrm.desc'),frame='challenge',show_toast=True,announce_to_chat=True,hidden=True),
 criteria=dict(kill=dict(trigger='minecraft:player_killed_entity',conditions=dict(entity=dict(type='riftstrata:eidolon_wyrm'))))))
print('eidolon:',len(bones),'bones,',sum(len(b['cubes']) for b in bones.values()),'cubes;',len(tiles),'UV tiles;',len(clips),'clips')
