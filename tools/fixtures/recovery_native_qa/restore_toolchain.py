"""Cloud-only dependency acquisition. Does not run Gradle, Java, Minecraft, or a system installer."""
from __future__ import annotations

import argparse, concurrent.futures, hashlib, json, re, subprocess, tempfile
from pathlib import Path
from zipfile import ZipFile

ROOT=Path(__file__).resolve().parents[3]
WORK=ROOT/'.local'/'recovery-toolchain'
FORGE='https://maven.minecraftforge.net/net/minecraftforge'
GECKO='geckolib-forge-1.20.1-4.8.6.jar'
GECKO512='48492c749e3ef4ed12ee4211430e51b67c4aa05ac022fe18b498686769b430b2de925966b6739d6f277fa8c25dc92028892e4e4259d90f1816ce1415cd37113e'
GRADLE='a4b4158601f8636cdeeab09bd76afb640030bb5b144aafe261a5e8af027dc612'
RENAMER='86a5c5d35b87e19c3ea99ffdc6d8e12b2bca3067a646a40a9fd91b6dc0d9376c'

def digest(f,algo='sha256'):
    with f.open('rb') as src: return hashlib.file_digest(src,algo).hexdigest()

def get(url,f,expected=None,algo='sha256'):
    if not url.startswith('https://'): raise ValueError(url)
    if expected and f.exists() and digest(f,algo)==expected: return f
    f.parent.mkdir(parents=True,exist_ok=True)
    with tempfile.NamedTemporaryFile(dir=f.parent,delete=False) as out: tmp=Path(out.name)
    try:
        subprocess.run(['curl','-fsSL','--proto','=https','--proto-redir','=https','--connect-timeout','15','--max-time','220','--retry','2','--output',str(tmp),url],check=True)
        if expected and digest(tmp,algo)!=expected: raise ValueError(f'{url}: unexpected {algo}')
        tmp.replace(f)
    finally: tmp.unlink(missing_ok=True)
    return f

def lock_file(p): return {'file':p.name,'bytes':p.stat().st_size,'sha256':digest(p)}

def jdk():
    import tarfile
    archived=WORK/'archives'
    name='OpenJDK17U-jdk_x64_linux_hotspot_17.0.21.1_2.tar.gz'
    manifest=json.loads((archived/'public-toolchain-part-manifest.json').read_bytes())
    row=next(r for r in manifest if r['name']==name)
    expected='0b0ac5eab6db6abaec68c9913bcddb31321e5da411c45073d520d9c125e6f7b4'
    if row['sha256']!=expected or len(row['parts'])!=10:raise ValueError('unexpected recovery manifest')
    tar=WORK/name
    if not tar.exists() or digest(tar)!=expected:
        with tempfile.NamedTemporaryFile(dir=WORK,delete=False) as f:
            tmp=Path(f.name)
            try:
                for i,part in enumerate(row['parts']):
                    chunk=f"{name}.part{i:02d}"
                    if part['file']!=chunk+'.zip' or part['member']!=chunk:raise ValueError(chunk)
                    with ZipFile(archived/part['file']) as z:
                        if z.namelist()!=[chunk]:raise ValueError(chunk)
                        b=z.read(chunk)
                        if len(b)!=part['bytes'] or hashlib.sha256(b).hexdigest()!=part['sha256']:raise ValueError(chunk)
                        f.write(b)
                f.flush()
                if tmp.stat().st_size!=row['size'] or digest(tmp)!=expected:raise ValueError('full JDK SHA mismatch')
                tmp.replace(tar)
            finally: tmp.unlink(missing_ok=True)
    dest=WORK/'temurin'; dest.mkdir(exist_ok=True)
    with tarfile.open(tar,'r:gz') as source:source.extractall(dest,filter='data')
    h,=dest.glob('*/bin/javac');home=h.parents[1]
    if 'JAVA_VERSION="17.0.21.1"' not in (home/'release').read_text():raise ValueError('unexpected JDK major/patch')
    return {**lock_file(tar),'java_home':str(home),'verified_zip_parts':10, 'vendor':'Eclipse Adoptium'}

def gradle():
    prop=(ROOT/'gradle/wrapper/gradle-wrapper.properties').read_text()
    if ('distributionSha256Sum='+GRADLE) not in prop:raise ValueError('wrapper pin differs')
    p=get('https://downloads.gradle.org/distributions/gradle-8.8-bin.zip',WORK/'gradle-8.8-bin.zip',GRADLE)
    return lock_file(p)

def gecko():
    p=ROOT/'libs'/GECKO;p.parent.mkdir(exist_ok=True)
    jar=ROOT/'artifacts/riftstrata-0.19.1-complete.jar'
    with ZipFile(jar) as z:b=z.read('META-INF/jarjar/'+GECKO)
    if hashlib.sha512(b).hexdigest()!=GECKO512:raise ValueError('embedded GeckoLib differs from upstream pinned SHA512')
    if p.exists() and digest(p,'sha512')!=GECKO512:raise ValueError('will not overwrite a different developer dependency')
    if not p.exists():p.write_bytes(b)
    return {**lock_file(p),'sha512':GECKO512,'provenance':jar.name+'!META-INF/jarjar/'+GECKO}

def forge():
    version='1.20.1-47.3.0';file='forge-'+version+'-installer.jar';url=f'{FORGE}/forge/{version}/{file}'
    s=get(url+'.sha1',WORK/(file+'.sha1')).read_text().strip().lower()
    if not re.fullmatch('[0-9a-f]{40}',s):raise ValueError('bad upstream digest')
    p=get(url,WORK/file,s,'sha1')
    with ZipFile(p) as z:
        pr=json.loads(z.read('install_profile.json'));v=json.loads(z.read('version.json'))
        if pr['minecraft']!='1.20.1' or pr['version']!=v['id'] or '47.3.0' not in v['id']:raise ValueError('unexpected Forge installer metadata')
    return {**lock_file(p),'official_sha1':s,'version_id':v['id']}

def renamer():
    p=get(f'{FORGE}/renamer/2.0.4/renamer-2.0.4-all.jar',WORK/'renamer-2.0.4-all.jar',RENAMER)
    return lock_file(p)

if __name__=='__main__':
    jobs={f.__name__:f for f in (jdk,gradle,gecko,forge,renamer)}
    a=argparse.ArgumentParser();a.add_argument('jobs',nargs='+',choices=jobs);sel=a.parse_args().jobs
    WORK.mkdir(parents=True,exist_ok=True);bad=False
    with concurrent.futures.ThreadPoolExecutor(max_workers=4) as ex:
        pending={ex.submit(jobs[k]):k for k in sel}
        for f in concurrent.futures.as_completed(pending):
            k=pending[f]
            try:
                result=f.result()
                (WORK/(k+'-receipt.json')).write_text(json.dumps(result,indent=2)+'\n')
                print(k+' VERIFIED '+json.dumps(result),flush=True)
            except Exception as err: print(k+' NOT READY '+str(err),flush=True);bad=True
    raise SystemExit(1 if bad else 0)
