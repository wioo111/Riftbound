from pathlib import Path
import hashlib,json,re
from PIL import Image
root=Path(__file__).resolve().parent.parent
sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
def manifest(a):return {str(p.relative_to(a)):sha(p) for p in a.rglob('*') if p.is_file() and p.name!='session.lock'}
def sig(d):return hashlib.sha256(repr(sorted(d.items())).encode()).hexdigest()
info=json.loads((root/'inputs-receipt.json').read_text());assert sig(manifest(Path(info['source'])))==info['source_sha'];assert sig(manifest(Path(info['playback_copy'])))==info['playback_sha']
files=('alpha-base','wraith','wraith-light','alpha-white-base')
images=[Image.open(root/'screenshots'/(f+'.png')).convert('RGB') for f in files]
points=[(622,410),(630,410),(620,427),(624,427),(630,441),(620,451),(624,455)]
samples=[dict(position=list(p),rgb=dict(zip(files,[im.getpixel(p) for im in images]))) for p in points]
s=(root/'client-console.log').read_text();species=['温迪戈','棺甲亡灵','水鬼','尖啸亡灵','虚灵']
assert all('召唤了新的'+x in s and '杀死了'+x in s for x in species)
assert 'All dimensions are saved' in s and all(f'/'+d in s for d in ['minecraft:overworld','riftstrata:far_rift','minecraft:the_nether','minecraft:the_end'])
assert 'java exit 0' in (root/'driver-session.log').read_text()
print(json.dumps({'production':info['exact_production'],'origin':info['source_sha'],'copied_parent':info['playback_sha'],'source_unchanged':True,'image_samples':samples,'frames':files,'registered_and_cleanup':species,'actual_four_dimensions':True,'java_exit':0},ensure_ascii=False,indent=2))
