"""Committed real GeckoLib assets. Orthographic CPU painter; no game/Java.
Adapted from project model-resource-preview/render.py. Inputs read only via git show.
"""
import io,json,math,hashlib,subprocess,sys
from pathlib import Path
from PIL import Image,ImageDraw,ImageFont,ImageEnhance,ImageChops
import numpy as np
ROOT=Path(__file__).resolve().parents[2]
OUT=Path(__file__).resolve().parent
REPO=ROOT/'qa-repo'
COMMIT=sys.argv[1] if len(sys.argv)>1 else '9dfb671ae537deb17edbb933ecb0f0d6298a3146cac0bde44a9199191e8b7c73'
prefix='src/main/resources/assets/riftstrata/'
names='wendigo wraith coffin_revenant werewolf mimic night_hag drowner shriek_wraith red_clad_ghost star_deer floating_whale crystal_butterfly rock_shell rift_hound void_eel lost_sentinel court_guard copper_sentinel ruin_scavenger silent_miner bell_keeper stele_bearer lampless_watchman ash_feather_hunter iron_mask_prisoner crag_burrower corrosion_wing blood_sac_crawler crimson_hunter corpse_dog bone_stitcher acid_beetle lantern_jelly abyss_stalker wreck_hermit'.split()
traditional=[['star_deer','floating_whale','crystal_butterfly','rock_shell','rift_hound','void_eel','lost_sentinel','court_guard','wendigo','wraith','coffin_revenant','werewolf','mimic','night_hag','drowner','shriek_wraith'],['crag_burrower','corrosion_wing','blood_sac_crawler','crimson_hunter','lantern_jelly','abyss_stalker','wreck_hermit','copper_sentinel','ruin_scavenger','silent_miner','bell_keeper','stele_bearer','corpse_dog','lampless_watchman','bone_stitcher','acid_beetle','ash_feather_hunter','iron_mask_prisoner','red_clad_ghost']]
fontpath='/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc'
def font(n):return ImageFont.truetype(fontpath,n)
def read(rel):return subprocess.check_output(['git','-C',str(REPO),'show',COMMIT+':'+prefix+rel])
def sha(b):return hashlib.sha256(b).hexdigest()
langbytes=read('lang/zh_cn.json');lang=json.loads(langbytes)
old=(ROOT/'model-resource-preview/render.py').read_text()
exec(old[old.index('def R('):old.index('def geom(')])
def T(v):
 m=np.eye(4);m[:3,3]=v;return m
def channel(frames,t,default):
 if not frames:return np.array(default,float)
 if isinstance(frames,list):return np.array(frames,float)
 if isinstance(frames,(int,float)):return np.array([frames]*3,float)
 pairs=[]
 for k,v in frames.items():
  if isinstance(v,dict):v=v.get('post',v.get('pre'))
  pairs.append((float(k),np.array(v,float)))
 pairs.sort(key=lambda p:p[0])
 if t<=pairs[0][0]:return pairs[0][1]
 if t>=pairs[-1][0]:return pairs[-1][1]
 for (a,x),(b,y) in zip(pairs,pairs[1:]):
  if a<=t<=b:return x+(y-x)*(t-a)/(b-a)
 raise ValueError(t)
def geometry(data,tex,clip={},t=0):
 desc=data['description'];tw=desc.get('texture_width',tex.width);th=desc.get('texture_height',tex.height)
 bones={b['name']:b for b in data['bones']};mats={}
 # Coordinate transform convention from repository lifecycle pose checker. Reflect
 # x in authored coordinates and restore it after hierarchical transforms for view.
 def bm(n):
  if n in mats:return mats[n]
  b=bones[n];pivot=np.array(b['pivot'],float)*[-1,1,1];ch=clip.get('bones',{}).get(n,{})
  r=(channel(ch.get('rotation'),t,[0,0,0])+np.array(b.get('rotation',[0,0,0])))*[-1,-1,1]
  p=channel(ch.get('position'),t,[0,0,0])*[-1,1,1];s=channel(ch.get('scale'),t,[1,1,1])
  local=T(p)@T(pivot)@transform(r,[0,0,0])@np.diag([*s,1])@T(-pivot)
  mats[n]=(bm(b['parent']) if b.get('parent') in bones else np.eye(4))@local;return mats[n]
 faces=[]
 for b in bones.values():
  for c in b.get('cubes',[]):
   o=np.array(c['origin'],float);x,y,z=map(float,c['size']);inf=c.get('inflate',0);lo=o-inf;hi=o+np.array([x,y,z])+inf
   p=np.array([[lo[0]+(hi[0]-lo[0])*bool(i&1),lo[1]+(hi[1]-lo[1])*bool(i&2),lo[2]+(hi[2]-lo[2])*bool(i&4),1] for i in range(8)])
   p[:,:3]*=[-1,1,1]
   m=bm(b['name'])@transform(np.array(c.get('rotation',[0,0,0]))*[-1,-1,1],np.array(c.get('pivot',b['pivot']))*[-1,1,1])
   p=(m@p.T).T[:,:3]*[-1,1,1];u,v=c['uv']
   quads=[([2,3,1,0],(u+z,v+z,x,y),.84),([7,6,4,5],(u+z+x+z,v+z,x,y),.73),([6,2,0,4],(u,v+z,z,y),.72),([3,7,5,1],(u+z+x,v+z,z,y),.90),([6,7,3,2],(u+z,v,x,z),1),([0,1,5,4],(u+z+x,v,x,z),.61)]
   for idx,uv,shade in quads:
    if uv[2]<=0 or uv[3]<=0:continue
    pos=p[idx];normal=np.cross(pos[1]-pos[0],pos[3]-pos[0]);norm=np.linalg.norm(normal)
    if norm==0:continue
    if np.dot(normal,pos.mean(axis=0)-p.mean(axis=0))<0:normal=-normal
    if c.get('mirror',b.get('mirror',False)):uv=(uv[0]+uv[2],uv[1],-uv[2],uv[3])
    faces.append((pos,normal/norm,uv,shade))
 return tex,tw,th,faces
def bounds(g,angle):
 rot=R(angle);pts=np.concatenate([p@rot.T for p,n,u,s in g[-1]])
 return pts.min(0),pts.max(0)
def panel(g,angle,w,h,scale=None,black=False):
 tex,tw,th,faces=g;rot=R(angle);ps=[(p@rot.T,n@rot.T,uv,shade) for p,n,uv,shade in faces]
 points=np.concatenate([p for p,n,uv,s in ps]);lo=points.min(0);hi=points.max(0);center=(lo+hi)/2
 actual=min((w-18)/max(hi[0]-lo[0],1e-5),(h-18)/max(hi[1]-lo[1],1e-5))
 sc=actual if scale is None else scale
 if sc>actual+1e-5:raise ValueError(('clipping',sc,actual,hi-lo))
 canvas=Image.new('RGBA',(w,h),(226,229,230,255) if black else (37,46,59,255))
 for p,n,uv,shade in sorted(ps,key=lambda a:a[0][:,2].mean()):
  if n[2]<=.0001:continue
  q=np.stack(((p[:,0]-center[0])*sc+w/2,-(p[:,1]-center[1])*sc+h/2),axis=1)
  l=max(0,math.floor(q[:,0].min()));rr=min(w,math.ceil(q[:,0].max())+1);t=max(0,math.floor(q[:,1].min()));bb=min(h,math.ceil(q[:,1].max())+1)
  if rr<=l or bb<=t:continue
  mat=np.stack((q[1]-q[0],q[3]-q[0]),axis=1)
  if abs(np.linalg.det(mat))<1e-5:continue
  inv=np.linalg.inv(mat);o=inv@np.array([l-q[0,0],t-q[0,1]]);u,v,uw,vh=uv;sx=tex.width/tw;sy=tex.height/th
  a,b=inv[0]*uw*sx;d,e=inv[1]*vh*sy
  tile=tex.transform((rr-l,bb-t),Image.Transform.AFFINE,(a,b,(u+uw*o[0])*sx,d,e,(v+vh*o[1])*sy),resample=Image.Resampling.NEAREST)
  alpha=tile.getchannel('A');mask=Image.new('L',tile.size);ImageDraw.Draw(mask).polygon([(float(X-l),float(Y-t)) for X,Y in q],fill=255)
  alpha=ImageChops.multiply(alpha,mask)
  if black:
   tile=Image.new('RGBA',tile.size,(10,10,10,255));alpha=alpha.point(lambda v:255 if v>0 else 0)
  elif shade!=1:tile=ImageEnhance.Brightness(tile.convert('RGB')).enhance(shade).convert('RGBA')
  tile.putalpha(alpha);canvas.alpha_composite(tile,(l,t))
 return canvas.convert('RGB')
def label(n):return lang.get('entity.riftstrata.'+n,n)
def header(im,title,subtitle):
 d=ImageDraw.Draw(im);d.text((18,8),title,font=font(29),fill='#e9eef3');d.text((18,46),subtitle,font=font(16),fill='#b4c4d4')
 return d
manifest={'commit':COMMIT,'language_sha256':sha(langbytes),'renderer_basis_sha256':sha(old.encode()),'scale':'authored GeckoLib coordinates, 16 model units=1 nominal block; no UUID runtime scale, no camera/shader/renderer effects','species':[]}
G={};A={};raw={}
for i,n in enumerate(names):
 paths=[f'geo/{n}.geo.json',f'textures/entity/{n}.png',f'animations/{n}.animation.json'];bs=list(map(read,paths));g=json.loads(bs[0])['minecraft:geometry'][0];tex=Image.open(io.BytesIO(bs[1])).convert('RGBA');clips=json.loads(bs[2])['animations']
 first=next(iter(clips));g0=geometry(g,tex,clips[first],0)
 # Use named primary ordinary movement when available, otherwise first independent clip.
 choices=[k for k in clips if k.split('.')[-1] in ('walk','move','fly','cruise','swim','bound','patrol','lurk')]
 move=choices[0] if choices else first
 key=clips[move];tm=key.get('animation_length',1)*.34
 ga=geometry(g,tex,key,tm);G[n]=g0;A[n]=ga
 lo,hi=bounds(g0,(0,0,0))
 manifest['species'].append({'issue':293+i,'id':n,'label':label(n),'assets':dict(zip(paths,map(sha,bs))),'pose':first,'movement':move,'movement_seconds':tm,'nominal_bounds':(hi-lo).tolist()})
 print(i+1,n,first,move,flush=True)
# Preserve exact original 16/19 ordering, enlarged detail views.
for idx,ls in enumerate(traditional,1):
 cw=330;ch=250;cols=4
 im=Image.new('RGB',(cols*cw,77+math.ceil(len(ls)/cols)*ch),'#18202b');d=header(im,f'{idx:02} · 万物有灵 · {len(ls)}种真实资源总览','离线真实geo/UV/贴图与首个动画姿态 · 每格自适应细节 · 非游戏画面')
 for i,n in enumerate(ls):
  x=i%cols*cw;y=77+i//cols*ch;d.text((x+12,y),label(n),font=font(20),fill='#e7eaf0');im.paste(panel(G[n],(12,150,0),cw-14,ch-40),(x+7,y+33))
 im.save(OUT/f'{idx:02}_总览_{len(ls)}种.png',optimize=False)
# 7 detailed plates of five rows, three fixed views plus movement keyframe. 
# All four views of one species share exact pixel/unit, maximum detail scale 12.0;
# exceptionally wide creatures are scaled down with explicit per-row bar.
angles=[(0,180,0),(0,90,0),(0,0,0),(12,150,0)]
for j in range(7):
 ns=names[j*5:j*5+5];w=344;h=256;lw=218
 im=Image.new('RGB',(lw+4*w,100+5*(h+13)),'#18202b');d=header(im,f'万物有灵 · 三视图与动作关键帧 {j+1}/7','同一行固定比例 · 名义1格=16模型单位 · 默认个体资源，不含运行时缩放/特效')
 for i,k in enumerate(['正面','侧面','背面','动作关键帧']):d.text((lw+i*w+12,76),k,font=font(17),fill='#d2deed')
 for i,n in enumerate(ns):
  y=100+i*(h+13);row=manifest['species'][j*5+i];d.text((15,y+18),f"#{row['issue']} {label(n)}",font=font(20),fill='#fafafa');d.text((15,y+56),n,font=font(14),fill='#b2c6dc')
  models=[G[n]]*3+[A[n]];scale=12
  for m,a in zip(models,angles):
   lo,hi=bounds(m,a);scale=min(scale,(w-36)/max(hi[0]-lo[0],.01),(h-24)/max(hi[1]-lo[1],.01))
  scale=math.floor(scale*10)/10
  d.text((15,y+91),f'{scale:.1f}px/单位',font=font(15),fill='#afc5d7')
  d.line((17,y+129,17+16*scale,y+129),fill='#e8c766',width=4);d.text((17,y+139),'1格标尺',font=font(14),fill='#e8c766')
  d.text((15,y+180),f"{row['movement_seconds']:.2f}s",font=font(16),fill='#afc5d7')
  for k,(m,a) in enumerate(zip(models,angles)):im.paste(panel(m,a,w-9,h,scale),(lw+k*w,y))
 im.save(OUT/f'{j+3:02}_三视图动作_{j+1:02}.png',optimize=False)
# Global common-scale black silhouette; all 35 same 1.6px/model unit.
# Distinct grouped plates below use a higher common scale per group.
w=420;h=218;cols=5;scale=1.6
im=Image.new('RGB',(cols*w,78+7*(h+36)),'#18202b');d=header(im,'35种 · 统一比例黑色剪影','所有个体相同1.6px/模型单位，1格25.6px · 侧面 · 默认资源体型，无现场缩放')
for i,n in enumerate(names):
 x=i%cols*w;y=78+i//cols*(h+36);d.text((x+12,y+2),f'#{293+i} {label(n)}',font=font(17),fill='#eee')
 im.paste(panel(G[n],(0,90,0),w-10,h,scale,True),(x+5,y+30))
 d.line((x+14,y+h+20,x+14+16*scale,y+h+20),fill='#a07f33',width=3)
im.save(OUT/'10_35种统一比例黑色剪影.png',optimize=False)
families=[('三个虫类',['crag_burrower','blood_sac_crawler','acid_beetle']),('三犬与狼人',['rift_hound','corpse_dog','werewolf','crimson_hunter']),('遗迹人形',['lost_sentinel','court_guard','copper_sentinel','silent_miner','bell_keeper','stele_bearer','lampless_watchman','ash_feather_hunter','iron_mask_prisoner']),('水鬼与尖啸',['drowner','shriek_wraith','wraith']),('鲸与鲨',['floating_whale','abyss_stalker','void_eel']),('异界两守卫',['lost_sentinel','court_guard']),('长夜人形',['wendigo','mimic','werewolf','coffin_revenant','red_clad_ghost','night_hag'])]
cw=240;ch=165;cols=9
im=Image.new('RGB',(cw*cols,80+len(families)*(ch+65)),'#18202b');d=header(im,'同类辨识 · 遮名黑色剪影','同组固定比例；仅保留编号供独立遮蔽名称判断，答案在 manifest.json；不同组比例各自标注')
for row,(title,ns) in enumerate(families):
 y=80+row*(ch+65);scale=10.
 for n in ns:
  lo,hi=bounds(G[n],(0,90,0));scale=min(scale,(cw-34)/max(hi[0]-lo[0],.01),(ch-25)/max(hi[1]-lo[1],.01))
 scale=math.floor(scale*10)/10;d.text((12,y),f'{title}  ·  {scale:.1f}px/单位',font=font(18),fill='#ddd')
 for i,n in enumerate(ns):
  x=i*cw;im.paste(panel(G[n],(0,90,0),cw-11,ch,scale,True),(x+5,y+30));d.text((x+10,y+ch+34),f'{293+names.index(n)}',font=font(15),fill='#eee')
im.save(OUT/'11_同类遮名辨识.png',optimize=False)
manifest['family_masks']=families
manifest['outputs']={p.name:sha(p.read_bytes()) for p in sorted(OUT.glob('*.png'))}
(OUT/'manifest.json').write_text(json.dumps(manifest,ensure_ascii=False,indent=2)+'\n')
print('PASS',len(names),len(manifest['outputs']),flush=True)
