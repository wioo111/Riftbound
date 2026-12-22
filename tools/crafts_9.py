"""Original loom motifs, five composed ambient records, and source-specific loot pools (#289)."""
from pathlib import Path
import gzip, json, math, subprocess, tempfile, wave, sys, hashlib
from wild_dungeon_loot import parse_spans, string_tag
import numpy as np
from PIL import Image,ImageDraw
ROOT=Path(__file__).resolve().parents[1]/'src/main/resources'
A=ROOT/'assets/riftstrata';D=ROOT/'data/riftstrata'
T=Path(__file__).resolve().parent
def get(path):return json.loads(path.read_text(encoding='utf8'))
def write(path,data):
 path.parent.mkdir(parents=True,exist_ok=True);path.write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n',encoding='utf8')
motifs=[('crown','王冠','Crown'),('gaze','凝视','Gaze'),('winter_horn','寒角','Winter Horn'),('ring_serpent','环蛇','Coiled Serpent'),('veins','脉络','Veins'),('gear','齿轮','Gear'),('deep_tide','深潮','Deep Tide'),('moonwheel','月轮','Moonwheel')]
tracks=[
 ('record_snowline','雪线以北','North of the Snowline',72,3,'#93c6cb'),
 ('record_last_bell','最后一声钟','The Last Bell',70,5,'#c29c62'),
 ('record_purple_earth','紫土之下','Beneath the Violet Earth',68,7,'#9a64af'),
 ('record_sunken_ship','沉船仍在呼吸','The Wreck Still Breathes',76,9,'#59a79f'),
 ('record_stars_fall','群星落尽','When the Stars Have Fallen',80,11,'#d5bf60')]
# JukeboxBlockEntity.setItem rejects any stack outside this native tag. RecordItem.useOn
# still shrinks its input when the block rejects the stack, so every new disc must be tagged.
music_tag=ROOT/'data/minecraft/tags/items/music_discs.json'
music=get(music_tag) if music_tag.exists() else {'replace':False,'values':[]}
if music.get('replace'): raise ValueError('must not replace vanilla jukebox discs')
for disc,*_ in tracks:
 key='riftstrata:'+disc
 if key not in music['values']: music['values'].append(key)
write(music_tag,music)
locale={'en_us':{},'zh_cn':{}}
def loc(k,z,e):locale['zh_cn'][k]=z;locale['en_us'][k]=e
# Original motif artwork on 20x40 cloth domain; draw in a higher-resolution additive alpha mask.
def mark(m,size=(20,40)):
 im=Image.new('L',size,0);d=ImageDraw.Draw(im);w,h=size
 def poly(points): d.polygon([(int(x*w),int(y*h)) for x,y in points],fill=255)
 def line(points,width=2): d.line([(int(x*w),int(y*h)) for x,y in points],fill=255,width=width)
 def ring(box,width=2):d.ellipse(tuple(int(v*(w if i%2==0 else h)) for i,v in enumerate(box)),outline=255,width=width)
 if m=='crown':
  poly([(.16,.38),(.29,.5),(.49,.32),(.69,.5),(.83,.38),(.77,.66),(.22,.66)])
  d.rectangle((4,28,15,30),fill=255)
 elif m=='gaze':
  poly([(.08,.5),(.34,.36),(.66,.36),(.91,.5),(.66,.64),(.34,.64)])
  d.ellipse((7,15,12,25),fill=0);d.rectangle((9,17,10,22),fill=255)
 elif m=='winter_horn':
  line([(.49,.73),(.49,.45),(.31,.40),(.15,.28),(.13,.17)],3);line([(.49,.45),(.69,.40),(.85,.28),(.86,.17)],3)
  line([(.31,.40),(.28,.30),(.32,.22)],2);line([(.69,.40),(.72,.30),(.68,.22)],2)
 elif m=='ring_serpent':
  ring((.12,.25,.87,.75),3);poly([(.75,.3),(.95,.42),(.77,.47)])
  d.point((16,15),fill=0)
 elif m=='veins':
  line([(.5,.16),(.5,.83)],3)
  for y,s in [(.27,-1),(.41,1),(.55,-1),(.69,1)]:line([(.5,y),(.5+.28*s,y-.08),(.5+.36*s,y+.02)],2)
 elif m=='gear':
  ring((.19,.29,.80,.71),3);ring((.38,.42,.62,.58),2)
  for angle in range(0,360,45):
   t=math.radians(angle);line([(.5+.28*math.cos(t),.5+.20*math.sin(t)),(.5+.42*math.cos(t),.5+.29*math.sin(t))],3)
 elif m=='deep_tide':
  for y in (.35,.5,.65):line([(.1,y),(.32,y-.07),(.55,y+.04),(.76,y-.08),(.89,y-.03)],3)
 elif m=='moonwheel':
  ring((.12,.25,.86,.75),2);d.ellipse((6,14,14,27),fill=255);d.ellipse((10,12,17,25),fill=0);d.point((4,9),fill=255)
 return im
colors='white orange magenta light_blue yellow lime pink gray light_gray cyan purple blue brown green red black'.split()
zh_colors='白色 橙色 品红色 淡蓝色 黄色 黄绿色 粉红色 灰色 淡灰色 青色 紫色 蓝色 棕色 绿色 红色 黑色'.split()
for i,(m,z,e) in enumerate(motifs):
 tag=A/'textures/entity/banner'/('crafts_'+m+'.png');tag.parent.mkdir(parents=True,exist_ok=True)
 mask=mark(m)
 # Native banner texture sheet: front region plus mirrored reverse region in 64x64.
 for target in ['banner','shield']:
  canvas=Image.new('RGBA',(64,64),(0,0,0,0))
  for offset in [(1,1),(23,1)] if target=='banner' else [(2,2),(16,2)]:
   q=mask if target=='banner' else mask.resize((12,22),Image.Resampling.NEAREST)
   rgba=Image.new('RGBA',q.size,(255,255,255,0));rgba.putalpha(q);canvas.paste(rgba,offset,rgba)
  f=A/'textures/entity'/target/('crafts_'+m+'.png');f.parent.mkdir(parents=True,exist_ok=True);canvas.save(f)
 # Original parchment icon, centred mini rendition.
 icon=Image.new('RGBA',(16,16));dr=ImageDraw.Draw(icon)
 dr.polygon([(3,1),(12,1),(14,3),(14,12),(12,14),(2,14),(1,12),(1,3)],fill='#d4b47b',outline='#694c36')
 dr.line((3,3,11,3),fill='#f0dba5');dr.line((3,12,11,12),fill='#a98554')
 q=mask.resize((8,10),Image.Resampling.NEAREST);ink=Image.new('RGBA',q.size,(63,55,69,0));ink.putalpha(q);icon.paste(ink,(4,3),ink)
 path=A/'textures/item'/('pattern_'+m+'.png');path.parent.mkdir(parents=True,exist_ok=True);icon.save(path)
 write(A/'models/item'/('pattern_'+m+'.json'),{'parent':'minecraft:item/generated','textures':{'layer0':'riftstrata:item/pattern_'+m}})
 write(D/'tags/banner_pattern'/('crafts/'+m+'.json'),{'replace':False,'values':['riftstrata:crafts_'+m]})
 write(D/'advancements'/('crafts/patterns/'+m+'.json'),{'criteria':{'claimed':{'trigger':'minecraft:impossible'}},'requirements':[['claimed']],'sends_telemetry_event':False})
 loc('item.riftstrata.pattern_'+m,z+'图案',e+' Banner Pattern')
 loc('item.riftstrata.pattern_'+m+'.desc',z,e)
 for c,cn in zip(colors,zh_colors):
  loc('block.riftstrata.banner.crafts_'+m+'.'+c,cn+z,c.replace('_',' ').title()+' '+e)
  loc('block.minecraft.banner.riftstrata.crafts_'+m+'.'+c,cn+z,c.replace('_',' ').title()+' '+e)
for j,(id,z,e,seconds,signal,color) in enumerate(tracks):
 icon=Image.new('RGBA',(16,16));dr=ImageDraw.Draw(icon)
 dr.ellipse((1,1,14,14),fill='#24272b',outline='#0c1218');dr.arc((2,2,13,13),190,300,fill='#53545d')
 dr.arc((3,3,12,12),15,140,fill='#73777b');dr.ellipse((5,5,10,10),fill=color,outline='#1b252a')
 dr.point((7,7),fill='#eacb8e');dr.point((8,8),fill='#10151a')
 (A/'textures/item').mkdir(parents=True,exist_ok=True);icon.save(A/'textures/item'/(id+'.png'))
 write(A/'models/item'/(id+'.json'),{'parent':'minecraft:item/generated','textures':{'layer0':'riftstrata:item/'+id}})
 loc('item.riftstrata.'+id,'音乐唱片','Music Disc');loc('item.riftstrata.'+id+'.desc',z,e)
 loc('subtitles.riftstrata.'+id,z,e)
# Each table is source-specific, a single independent 15% roll. Existing pools never removed.
ice=D/'loot_tables/chests/crafts/ice_temple_record.json'
if not ice.exists():write(ice,{'type':'minecraft:chest','pools':[{'rolls':1,'entries':[{'type':'minecraft:loot_table','name':'minecraft:chests/igloo_chest'}]}]})
crypt_orig=D/'loot_tables/chests/long_night/crypt.json'
crypt_lost=D/'loot_tables/chests/crafts/lost_village_crypt.json'
star=D/'loot_tables/chests/wilderness/star.json'
star_compact=D/'loot_tables/chests/wilderness/star_compact.json'
original_crypt_id='riftstrata:chests/long_night/crypt'
lost_crypt_id='riftstrata:chests/crafts/lost_village_crypt'
if not crypt_lost.exists():
 write(crypt_lost,{'type':'minecraft:chest','pools':[{'rolls':1,'entries':[{'type':'minecraft:loot_table','name':original_crypt_id}]}]})
# Regenerating an earlier revision may have appended the record to the template's shared
# loot pool. Keep that table's old items and remove just our mistakenly shared roll.
old_crypt=get(crypt_orig)
keep=[p for p in old_crypt['pools'] if p.get('name')!='riftstrata_crafts_record_last_bell']
if keep!=old_crypt['pools']:
 old_crypt['pools']=keep;write(crypt_orig,old_crypt)
for tables,(id,*_) in zip([(ice,),(crypt_lost,),(D/'loot_tables/chests/corruption_core.json',),(D/'loot_tables/chests/abyss/wreck.json',),(star,star_compact)],tracks):
 for table in tables:
  data=get(table);pool={'rolls':1,'name':'riftstrata_crafts_'+id,'conditions':[{'condition':'minecraft:random_chance','chance':.15}],'entries':[{'type':'minecraft:item','name':'riftstrata:'+id}]}
  data['pools']=[p for p in data['pools'] if p.get('name')!=pool['name']]+[pool];write(table,data)
# Modify only the already-authored, exact crypt container in the uninhabited village
# after the village and archaeology generators run; preserve other NBT bytes.
lost=D/'structures/long_night/lost_village.nbt'
raw=gzip.decompress(lost.read_bytes())
doc=parse_spans(raw)
def is_crypt(block):
 return tuple(int.from_bytes(i,'big',signed=True) for i in block['pos'][1])==(7,2,19)
crypt=[b for b in doc['blocks'][1] if is_crypt(b)]
assert len(crypt)==1 and crypt[0]['nbt'][1]['id'][1]=='minecraft:barrel'
_,loot,start,end=crypt[0]['nbt'][1]['LootTable']
assert loot in (original_crypt_id,lost_crypt_id),loot
if loot==original_crypt_id:
 raw=raw[:start]+string_tag('LootTable',lost_crypt_id)+raw[end:]
 checked=[b for b in parse_spans(raw)['blocks'][1] if is_crypt(b)]
 assert len(checked)==1 and checked[0]['nbt'][1]['LootTable'][1]==lost_crypt_id
 lost.write_bytes(gzip.compress(raw,mtime=0))
# Audio generator writes only when requested; retain Ogg masters on normal deterministic resource regeneration.
rate=22050
def synth(track,j):
 id,z,e,length,signal,color=track
 rng=np.random.default_rng(19350+j*917)
 audio=np.zeros(rate*length,dtype=np.float32)
 def note(pitch,seconds,start,velocity,mode):
  n=int(seconds*rate);k=int(start*rate)
  if k>=len(audio) or n<=0:return
  t=np.arange(n,dtype=np.float32)/rate;w=2*np.pi*(440*2**((pitch-69)/12))
  env=np.minimum(t/(.055 if mode!='bell' else .012),1)*np.minimum((seconds-t)/(.17 if mode!='pad' else .5),1)
  if mode=='flute':
   voice=np.sin(w*t+.18*np.sin(2*np.pi*4.8*t))+.17*np.sin(2*w*t)+.06*np.sin(3*w*t)
   voice+=rng.normal(0,.021,n)
  elif mode=='bell':
   voice=np.sin(w*t)+.42*np.sin(w*2.01*t)+.2*np.sin(w*3.92*t)+.16*np.sin(w*5.41*t);env*=np.exp(-t*2.5)
  elif mode=='pluck':
   voice=np.sin(w*t)+.35*np.sin(2*w*t)+.12*np.sin(3*w*t);env*=np.exp(-t*3)
  elif mode=='strings':
   voice=np.sin(w*t)+.32*np.sin(w*2*t)+.11*np.sin(w*3*t)+.18*np.sin(w*1.004*t);env*=.75+.25*np.sin(2*np.pi*.6*t)
  elif mode=='water':
   voice=np.sin(w*t+.8*np.sin(2*np.pi*.18*t))+.23*np.sin(2*w*t);env*=.8+.2*np.cos(2*np.pi*.3*t)
  else:
   voice=np.sin(w*t)+.28*np.sin(w*1.995*t)+.18*np.sin(w*.502*t)
  L=min(n,len(audio)-k);audio[k:k+L]+=velocity*voice[:L]*env[:L]
 # Each piece has distinct key, chord sequence, intervals, rhythm, instrumentation and coda.
 keys=[62,57,48,53,60]; tempos=[.60,.76,.63,.72,.55]
 chords=[[(0,3,7),(5,8,12),(3,7,10),(7,10,14)],[(0,3,7),(8,12,15),(5,8,12),(7,11,14)],[(0,3,6),(2,5,9),(8,12,15),(7,10,13)],[(0,3,7),(10,14,17),(5,8,12),(3,7,10)],[(0,4,7),(9,12,16),(5,9,12),(7,11,14)]]
 motives=[[0,3,7,10,7,5,3,2],[0,7,3,8,0,10,7,3],[0,3,6,2,8,5,3,0],[0,5,7,12,10,8,5,3],[0,4,7,12,11,9,7,5]]
 voice=['flute','bell','strings','water','pluck'][j];beat=tempos[j]; key=keys[j];ch=chords[j];mot=motives[j]
 for bar,start in enumerate(np.arange(1.0,length-5,beat*8)):
  section=int(start/(length/3)); c=ch[(bar+(1 if section==1 else 0))%4]; padmode='water' if j==3 else 'pad'
  for k,p in enumerate(c[:2]):
   note(key-12+p,beat*7.4,start,.043 if j!=2 else .059,padmode)
  for pos in ([0,4,6] if j==1 else [0,4]):note(key-24+c[0],beat*2.0,start+beat*pos,.048,['strings','bell','strings','water','pluck'][j])
  seq=mot if section!=1 else mot[4:]+mot[:4]
  for pos in ([0,2,4,6] if j in (0,4) else [0,3,5,7]):
   degree=seq[(bar*2+pos)%8]+(12 if section==2 and pos in (0,4) and j in (0,4) else 0)
   note(key+degree,beat*(2 if voice in ('flute','strings','water') else 1.5),start+pos*beat,.09,voice)
  if j in (0,3,4) and section>=1:
   note(key+12+c[2],beat*2.2,start+beat*5,.035,'bell' if j==0 else 'pluck')
 # Coda resolves to a sparse tonic instead of cutting the loop abruptly.
 for idx,p in enumerate(ch[0]):note(key+p,3.7,length-4.3+idx*.12,.067,voice)
 # Deterministic early reflections and long room tail; normalize safely.
 delay=int(rate*[.23,.39,.18,.46,.27][j]);dry=audio.copy();audio[delay:]+=.17*dry[:-delay]
 d2=delay*2;audio[d2:]+=.08*dry[:-d2]
 fade=int(rate*2.6);audio[:fade]*=np.linspace(0,1,fade);audio[-fade:]*=np.linspace(1,0,fade)
 peak=float(np.max(np.abs(audio)));audio=(audio/max(peak,.001)*.67).astype(np.float32)
 path=A/'sounds/records'/(id+'.ogg');path.parent.mkdir(parents=True,exist_ok=True)
 with tempfile.TemporaryDirectory() as folder:
  wav=Path(folder)/'track.wav'
  with wave.open(str(wav),'wb') as w:w.setnchannels(1);w.setsampwidth(2);w.setframerate(rate);w.writeframes((audio*32767).astype('<i2').tobytes())
  subprocess.run(['ffmpeg','-hide_banner','-loglevel','error','-y','-i',str(wav),'-c:a','libvorbis','-q:a','4',str(path)],check=True)
if '--audio' in sys.argv:
 for j,tr in enumerate(tracks):synth(tr,j)
for id,*_ in tracks:
 assert (A/'sounds/records'/(id+'.ogg')).is_file(),id
sound={id:{'subtitle':'subtitles.riftstrata.'+id,'sounds':[{'name':'riftstrata:records/'+id,'stream':True}]} for id,*_ in tracks}
write(T/'crafts_9_sounds.json',sound);write(T/'crafts_9_locales.json',locale)
print('8 original loom motifs, 5 original full cue scores, five source-specific single rolls.')
