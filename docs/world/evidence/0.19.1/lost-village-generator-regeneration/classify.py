"""Read-only comparator for regenerated resources, tracked corpus, and the pinned complete jar."""
import hashlib,io,json,struct,subprocess,sys,zipfile,zlib
from collections import Counter
from pathlib import Path
from PIL import Image
root,regen,out,jar=map(Path, sys.argv[1:]); src=root/'src/main/resources'
H=lambda b:hashlib.sha256(b).hexdigest()
a,b=({p.relative_to(o).as_posix():p for p in o.rglob('*') if p.is_file()} for o in (src,regen))
find={k:(a[k].read_bytes() if k in a else None,b[k].read_bytes() if k in b else None) for k in sorted(a.keys()|b.keys())}
def png_parts(data):
 pos=8;fixed=[];compressed=[]
 while pos<len(data):
  size=struct.unpack_from('>I',data,pos)[0]
  name=data[pos+4:pos+8];body=data[pos+8:pos+8+size]
  if name==b'IDAT':compressed.append(body)
  else:fixed.append((name,body))
  pos+=size+12
 assert pos==len(data)
 return fixed, b''.join(compressed)
changed=[];counts=Counter()
with zipfile.ZipFile(jar) as j:
 for p,(x,y) in find.items():
  if x==y:continue
  item={'path':p,'tracked_sha':H(x) if x else None,'regen_sha':H(y) if y else None}
  item['pre_patch_exact_jar_tracked_bytes']=x is not None and p in j.namelist() and j.read(p)==x
  if x is None: category='added'
  elif y is None: category='missing'
  elif p.endswith('.png'):
   p_old,c_old=png_parts(x);p_new,c_new=png_parts(y)
   with Image.open(io.BytesIO(x)) as before,Image.open(io.BytesIO(y)) as after:
    pixels=(before.mode,before.size,before.tobytes())==(after.mode,after.size,after.tobytes())
    non_data=p_old==p_new
    filters=zlib.decompress(c_old)==zlib.decompress(c_new)
    category='png_idat_encoding_only' if pixels and non_data else 'png_other'
    item.update(mode=before.mode,size=list(before.size),identical_native_pixels=pixels,identical_all_non_IDAT_chunks=non_data,identical_inflated_filter_stream=filters)
  elif p.endswith('.json'):
   j_old,j_new=json.loads(x),json.loads(y)
   same_order=json.dumps(j_old,ensure_ascii=False)==json.dumps(j_new,ensure_ascii=False)
   category='json_serialization_only' if same_order else 'json_other'
   item.update(identical_parsed_and_key_order=same_order)
  else: category='other'
  item['class']=category;changed.append(item);counts[category]+=1
 summary={'tracked':len(a),'regenerated':len(b),'categories':counts,'compared_to_pinned_complete_jar':sum(x['pre_patch_exact_jar_tracked_bytes'] for x in changed),'paths':changed}
 (out/'101-classified.json').write_text(json.dumps(summary,indent=2)+'\n')
 year=['path\tclass\ttracked_sha256\tgenerated_sha256']
 year.extend(f'{row["path"]}\t{row["class"]}\t{row["tracked_sha"]}\t{row["regen_sha"]}' for row in changed)
 (out/'101-classified.tsv').write_text('\n'.join(year)+'\n')
 print({k:v for k,v in summary.items() if k!='paths'})
 print('identical filtered PNG streams:',sum(c.get('identical_inflated_filter_stream',False) for c in changed))
