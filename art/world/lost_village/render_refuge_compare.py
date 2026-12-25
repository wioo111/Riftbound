"""Independent before/after actual occupied-voxel views from identical refuge path eye."""
import subprocess,types
from pathlib import Path
import numpy as np
from PIL import Image,ImageDraw,ImageFont
import scene as current
P=Path(__file__).resolve().parent
old=types.ModuleType('old_source');old.__file__=str(P/'scene.py')
old_sha='fa366ca1'
exec(compile(subprocess.check_output(['git','show',old_sha+':art/world/lost_village/scene.py'],cwd=P),old_sha,'exec'),old.__dict__)
# Reuse exactly the source camera/color implementation without executing its
# unrelated board writes; this file creates only the two identical-yaw pairs.
render=(P/'render_source.py').read_text()
namespace=dict(np=np,Image=Image)
exec(render[render.index('def color('):render.index('colors=np.array')],namespace)
exec(render[render.index('def camera('):render.index('views=[')],namespace)
font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',20)
small=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',14)
board=Image.new('RGB',(1280,810),(25,30,31));d=ImageDraw.Draw(board)
d.text((22,12),'REFUGE / SAME NATIVE SOURCE STAND, TWO ACTUAL USE AREAS',font=font,fill=(235,223,196))
pairs=[('Sleeping corner', (98.5,16.62,76.5),(88.5,15.9,77.5)),('Ration shelves', (98.5,16.62,76.5),(101.5,15.9,77.5))]
for i,(label,eye,target)in enumerate(pairs):
 for j,scene in enumerate((old,current)):
  namespace.update(s=scene,colors=np.array([namespace['color'](n)for n in scene.palette],dtype=np.uint8))
  pic=namespace['camera'](eye,target,600,340)
  x=22+j*620;y=44+i*370;board.paste(pic,(x,y))
  d.text((x,y+343),('PREVIOUS'if j==0 else'REVISED')+' / '+label,font=small,fill=(220,212,196))
d.text((22,786),'Both pairs use identical exact source eye and target, approximate full-block palette; client lighting and non-cube geometry not measured.',font=small,fill=(182,190,180))
board.save(P/'source-refuge-before-after.png')
print('REFUGE SOURCE EYES',old_sha,current.V.shape)
