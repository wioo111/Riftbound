#!/usr/bin/env python3
"""Offline Forge/Mojmap build from a committed Riftstrata tree and pinned exported inputs.

This creates a candidate, not a release. No downloads, no Gradle cache writes, no game, no Git writes.
The optional --audit-* flags repackage independently supplied compilation artifacts and explicitly do
not attest that this invocation compiled the code. Use --audit only for reviewing an existing build.
"""
from __future__ import annotations
import argparse, hashlib, json, os, re, shutil, subprocess, sys, tarfile
from pathlib import Path, PurePosixPath
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED

RAW_MANIFEST='3da3c68a1641ec1d4d1a09b982ff67105d0c527f65d8977180703189ad7d5e79'
TOOL_MANIFEST='30eaf6590407a54457f687a8cefc8271eb8029b5039c4c5f1cc169892ecf3043'
GECKO_SHA='6a7b96faf47ff6f925a0934795a3a61fca098fb82881f5be5b48bb6e18ab4019'
GECKO_PATH='META-INF/jarjar/geckolib-forge-1.20.1-4.8.6.jar'

def digest(path: Path)->str:
    with path.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
def sha_bytes(data:bytes)->str:return hashlib.sha256(data).hexdigest()
def require(condition,message):
    if not condition:raise ValueError(message)
def git(repo,*args)->str:return subprocess.check_output(['git','-C',str(repo),*args],text=True).strip()
def pinned(path,expected,size=None):
    require(path.is_file() and (size is None or path.stat().st_size==size) and digest(path)==expected,f'Pinned input mismatch: {path}')
def run(cmd,cwd,log=None):
    if log is None:subprocess.run([str(x) for x in cmd],cwd=cwd,check=True)
    else:
        with log.open('w',encoding='utf8') as f:subprocess.run([str(x) for x in cmd],cwd=cwd,stdout=f,stderr=subprocess.STDOUT,check=True)

def verify_toolchain(bundle):
    raw=bundle/'compile/raw';tools=bundle/'compile/tools'
    pinned(raw/'manifest.json',RAW_MANIFEST);pinned(tools/'manifest.json',TOOL_MANIFEST)
    members=json.loads((raw/'manifest.json').read_bytes());mapping=json.loads((tools/'manifest.json').read_bytes())
    require(len(members)==mapping['lib_count']==114,'Unexpected dependency set')
    libs=[]
    for member in members:
        rel=PurePosixPath(member['path']);require(not rel.is_absolute() and '..' not in rel.parts,'Invalid manifest path')
        p=raw/member['path'];pinned(p,member['sha256'],member['bytes']);libs.append(p)
    # The Gradle-exported command specifies the exact inheritance library order.
    declared=[mapping['argv'][i+1] for i,x in enumerate(mapping['argv'][:-1]) if x=='--lib']
    require(declared==[r['path'] for r in members],'Renamer classpath order mismatch')
    for member in mapping['files']:
        pinned(tools/member['path'],member['sha256'],member['bytes'])
    return libs,tools/'renamer-2.0.4-all.jar',tools/'mappings.tsrg'

def export_tree(repo,rev,tree):
    # Git archive prevents mixing concurrent unstaged changes/worker outputs into a source build.
    paths=['src/main','gradle.properties','tools','licenses']
    tracked=git(repo,'ls-tree','-d','--name-only',rev,'art','src/generated/resources').splitlines()
    if 'art' in tracked:paths.append('art')
    if 'src/generated/resources' in tracked:paths.append('src/generated/resources')
    tree.mkdir()
    with subprocess.Popen(['git','-C',str(repo),'archive','--format=tar',rev,*paths],stdout=subprocess.PIPE) as p:
        with tarfile.open(fileobj=p.stdout,mode='r|') as tf:
            for member in tf:
                require(member.isfile() or member.isdir(),f'Unexpected source archive member: {member.name}')
                path=PurePosixPath(member.name);require(not path.is_absolute() and '..' not in path.parts,'Unsafe Git path')
                tf.extract(member,tree,filter='data')
        require(p.wait()==0,'git archive failed')

def files(root):
    return sorted((p for p in root.rglob('*') if p.is_file()),key=lambda p:p.relative_to(root).as_posix()) if root.exists() else []
def props(tree):
    return dict(line.split('=',1) for line in (tree/'gradle.properties').read_text('utf8').splitlines() if '=' in line and not line.lstrip().startswith('#'))
def source_inventory(tree):
    all_files=[]
    for path in ('src/main/java','src/main/resources','src/generated/resources'):
        all_files+=files(tree/path)
    all_files += [tree/'gradle.properties']
    rows={p.relative_to(tree).as_posix():digest(p) for p in all_files}
    return rows,sha_bytes(json.dumps(rows,sort_keys=True,separators=(',',':')).encode())

def write_member(z,name,data):
    info=ZipInfo(name,(1980,1,1,0,0,0));info.compress_type=ZIP_DEFLATED;info.create_system=0
    z.writestr(info,data)
def manifest(p):
    attrs={'Manifest-Version':'1.0','Specification-Title':p['mod_id'],'Specification-Vendor':p['mod_authors'],'Specification-Version':'1','Implementation-Title':p['mod_id'],'Implementation-Version':p['mod_version'],'Implementation-Vendor':p['mod_authors']}
    return ('\r\n'.join(f'{k}: {v}' for k,v in attrs.items())+'\r\n\r\n').encode()

def resource_payload(tree,p):
    result={'META-INF/MANIFEST.MF':manifest(p)};seen={x.casefold() for x in result}
    for root in (tree/'src/main/resources',tree/'src/generated/resources'):
        for f in files(root):
            name=f.relative_to(root).as_posix(); require(name.casefold() not in seen,f'Duplicate/case-conflicting resource: {name}');seen.add(name.casefold())
            require(not name.upper().startswith('META-INF/JARJAR/') and not name.endswith('.class'),f'Resource contains production packaging/class: {name}')
            data=f.read_bytes()
            if name in ('META-INF/mods.toml','pack.mcmeta'):
                text=re.sub(r'\$\{([A-Za-z_]+)\}',lambda m:p[m[1]],data.decode('utf8'));require('${' not in text,f'Unresolved template: {name}');data=text.encode()
            result[name]=data
    return result

def check_memory_floor():
    mem=Path('/proc/meminfo')
    if mem.is_file():
        avail=int(next(row.split()[1] for row in mem.read_text().splitlines() if row.startswith('MemAvailable:')))
        require(avail>=2*1024*1024,f'Offline build requires at least 2GiB currently available, found {avail//1024}MiB')

def build_classes(tree,out,jdk,libs,ren,map_file):
    check_memory_floor()
    src=files(tree/'src/main/java');src=[f for f in src if f.suffix=='.java'];require(src,'No production source')
    # javac @argfiles need quoted paths when the user places their checkout in a path with spaces.
    listing=out/'sources.txt';listing.write_text('\n'.join('"'+str(p).replace('\\','\\\\').replace('"','\\"')+'"' for p in src)+'\n','utf8')
    classes=out/'classes';classes.mkdir();mapped=out/'mapped.jar';remapped=out/'remapped.jar'
    run([jdk/'javac','-J-Xmx550m','-J-XX:ActiveProcessorCount=1','--release','17','-encoding','UTF-8','-proc:none','-cp',os.pathsep.join(map(str,libs)),'-d',classes,'@'+str(listing)],tree,out/'javac.log')
    with ZipFile(mapped,'x') as z:
        for f in files(classes):
            name=f.relative_to(classes).as_posix();require(name.endswith('.class'),f'Non-class javac output {name}');write_member(z,name,f.read_bytes())
    cmd=[jdk/'java','-Xmx420m','-XX:ActiveProcessorCount=1','-jar',ren,'--input',mapped,'--output',remapped,'--map',map_file,'--threads','1','--disable-abstract-param']
    for lib in libs:cmd+=['--lib',lib]
    check_memory_floor();run(cmd,tree,out/'remap.log')
    return classes,remapped

def check_runtime_symbols(jdk,tree,out,remapped):
    # Sentinels crossing vanilla inheritance and worldgen call references. The
    # previous wrong-direction map compiled but crashed the production client.
    checks=[('dev.riftstrata.client.RayRenderer',['-p'],'m_5523_(net.minecraft.world.entity.Entity',None),('dev.riftstrata.world.landforms.HydrothermalSeep',['-p','-c'],'BlockPos.m_123341_','BlockPos.getX:')]
    for cls,args,required,forbidden in checks:
        text=subprocess.check_output([str(jdk/'javap'),*args,'-classpath',str(remapped),cls],text=True)
        (out/(cls.rsplit('.',1)[-1]+'.javap.log')).write_text(text)
        require(required in text and (forbidden is None or forbidden not in text),f'Wrong runtime namespace or inheritance bridge: {cls}')

def make_thin(tree,out,classes,remapped,p):
    sys.path.insert(0,str(tree/'tools'));from release_payload_paths import is_denied
    expected={f.relative_to(classes).as_posix() for f in files(classes) if f.suffix=='.class'}
    require(expected and all(not is_denied(x) and 'Probe' not in PurePosixPath(x).name for x in expected),'Development fixture class in production inventory')
    res=resource_payload(tree,p)
    require(all(not is_denied(x) for x in res),'Development resource found')
    thin=out/'thin.jar'
    with ZipFile(remapped) as a:
        names=a.namelist();actual={x for x in names if x.endswith('.class')}
        require(len(names)==len(set(names)) and a.testzip() is None,'Invalid remap archive')
        require(actual==expected,'Mapped/remapped class sets differ')
        require(not set(res)&actual,'Class/resource conflict')
        with ZipFile(thin,'x') as z:
            # Manifest first, all other names sorted; no inherited baseline files or timestamps.
            write_member(z,'META-INF/MANIFEST.MF',res['META-INF/MANIFEST.MF']);del res['META-INF/MANIFEST.MF']
            for name in sorted(actual|res.keys()):write_member(z,name,a.read(name) if name in actual else res[name])
    with ZipFile(thin) as z:
        require(z.testzip() is None,'Corrupt thin JAR')
        require(set(z.namelist())==actual|res.keys()|{'META-INF/MANIFEST.MF'},'Thin payload differs from current source inventory')
    return thin,expected

def get_gecko(input_path,out):
    dst=out/'geckolib.jar'
    if digest(input_path)==GECKO_SHA:shutil.copy2(input_path,dst)
    else:
        with ZipFile(input_path) as f:data=f.read(GECKO_PATH)
        require(sha_bytes(data)==GECKO_SHA,'Untrusted embedded GeckoLib binary');dst.write_bytes(data)
    pinned(dst,GECKO_SHA);return dst

def checks(tree,out,classes,thin,full):
    run([sys.executable,'-B',tree/'tools/check_production_inputs.py',classes,thin],tree,out/'production-check.log')
    if full:
        # Equivalent checked scripts to verify_bosses.py, isolated source snapshot because check.py regenerates assets.
        for script,args in [('check.py',[thin]),('check_progression.py',[thin]),('check_wayfarer_journal.py',[thin]),('check_deer.py',[]),('check_moon.py',[thin])]:
            run([sys.executable,'-B',tree/'tools'/script,*args],tree,out/(script+'.log'))

def main():
    a=argparse.ArgumentParser(description=__doc__)
    for name in ('repo','bundle','jdk','dependency','out'):a.add_argument('--'+name,required=True,type=Path)
    a.add_argument('--revision',default='HEAD');a.add_argument('--full-checks',action='store_true')
    a.add_argument('--audit-classes',type=Path);a.add_argument('--audit-remapped',type=Path);a.add_argument('--audit-remapped-sha');a.add_argument('--audit-source-revision')
    opts=a.parse_args();repo=opts.repo.resolve();bundle=opts.bundle.resolve();jdk=opts.jdk.resolve()/'bin';out=opts.out.resolve()
    audit=any((opts.audit_classes,opts.audit_remapped,opts.audit_remapped_sha,opts.audit_source_revision))
    require(not audit or all((opts.audit_classes,opts.audit_remapped,opts.audit_remapped_sha,opts.audit_source_revision)),'Audit requires class directory, remapped archive, expected SHA and declared source commit')
    require(not out.exists(),'Refusing to overwrite output directory');out.mkdir(parents=True)
    tree=out/'source';rev=git(repo,'rev-parse',opts.revision+'^{commit}');require(not audit or rev==opts.audit_source_revision,'Audit source commit mismatch')
    java_version=subprocess.check_output([str(jdk/'java'),'-version'],stderr=subprocess.STDOUT,text=True);require(re.search(r'version "17(?:\.|\")',java_version) is not None,'JDK 17 required')
    # Official check_moon.py invokes javac/java through JAVA_HOME. Keep every
    # nested validation on the explicitly selected Java 17, not an absent or
    # unrelated system PATH installation.
    os.environ["JAVA_HOME"]=str(jdk.parent)
    os.environ["PATH"]=str(jdk)+os.pathsep+os.environ.get("PATH","")
    libs,ren,mapping=verify_toolchain(bundle);export_tree(repo,rev,tree);p=props(tree)
    require(p['minecraft_version']=='1.20.1' and p['forge_version']=='47.3.0' and p['mapping_channel']=='official' and p['mapping_version']=='1.20.1','Wrong pinned Minecraft/Forge/mapping profile')
    inventory,source_sha=source_inventory(tree);(out/'source-inventory.json').write_text(json.dumps(inventory,sort_keys=True,indent=2)+'\n')
    if audit:
        classes=opts.audit_classes.resolve();remapped=opts.audit_remapped.resolve();pinned(remapped,opts.audit_remapped_sha)
    else:classes,remapped=build_classes(tree,out,jdk,libs,ren,mapping)
    check_runtime_symbols(jdk,tree,out,remapped);thin,expected=make_thin(tree,out,classes,remapped,p);dep=get_gecko(opts.dependency.resolve(),out)
    full=opts.full_checks or not audit
    checks(tree,out,classes,thin,full)
    complete=out/f'riftstrata-{p["mod_version"]}-candidate-complete.jar'
    run([sys.executable,'-B',tree/'tools/package_riftstrata_single.py',thin,dep,tree/'licenses/McLib-MIT.txt',complete,'--version',p['mod_version'],'--input-sha256',digest(thin)],tree,out/'pack.log')
    receipt={'mode':'audit prebuilt (no compilation attestation)' if audit else 'compiled from pinned offline inputs','source_commit':rev,'source_inventory_sha256':source_sha,'class_count':len(expected),'java':java_version.strip(),'classpath_manifest_sha256':RAW_MANIFEST,'remapping_manifest_sha256':TOOL_MANIFEST,'remapped_sha256':digest(remapped),'thin_sha256':digest(thin),'complete_sha256':digest(complete),'complete_bytes':complete.stat().st_size,'candidate_only':True,'full_checks':full}
    (out/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n');print(json.dumps(receipt,indent=2))
if __name__=='__main__':
    try:main()
    except (ValueError,OSError,subprocess.CalledProcessError,KeyError) as exc:raise SystemExit(f'Offline build rejected: {exc}')
