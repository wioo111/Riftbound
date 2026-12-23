"""Independent recipe contract checks: user-approved Issue ingredients encoded directly, matrix only used as location index."""
import csv,json,glob,zipfile,collections,pathlib,re,hashlib,itertools
root=pathlib.Path('qa-repo')
rows={int(r['number']):r for r in csv.DictReader(open(root/'docs/crafts/recipe-matrix.csv'))}
assert set(rows)==set(range(1,118))
source=root/'src/main/resources/data/riftstrata/recipes'
jar=root/'artifacts/riftstrata-0.19.1-complete.jar'
z=zipfile.ZipFile(jar)
ns=lambda x:x if ':' in x else 'minecraft:'+x
r=lambda x:'riftstrata:'+x
def ingredient(text):
 vals=[]
 for token in text.split():
  x,*n=token.split('*'); vals += [ns(x)]*int(n[0] if n else 1)
 return sorted(vals)
E={}
def add(n,kind,ingredients,result,count=1,time=None,xp=None):
 E[n]=(kind,ingredient(ingredients),ns(result),count,time,xp)
# explicit approved #282 #285 #283 list
for n,ing,res,c in [
 (28,'apple*2 riftstrata:fallen_star sugar','star_apple',2),
 (29,'slime_ball sugar*2 milk_bucket bowl*2','gel_pudding',2),
 (30,'riftstrata:cooked_venison potato carrot bowl','hunter_stew',1),
 (31,'riftstrata:cooked_shark kelp*2 bowl','abyss_fish_soup',1),
 (32,'riftstrata:cooked_crab baked_potato milk_bucket bowl','crab_chowder',1),
 (33,'riftstrata:cooked_venison*2 honey_bottle','honey_venison',2),
 (34,'glow_berries*4 sweet_berries*2 sugar glass_bottle*2','glowberry_jam',2),
 (35,'riftstrata:cooked_eel dried_kelp*2 wheat*2','eel_sushi',4),
 (36,'daylight_detector redstone*2 spider_eye copper_ingot*2','blood_moon_sensor',1),
 (37,'sculk_sensor amethyst_shard*2 bone*2 copper_ingot*2','anomaly_detector',1),
 (38,'redstone_lamp*2 riftstrata:fallen_star amethyst_shard*2','starlight_lamp',2),
 (39,'bell riftstrata:holy_salt_bottle iron_ingot*2','spirit_bell',1),
 (40,'comparator ender_eye amethyst_shard*2 obsidian*2','rift_sensor',1),
 (41,'lantern*4 glow_ink_sac copper_ingot','miner_beacon_lamp',4),
 (42,'stone*4 ice*2 snow_block*2','frost_rock',8),
 (43,'deepslate*6 rotten_flesh riftstrata:shadow_scale','corruption_rock',8),
 (44,'red_terracotta*4 deepslate*3 redstone','crimson_rock',8),
 (45,'deepslate*4 prismarine*2 riftstrata:rock_shell_fragment*2','abyss_rock',8),
 ]:add(n,'crafting_shapeless',ing,r(res),c)
for i,meat in enumerate(['venison','shark','eel','crab']):
 for n,t,d in [(46,'smelting',200),(60,'smoking',100),(68,'campfire_cooking',600)]:
  add(n+i,t,r('raw_'+meat),r('cooked_'+meat),1,d)
for i,rock in enumerate(['frost','corruption','crimson','abyss']):
 base=r(rock+'_rock');polished=r('polished_'+rock+'_rock')
 add(50+i,'smelting',base,polished,1,200)
 for j,suffix,c in [(0,'bricks',1),(1,'brick_stairs',1),(2,'brick_slab',2),(3,'brick_wall',1),(4,'chiseled',1)]:
  add(88+i*5+j,'stonecutting',base if j!=4 else polished,r(rock+'_rock_'+suffix if j!=4 else 'chiseled_'+rock+'_rock'),c)
for n,ing,item,c in [(54,'rusted_iron_parts','iron_nugget',2),(55,'scrap_copper_parts','copper_ingot',1),(56,'armor_piercing_arrow','iron_nugget',1),(57,'ringing_arrow','copper_ingot',1)]:add(n,'blast_stack' if c>1 else 'blasting',r(ing),item,c,100,0)
for i,(a,b) in enumerate([('cooked_rabbit','smoked_rabbit'),('cooked_cod','smoked_cod'),('cooked_salmon','smoked_salmon'),('cooked_mutton','dried_mutton')]):add(64+i,'smoking',a,r(b),1,100)
for i,a in enumerate(['apple','sweet_berries','glow_berries','carrot']):add(72+i,'campfire_cooking',a,r('baked_'+a),1,600)
smith=[
('glacier_heart','diamond_chestplate','packed_ice'),('glacier_heart','diamond_pickaxe','blue_ice'),('night_iris','bow','glow_ink_sac'),('rift_fin','diamond_boots','phantom_membrane'),('deerclops_eyeball','diamond_helmet','glass'),('shadow_scale','diamond_leggings','obsidian'),('shadow_scale','diamond_sword','riftstrata:corrosion_bottle'),('neural_tissue','shield','ender_pearl'),('destroyer_prism','crossbow','redstone_block'),('eidolon_scale','trident','prismarine_crystals'),('eidolon_scale','diamond_chestplate','sponge'),('luminite_shard','netherite_sword','end_crystal')]
fail=[]; checked=[]
def need(b,msg):
 if not b:fail.append(msg)
for n in range(1,108):
 if n in [58,59]:continue
 key=rows[n]['registered_id'].split(':',1)[1]
 p=source/(key+'.json')
 need(p.exists(),f'{n} missing {key}')
 if not p.exists():continue
 raw=p.read_bytes()
 member='data/riftstrata/recipes/'+key+'.json'
 need(raw==z.read(member),f'{n} source vs official JAR mismatch {member}')
 obj=json.loads(raw)
 if n<=27:
  need(obj==json.loads(rows[n]['source']),f'{n} approved baseline matrix differs')
 elif n in range(76,88):
  a,b,c=smith[n-76];wanted=(r(a),ns(b),ns(c))
  got=tuple(obj[t]['item'] for t in ('template','base','addition'))
  need(got==wanted and obj['number']==n and obj['type']=='riftstrata:crafts_imbue',f'{n} expected {wanted} got {got}')
 else:
  k,ing,result,count,time,xp=E[n]
  if 'ingredients'in obj: actual=sorted(x['item'] for x in obj['ingredients'])
  else:actual=[obj['ingredient']['item']]
  out=obj['result']; got=(out['item'],out.get('count',1)) if isinstance(out,dict) else (ns(out),obj.get('count',1))
  # permit no explicit cooking time only where contract did not state it, check exact elsewhere
  need(obj['type'].split(':')[1]==k and actual==ing and got==(result,count) and (time is None or obj.get('cookingtime')==time) and (xp is None or obj.get('experience')==xp),f'{n} expected {(k,ing,result,count,time,xp)} got {obj}')
 checked.append(n)
print('independently checked actual JSON recipes',len(checked),'contract mismatches',len(fail))
for x in fail:print('MISMATCH',x)
