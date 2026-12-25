"""Materialize the project's retained official Gradle dependencies; never starts JVMs."""
from pathlib import Path,PurePosixPath
from zipfile import ZipFile
import json,hashlib,os,shutil,tempfile,concurrent.futures,xml.etree.ElementTree as ET
from restore_toolchain import WORK,digest,GRADLE,get

ARCH=WORK/'archives'; HOME=WORK/'gradle-home'; MAVEN=WORK/'maven'
def safe_child(d,name):
    v=PurePosixPath(name)
    if v.is_absolute() or '..' in v.parts or '\\' in name or len(v.parts)==0:raise ValueError(name)
    p=d/v
    if not p.resolve().is_relative_to(d.resolve()):raise ValueError(name)
    return p

def checked(z,n,row,dest):
    need=row['sha256']; size=row.get('size',row.get('bytes'))
    if len(need)!=64 or size is None:raise ValueError(n)
    if dest.exists():
        if dest.stat().st_size!=size or digest(dest)!=need:raise ValueError('refusing to overwrite conflict: '+str(dest))
        return
    dest.parent.mkdir(parents=True,exist_ok=True)
    with tempfile.NamedTemporaryFile(dir=dest.parent,delete=False) as tmp:
        out=Path(tmp.name)
        try:
            with z.open(n) as f:shutil.copyfileobj(f,tmp)
            tmp.flush()
            if out.stat().st_size!=size or digest(out)!=need:raise ValueError('digest mismatch: '+n)
            out.replace(dest)
        finally: out.unlink(missing_ok=True)

def restore():
    used={}
    for name in ('forge-mcp_repo-renewable.zip','forge-maven_downloader-renewable.zip','forge-minecraft_repo-renewable.zip','forge-essential-userdev-seed.zip','public-maven-artifacts-r2.zip','forgegradle-6.0.54-public-marker-direct.zip',*(f.name for pattern in ('Riftstrata-ForgeGradle-Central-Offline-Ring*','public-forge-mirror*','forge-473-*') for f in sorted(ARCH.glob(pattern))),'p82-forge47.3-java17-exact-compile-classpath.zip','p82-forge-reobf-exact-inputs.zip'):
        with ZipFile(ARCH/name) as z:
            if len(set(z.namelist()))!=len(z.namelist()):raise ValueError('duplicate zip path')
            if 'TRANSFER-MANIFEST.json' in z.namelist():
                rows=json.loads(z.read('TRANSFER-MANIFEST.json'))
                for n,v in rows.items():
                    if not n.startswith('caches/forge_gradle/'):raise ValueError(n)
                    checked(z,n,v,safe_child(HOME,n))
            elif 'MAVEN-MANIFEST.json' in z.namelist():
                rows=json.loads(z.read('MAVEN-MANIFEST.json'))['artifacts']
                for n,v in rows.items():checked(z,n,v,safe_child(MAVEN,n.removeprefix('maven/')))
            elif name.startswith('p82-'):
                data=z.read('manifest.json');m=json.loads(data);rows=m if isinstance(m,list) else m['files'];root=WORK/('classpath' if isinstance(m,list) else 'mappings')
                known='3da3c68a1641ec1d4d1a09b982ff67105d0c527f65d8977180703189ad7d5e79' if isinstance(m,list) else '30eaf6590407a54457f687a8cefc8271eb8029b5039c4c5f1cc169892ecf3043'
                if hashlib.sha256(data).hexdigest()!=known:raise ValueError('p82 project pin failed')
                for v in rows:checked(z,v['path'],v,safe_child(root,v['path']))
                if isinstance(m,list):(root/'classpath.txt').write_text(':'.join(str(root/v['path']) for v in rows)+'\n')
            else:
                m=json.loads(z.read('manifest.json'))
                if isinstance(m,dict):
                    rows=m['files']
                    for n,v in rows.items():checked(z,n,v,safe_child(MAVEN,n.removeprefix('maven/')))
                else:
                    rows=m
                    for v in rows:
                        if 'maven_path' in v:p=v['maven_path'];n='public-maven/'+p
                        else:p=v['path'].removeprefix('maven/');n='maven/'+p
                        checked(z,n,v,safe_child(MAVEN,p))
            used[name]={'bytes':(ARCH/name).stat().st_size,'sha256':digest(ARCH/name),'entries':len(rows)}
    # Standard Gradle Wrapper computes its download directory using URL MD5 in radix 36.
    n=int.from_bytes(hashlib.md5(b'https://services.gradle.org/distributions/gradle-8.8-bin.zip').digest(),'big');key=''
    while n:n,r=divmod(n,36);key='0123456789abcdefghijklmnopqrstuvwxyz'[r]+key
    d=HOME/'wrapper/dists/gradle-8.8-bin'/key;d.mkdir(parents=True,exist_ok=True);p=d/'gradle-8.8-bin.zip';dist=WORK/p.name
    if digest(dist)!=GRADLE:raise ValueError('wrong wrapper distribution')
    if not p.exists():os.link(dist,p)
    # Wrapper deletes its zip only after a verified extraction. Keep the source archive.
    if digest(p)!=GRADLE:raise ValueError('staged wrapper distribution')
    # Forge's 8.0.4 and 6.0.5 dependencies declare dynamic ranges. Fetch the
    # upstream metadata as-is; do not replace or force the requested versions.
    expected={'org/apache/logging/log4j/log4j-api':('https://repo.maven.apache.org/maven2','2.11.2'),'org/apache/logging/log4j/log4j-core':('https://repo.maven.apache.org/maven2','2.11.2'),'cpw/mods/modlauncher':('https://maven.minecraftforge.net','10.0.9'),'net/jodah/typetools':('https://repo.maven.apache.org/maven2','0.6.3')}
    def metadata(entry):
        path,(origin,version)=entry;f=MAVEN/path/'maven-metadata.xml'
        if not f.is_file():get(origin+'/'+path+'/maven-metadata.xml',f)
        doc=ET.parse(f)
        if doc.findtext('groupId')+'.'+doc.findtext('artifactId')!=path.replace('/','.') or version not in [v.text for v in doc.findall('./versioning/versions/version')]:raise ValueError('metadata '+path)
        return [path,origin,digest(f)]
    with concurrent.futures.ThreadPoolExecutor(max_workers=4) as e:metadata_rows=sorted(e.map(metadata,expected.items()))
    (WORK/'dynamic-maven-metadata.json').write_text(json.dumps(metadata_rows,indent=2)+'\n')
    out=WORK/'cache-receipt.json';out.write_text(json.dumps(used,indent=2)+'\n')
    print('verified',len(used),'archives,',sum(a['entries'] for a in used.values()),'individual entries; receipt',digest(out),flush=True)

if __name__=='__main__':restore()
