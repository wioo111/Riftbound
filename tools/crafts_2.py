"""#282 deterministic original food sprites, exactly the 28 reviewed production recipes."""
from pathlib import Path
import json
from PIL import Image, ImageDraw
ROOT=Path(__file__).resolve().parents[1]/'src/main/resources'
DATA=ROOT/'data/riftstrata'
ASSETS=ROOT/'assets/riftstrata'
FOODS={
'star_apple':('星辉苹果','Star Apple','饥饿4；魔力12，受魔力病限制。','Hunger 4; restores 12 mana when free of mana sickness.','apple','#dfb84c','#f5e58a','#8e6529'),
'gel_pudding':('凝胶布丁','Gel Pudding','饥饿5；跳跃提升Ⅰ 20秒。','Hunger 5; Jump Boost I for 20s.','bowl','#8bc966','#d7efae','#517a47'),
'hunter_stew':('猎人炖菜','Hunter Stew','饥饿10；高饱和度。','Hunger 10; high saturation.','bowl','#ac6841','#eac389','#664129'),
'abyss_fish_soup':('深海鱼汤','Abyssal Fish Soup','饥饿8；水下呼吸45秒。','Hunger 8; Water Breathing for 45s.','bowl','#558c9a','#c2e2d7','#46677a'),
'crab_chowder':('蟹肉浓汤','Crab Chowder','饥饿9；缓慢恢复4点生命。','Hunger 9; restores up to 4 health over time.','bowl','#c38164','#f6d2b0','#a15943'),
'honey_venison':('蜂蜜鹿肉','Honeyed Venison','饥饿8；解除中毒。','Hunger 8; removes poison.','meat','#b36437','#f3c26c','#753a24'),
'glowberry_jam':('荧莓果酱','Glowberry Jam','饥饿4；夜视30秒。','Hunger 4; Night Vision for 30s.','bottle','#d88934','#f6df81','#9d6638'),
'eel_sushi':('鳗鱼寿司','Eel Sushi','饥饿3；快速食用。','Hunger 3; quick eating.','sushi','#4a4d42','#ecdbb0','#201f24'),
'cooked_venison':('熟鹿肉','Cooked Venison','饥饿8；适合炖菜。','Hunger 8; good for stew.','meat','#9b4f31','#d08c56','#633723'),
'cooked_shark':('熟鲨鱼肉','Cooked Shark','饥饿7；可做鱼汤。','Hunger 7; useful in fish soup.','fish','#a9a396','#f1d7bb','#6b787c'),
'cooked_eel':('熟鳗鱼肉','Cooked Eel','饥饿6；可做寿司。','Hunger 6; useful in sushi.','eel','#88603a','#cfb887','#47392e'),
'cooked_crab':('熟蟹肉','Cooked Crab','饥饿6；可做浓汤。','Hunger 6; useful in chowder.','crab','#c47856','#f5b793','#9a4231'),
'smoked_rabbit':('烟熏兔肉','Smoked Rabbit','饥饿6；快速食用。','Hunger 6; quick eating.','meat','#ac8b6a','#e1bc8d','#664832'),
'smoked_cod':('熏鳕鱼干','Smoked Cod','饥饿5；快速食用。','Hunger 5; quick eating.','fish','#9a895d','#d8c99d','#64532e'),
'smoked_salmon':('熏鲑鱼干','Smoked Salmon','饥饿6；快速食用。','Hunger 6; quick eating.','fish','#a86b52','#e7a17b','#7c4e3e'),
'dried_mutton':('风干羊肉','Dried Mutton','饥饿6；高饱和度。','Hunger 6; high saturation.','meat','#805344','#ba8962','#553d35'),
'baked_apple':('烤苹果','Baked Apple','饥饿5。','Hunger 5.','apple','#b16b48','#e5ac6a','#764834'),
'baked_sweet_berries':('烤甜浆果','Baked Sweet Berries','饥饿3。','Hunger 3.','berries','#a74c43','#e09176','#63382c'),
'baked_glow_berries':('烤荧光浆果','Baked Glow Berries','饥饿3；夜视10秒。','Hunger 3; Night Vision for 10s.','berries','#dd9d35','#f4d575','#8a6134'),
'baked_carrot':('烤胡萝卜','Baked Carrot','饥饿4。','Hunger 4.','carrot','#c27835','#efbf65','#8e4b2e'),
}
def write(p,x):
 p.parent.mkdir(parents=True,exist_ok=True);p.write_text(json.dumps(x,ensure_ascii=False,indent=2)+'\n',encoding='utf8')
def item(x):return x if ':' in x else 'riftstrata:'+x
by_num={}
def shaped(n,out,cnt,ins):
 rid=f'crafts/food/{out}'
 ingredients=[{'item':item(i)} for i,c in ins for _ in range(c)]
 assert len(ingredients)<=9
 write(DATA/'recipes'/f'{rid}.json',{'type':'minecraft:crafting_shapeless','category':'misc','ingredients':ingredients,'result':{'item':item(out),'count':cnt}})
 by_num[str(n)]={'recipe':'riftstrata:'+rid,'output':item(out),'count':cnt,'ingredients':ingredients}
 unlock(rid,[item(x) for x,c in ins])
def cook(n,typ,source,out,ticks):
 rid=f'crafts/food/{typ}_{out}'
 ing={'item':item(source)}
 write(DATA/'recipes'/f'{rid}.json',{'type':'minecraft:'+typ,'category':'food','ingredient':ing,'result':item(out),'experience':.25 if source.startswith('raw_') else 0,'cookingtime':ticks})
 by_num[str(n)]={'recipe':'riftstrata:'+rid,'output':item(out),'count':1,'ingredients':[ing]}
 unlock(rid,[item(source)])
def unlock(rid,ingredients):
 key= 'has_source'
 write(DATA/'advancements'/f'recipes/{rid}.json',{'parent':'minecraft:recipes/root','criteria':{key:{'trigger':'minecraft:inventory_changed','conditions':{'items':[{'items':[ingredients[0]]}]}},'has_the_recipe':{'trigger':'minecraft:recipe_unlocked','conditions':{'recipe':'riftstrata:'+rid}}},'requirements':[[key,'has_the_recipe']],'rewards':{'recipes':['riftstrata:'+rid]},'sends_telemetry_event':False})
V='minecraft:'
shaped(28,'star_apple',2,[(V+'apple',2),('fallen_star',1),(V+'sugar',1)])
shaped(29,'gel_pudding',2,[(V+'slime_ball',1),(V+'sugar',2),(V+'milk_bucket',1),(V+'bowl',2)])
shaped(30,'hunter_stew',1,[('cooked_venison',1),(V+'potato',1),(V+'carrot',1),(V+'bowl',1)])
shaped(31,'abyss_fish_soup',1,[('cooked_shark',1),(V+'kelp',2),(V+'bowl',1)])
shaped(32,'crab_chowder',1,[('cooked_crab',1),(V+'baked_potato',1),(V+'milk_bucket',1),(V+'bowl',1)])
shaped(33,'honey_venison',2,[('cooked_venison',2),(V+'honey_bottle',1)])
shaped(34,'glowberry_jam',2,[(V+'glow_berries',4),(V+'sweet_berries',2),(V+'sugar',1),(V+'glass_bottle',2)])
shaped(35,'eel_sushi',4,[('cooked_eel',1),(V+'dried_kelp',2),(V+'wheat',2)])
for i,m in enumerate(['venison','shark','eel','crab']):
 for num,typ,time in [(46,'smelting',200),(60,'smoking',100),(68,'campfire_cooking',600)]:
  cook(num+i,typ,'raw_'+m,'cooked_'+m,time)
for i,(src,dst) in enumerate([('cooked_rabbit','smoked_rabbit'),('cooked_cod','smoked_cod'),('cooked_salmon','smoked_salmon'),('cooked_mutton','dried_mutton')]):
 cook(64+i,'smoking',V+src,dst,100)
for i,(src,dst) in enumerate([('apple','baked_apple'),('sweet_berries','baked_sweet_berries'),('glow_berries','baked_glow_berries'),('carrot','baked_carrot')]):
 cook(72+i,'campfire_cooking',V+src,dst,600)
# Original 16px food sprites deliberately encode silhouette with outlines, colour strata, highlights and cooked marks.
def sprite(kind,base,light,shadow):
 im=Image.new('RGBA',(16,16),(0,0,0,0));d=ImageDraw.Draw(im)
 dark='#3b2826';bowl='#6f4228';pale='#a86d40'
 def poly(p,fill,edge=dark):d.polygon(p,fill=fill,outline=edge)
 if kind=='bowl':
  poly([(1,7),(3,4),(12,4),(14,7),(12,12),(10,14),(5,14),(3,12)],bowl)
  d.ellipse((2,4,13,9),fill=base,outline=dark)
  d.line((3,7,8,8,12,7),fill=light,width=1);d.line((4,11,12,11),fill=pale,width=1)
  for x,y in [(5,6),(8,5),(10,7)]:d.point((x,y),fill=light)
 elif kind=='bottle':
  poly([(5,2),(10,2),(10,5),(12,7),(12,13),(10,15),(5,15),(3,13),(3,7),(5,5)],'#93918a')
  d.rectangle((5,7,10,13),fill=base);d.line((5,8,5,12),fill=light)
  d.rectangle((5,1,10,3),fill=shadow,outline=dark);d.point((9,10),fill=light)
 elif kind=='apple':
  poly([(4,4),(7,4),(8,5),(10,4),(13,5),(14,8),(12,13),(9,14),(7,13),(4,14),(2,11),(1,7)],base)
  d.line((8,5,8,2,10,1),fill=shadow,width=2);d.line((3,6,3,9),fill=light,width=2)
  d.line((10,12,12,10),fill=shadow,width=2)
  if base=='#dfb84c':d.line((11,2,11,4),fill='#fff0a8');d.line((10,3,12,3),fill='#fff0a8')
 elif kind=='fish':
  poly([(1,5),(5,5),(8,3),(12,4),(14,7),(12,10),(8,11),(5,9),(1,11),(3,8)],base)
  d.line((5,6,10,5,12,6),fill=light,width=2);d.point((12,7),fill=dark)
  d.line((6,8,9,9,10,8),fill=shadow)
 elif kind=='eel':
  poly([(2,4),(7,2),(12,3),(14,6),(12,9),(8,9),(6,11),(8,14),(4,14),(2,11),(3,8),(11,6),(10,5),(5,6)],base)
  d.line((4,4,9,3,12,5),fill=light,width=1);d.line((3,10,6,13),fill=shadow)
 elif kind=='crab':
  poly([(2,6),(4,8),(5,6),(10,6),(12,8),(13,6),(15,7),(13,11),(11,10),(12,14),(8,11),(4,14),(5,11),(2,11),(0,8)],base)
  d.ellipse((5,6,10,11),fill=light,outline=shadow)
  d.point((6,5),fill='#fff1d8');d.point((10,5),fill='#fff1d8')
 elif kind=='sushi':
  d.ellipse((2,8,13,14),fill=shadow,outline=dark)
  d.rectangle((2,6,13,11),fill=base,outline=dark)
  d.ellipse((2,3,13,9),fill=light,outline=dark)
  d.rectangle((6,5,10,7),fill='#9b6035');d.point((5,6),fill='#6b8b53')
 elif kind=='berries':
  for x,y in [(4,7),(7,5),(10,7),(6,11),(10,11)]:
   d.ellipse((x-2,y-2,x+3,y+3),fill=base,outline=shadow);d.point((x,y-1),fill=light)
  d.line((7,5,7,2,11,1),fill='#617744',width=1)
 elif kind=='carrot':
  poly([(4,4),(7,3),(11,5),(13,7),(10,9),(7,11),(2,14),(3,10)],base)
  d.line((5,7,7,8),fill=shadow,width=1);d.line((7,5,10,6),fill=light,width=1)
  d.line((10,4,13,0),fill='#647e3f',width=2);d.line((11,5,15,3),fill='#89a04d',width=1)
 else:
  poly([(2,8),(4,4),(8,2),(12,3),(14,6),(13,10),(10,13),(6,14),(3,12)],base)
  d.line((4,8,6,5,10,4,12,6),fill=light,width=2)
  d.line((5,11,7,9,10,10,11,8),fill=shadow,width=2)
 return im
locale={'en_us':{},'zh_cn':{}}
for id,(zh,en,zhhint,enhint,kind,b,l,s) in FOODS.items():
 f=ASSETS/'textures'/f'item/{id}.png';f.parent.mkdir(parents=True,exist_ok=True);sprite(kind,b,l,s).save(f)
 write(ASSETS/'models'/f'item/{id}.json',{'parent':'minecraft:item/generated','textures':{'layer0':'riftstrata:item/'+id}})
 for code,n,h in [('zh_cn',zh,zhhint),('en_us',en,enhint)]:
  locale[code]['item.riftstrata.'+id]=n;locale[code]['riftstrata.crafts.food.'+id]=h
write(Path(__file__).parent/'crafts_2_locales.json',locale);write(Path(__file__).parent/'crafts_2_matrix.json',by_num)
assert len(by_num)==28 and set(map(int,by_num))==set(range(28,36))|set(range(46,50))|set(range(60,76))
print('CraftFoods #282: 20 item models, 28 unambiguously numbered recipes, 40 bilingual strings.')
