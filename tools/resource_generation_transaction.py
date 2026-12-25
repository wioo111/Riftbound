"""Protect the previous production resource tree during an all-generator run.

The generators intentionally own resource writes. Run in an isolated
worktree, not concurrently with another resource author. A failed run restores
all pre-existing bytes; newly created files are listed, not deleted. On a
successful run, preserve byte-identical semantic JSON and smaller equivalent
PNG images without masking actual assets or gameplay changes.
"""
from pathlib import Path
from contextlib import contextmanager
import io,json,shutil,struct,tempfile

def unique_pairs(pairs):
    out={}
    for key,value in pairs:
        if key in out:raise ValueError('duplicate JSON key: '+key)
        out[key]=value
    return out

def same_json(a,b):
    return json.loads(a.decode('utf-8-sig'),object_pairs_hook=unique_pairs)==json.loads(b.decode('utf-8-sig'),object_pairs_hook=unique_pairs)

def png_non_idat(data):
    if data[:8]!=b'\x89PNG\r\n\x1a\n':raise ValueError('not PNG')
    records=[];p=8
    while p+12<=len(data):
        n=struct.unpack('>I',data[p:p+4])[0];end=p+12+n
        if end>len(data):raise ValueError('truncated PNG record')
        k=data[p+4:p+8]
        if k!=b'IDAT':records.append(data[p:end])
        p=end
        if k==b'IEND':break
    if p!=len(data) or not records or records[-1][4:8]!=b'IEND':raise ValueError('invalid PNG tail')
    return records

def same_png(a,b):
    if png_non_idat(a)!=png_non_idat(b):return False
    from PIL import Image
    with Image.open(io.BytesIO(a)) as x, Image.open(io.BytesIO(b)) as y:
        return x.mode==y.mode and x.size==y.size and x.tobytes()==y.tobytes()

@contextmanager
def resource_transaction(resources):
    resources=Path(resources).resolve()
    with tempfile.TemporaryDirectory(prefix='riftstrata-resource-') as tmp:
        old=Path(tmp)/'original';shutil.copytree(resources,old)
        initial={p.relative_to(old) for p in old.rglob('*') if p.is_file()}
        try:yield
        except BaseException:
            recovered=0
            for rel in initial:
                src=old/rel;dst=resources/rel
                if not dst.exists() or src.read_bytes()!=dst.read_bytes():
                    dst.parent.mkdir(parents=True,exist_ok=True);shutil.copyfile(src,dst);recovered+=1
            new={p.relative_to(resources) for p in resources.rglob('*') if p.is_file()}-initial
            print('Resource generator failed; restored',recovered,'pre-existing resources; newly created files (not deleted):',sorted(map(str,new)))
            raise
        else:
            kept=0
            for rel in initial:
                if rel.suffix not in ('.json','.png'):continue
                src=old/rel;dst=resources/rel
                if not dst.is_file():continue
                a,b=src.read_bytes(),dst.read_bytes()
                if a==b:continue
                try: equivalent=same_json(a,b) if rel.suffix=='.json' else len(a)<=len(b) and same_png(a,b)
                except (ValueError,OSError,ImportError):equivalent=False
                if equivalent:dst.write_bytes(a);kept+=1
            print('Preserved exact existing bytes of',kept,'semantically identical resources')
