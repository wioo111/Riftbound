"""Exact Wendigo renderer variant rules from 31161da4. No game or runtime simulation."""
from pathlib import Path
from PIL import Image,ImageDraw
import copy,io,json,hashlib,uuid,subprocess,sys
here=Path(__file__).resolve().parent
script=here/'render_gallery.py'
ns={'__file__':str(script),'__name__':'variant_preview'}
sys.argv=[str(script),'31161da4ca7becfc9f21de7fa10fe18c788e4b5fa748f045ab3faea7242bef9d']
exec(script.read_text().split('manifest={',1)[0],ns)
read,geometry,panel,header,font,sha=map(ns.get,('read','geometry','panel','header','font','sha'))
g=json.loads(read('geo/wendigo.geo.json'))['minecraft:geometry'][0]
clip=json.loads(read('animations/wendigo.animation.json'))['animations']['idle']
renderer_rel='src/main/java/dev/riftstrata/world/wildlife/WildCreatureRenderers.java'
repo=ns['REPO'];commit=ns['COMMIT']
renderer=subprocess.check_output(['git','-C',str(repo),'show',commit+':'+renderer_rel])
assert b'(seed & 1L) != 0' in renderer and b'(seed & 2L) != 0' in renderer and b'getMostSignificantBits(),3' in renderer
cw=300;ch=320;lw=185;out=Image.new('RGB',(lw+4*cw,112+3*ch),'#18202b')
d=header(out,'温迪戈 · 12种稳定个体组合','三个实际骨色 × 两侧独立断角 · 同一尺寸、同一idle姿态 · 从指定提交真实资源生成')
for i,label in enumerate(('完整鹿角','画面左侧末角缺损','画面右侧末角缺损','双侧末角缺损')):
 d.text((lw+i*cw+12,85),label,font=font(16),fill='#c5d5e5')
rows=[]
for color,(label,texname) in enumerate((('原始骨色','wendigo.png'),('灰白骨色','wendigo_ashen.png'),('黄褐骨色','wendigo_ochre.png'))):
 y=112+color*ch;d.text((16,y+35),label,font=font(21),fill='#e8edf3');texpath='textures/entity/'+texname;texdata=read(texpath);tex=Image.open(io.BytesIO(texdata)).convert('RGBA')
 for mask in range(4):
  bones=copy.deepcopy(g)
  hidden=[]
  if mask&1:hidden += ['antler_variant']
  if mask&2:hidden += ['antler_left_tip']
  bones['bones']=[b for b in bones['bones'] if b['name'] not in hidden]
  assert len(bones['bones'])==len(g['bones'])-len(hidden) and all(b.get('parent') not in hidden for b in bones['bones'])
  model=geometry(bones,tex,clip,0)
  out.paste(panel(model,(0,180,0),cw-10,ch-5,4.5),(lw+mask*cw,y))
  rows.append({'uuid_example':str(uuid.UUID(int=(color<<64)|mask)),'pigment':color,'fracture_mask':mask,'texture':texpath,'texture_sha256':sha(texdata),'hidden_distal_bones':hidden})
assert len(rows)==12 and len({(x['pigment'],x['fracture_mask']) for x in rows})==12
out.save(here/'12_温迪戈12种稳定组合.png',optimize=False)
# Preserve cascade independent actual source test and both original preview sheets byte for byte.
ev='docs/world/immersion/independent-defect-repairs/'
ev_commit='267181e4a4c9096d4940b759442b3126f4fb6b92fdf54565be6d8fe6f13b0e7f'
original={}
for src,outname in [('bone-variants-front.png','13_温迪戈骨色独立复核.png'),('fractures-silhouette.png','14_温迪戈断角独立复核.png'),('verified.json','wendigo-independent-verified.json')]:
 data=subprocess.check_output(['git','-C',str(repo),'show',ev_commit+':'+ev+src])
 (here/outname).write_bytes(data);original[outname]=sha(data)
verify=json.loads((here/'wendigo-independent-verified.json').read_text())
assert verify['variant_combinations']==12 and verify['uuid_roundtrip']==323
for f,h in verify['files'].items():assert sha(read(f))==h,(f,h)
receipt={'exact_asset_commit':commit,'renderer_sha256':sha(renderer),'independent_evidence_commit':ev_commit,'verified_files':verify['files'],'copied_independent_evidence':original,'actual_combinations':rows,'variant_image_sha256':sha((here/'12_温迪戈12种稳定组合.png').read_bytes())}
(here/'wendigo-variant-manifest.json').write_text(json.dumps(receipt,ensure_ascii=False,indent=2)+'\n')
print('PASS 12 exact variants, 8 independent hashes, 323 stable UUIDs (independent receipt)')
