"""Recompress a verified production JAR without changing the source tree.
Build-only requirements: pyoxipng 9.1.1, Pillow. Run before package_riftstrata_single.py.
"""
import io, json, sys, re, zipfile, copy, zlib, hashlib
from pathlib import Path
import oxipng
from PIL import Image

def pixels(data):
    with Image.open(io.BytesIO(data)) as image:
        return image.size, image.convert('RGBA').tobytes()

def compact(data):
    # Keep all strings (including whitespace inside strings) and number tokens verbatim.
    return re.sub(rb'"(?:[^"\\]|\\.)*"|[ \t\r\n]+',
                  lambda m: m[0] if m[0].startswith(b'"') else b'',data)

def check(ok,name):
    if not ok: raise ValueError(name)

def pack(source,out):
    counts={'png':0,'json':0}
    with zipfile.ZipFile(source) as src,zipfile.ZipFile(out,'x',compression=zipfile.ZIP_DEFLATED) as dst:
        check(len(src.namelist())==len(set(src.namelist())), 'duplicate names')
        for info in src.infolist():
            name=info.filename
            data=src.read(name)
            if name.endswith('.png'):
                candidate=oxipng.optimize_from_memory(data,level=4,optimize_alpha=False)
                if len(zlib.compress(candidate,9))<len(zlib.compress(data,9)):
                    data=candidate
                    counts['png']+=1
            elif name.endswith('.json') and name.startswith(('assets/','data/')):
                candidate=compact(data)
                if len(zlib.compress(candidate,9))<len(zlib.compress(data,9)):
                    data=candidate
                    counts['json']+=1
            dst.writestr(copy.copy(info),data,compresslevel=9)
    with zipfile.ZipFile(source) as src,zipfile.ZipFile(out) as dst:
        check(src.namelist()==dst.namelist() and dst.testzip() is None,'archive')
        for name in src.namelist():
            a,b=src.read(name),dst.read(name)
            if a==b: continue
            if name.endswith('.png'): check(pixels(a)==pixels(b),name)
            elif name.endswith('.json'): check(compact(a)==b and json.loads(a)==json.loads(b),name)
            else: raise ValueError(name)
    print('Verified',counts,'bytes',source.stat().st_size,'->',out.stat().st_size)
    print(hashlib.sha256(out.read_bytes()).hexdigest())

if __name__=='__main__':
    pack(*map(Path,sys.argv[1:]))
