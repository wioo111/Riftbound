"""Restore exact stock Linux Forge graphics runtime from authorized archives, without starting Java."""
from pathlib import Path
from concurrent.futures import ThreadPoolExecutor
import hashlib,json,os,re,shutil,zipfile
from restore_toolchain import WORK,digest,get
D=WORK/'client-runtime'; L=D/'libraries'; A=WORK/'archives'; MC='1.20.1'; F=MC+'-47.3.0'; V=MC+'-20230612.114412'
PINS={'linux-client-core1.zip':'0c187968e5338c7fa7d0cd9f2fd18025c906c9170a9dec4f5bf773c83748fee9','linux-client-core2-srg.zip':'0e1c35a8988a7a3b4c4b8fc3054d8a4f88f1793cd3a8e028d52c6707e2a5310f','linux-client-core3-extra.zip':'407775c32b685194da199fe32108df9285737e4cfbb60d26c3cf7a5b91a9d749'}
def write(p,b):
    assert p.resolve().is_relative_to(D.resolve())and not p.is_symlink();p.parent.mkdir(parents=True,exist_ok=True)
    if p.exists():assert p.read_bytes()==b
    else:
        with p.open('xb')as fd:fd.write(b)
def linked(p,src,sha):
    assert not p.is_symlink() and digest(src,'sha1')==sha
    p.parent.mkdir(parents=True,exist_ok=True)
    if p.exists():assert digest(p,'sha1')==sha
    else:os.link(src,p)
def eligible(r):
    if 'rules'not in r:return True
    ok=False
    for rule in r['rules']:
        if set(rule)-{'os','action'}:raise ValueError('unsupported platform rule')
        if rule.get('os',{}).get('name','linux')=='linux'and rule.get('os',{}).get('arch','x86_64')in('amd64','x86_64'):ok=rule['action']=='allow'
    return ok
def main():
    assert shutil.disk_usage(WORK).free>5.15*1024**3;D.mkdir(exist_ok=True)
    with zipfile.ZipFile(WORK/f'forge-{F}-installer.jar')as z:profile=json.loads(z.read('install_profile.json'));forge=json.loads(z.read('version.json'))
    derived={f'libraries/net/minecraftforge/forge/{F}/forge-{F}-client.jar':profile['data']['PATCHED_SHA']['client'].strip("'"),f'libraries/net/minecraft/client/{V}/client-{V}-extra.jar':profile['data']['MC_EXTRA_SHA']['client'].strip("'"),f'libraries/net/minecraft/client/{V}/client-{V}-srg.jar':'3c8aa19b710a3a68f721210eb69b74594d13e218'}
    for n,pin in PINS.items():
        src=A/n;assert digest(src)==pin
        with zipfile.ZipFile(src)as z:
            m=json.loads(z.read('manifest.json'));assert set(z.namelist())==set(m)|{'manifest.json'}and len(z.namelist())==len(set(z.namelist()))
            for key,h in m.items():
                b=z.read(key);assert hashlib.sha256(b).hexdigest()==h['sha256']and len(b)==h['bytes']
                if key in derived:assert hashlib.sha1(b).hexdigest()==derived[key]
                write(D/key,b)
    mc=json.loads((D/'metadata/1.20.1-version.json').read_bytes());assert digest(D/'assets/indexes/5.json','sha1')==mc['assetIndex']['sha1']
    alllibs=forge['libraries']+mc['libraries'];libspec={l['downloads']['artifact']['path']:l['downloads']['artifact']for l in alllibs+profile['libraries']if l.get('downloads',{}).get('artifact')}
    index={}
    for folder in (WORK/'forge-runtime/libraries',WORK/'maven',WORK/'gradle-home/caches/forge_gradle/maven_downloader',WORK/'gradle-home/caches/modules-2/files-2.1'):
        for f in folder.rglob('*.jar'):index.setdefault(f.name,[]).append(f)
    cp=[]
    for lib in alllibs:
        if not eligible(lib):continue
        art=lib['downloads']['artifact'];key=art['path'];dest=L/key
        if not dest.exists():
            same=next((f for f in index.get(dest.name,[])if digest(f,'sha1')==art['sha1']),None)
            if same:linked(dest,same,art['sha1'])
            else:get(art['url'],dest,art['sha1'],'sha1')
        assert digest(dest,'sha1')==art['sha1']
        if key not in cp:cp.append(key)
    for q in ('net/minecraftforge/forge/'+F+'/forge-'+F+'-universal.jar',*[f'net/minecraftforge/{n}/{F}/{n}-{F}.jar'for n in ('fmlcore','javafmllanguage','lowcodelanguage','mclanguage')]):
        linked(L/q,WORK/'forge-runtime/libraries'/q,libspec[q]['sha1'])
    vanilla=WORK/'gradle-home/caches/forge_gradle/minecraft_repo/versions/1.20.1/client.jar';vname='1.20.1-forge-47.3.0';dest=D/'versions'/vname/(vname+'.jar');linked(dest,vanilla,mc['downloads']['client']['sha1'])
    (D/'client-classpath.json').write_text(json.dumps(cp,indent=2)+'\n');write(D/'metadata/forge-version.json',json.dumps(forge).encode())
    obj=json.loads((D/'assets/indexes/5.json').read_text())['objects']
    # Visual-only input surface. Do not obtain recordings or music; all mod assets remain in the unmodified candidate.
    subset={k:v for k,v in obj.items()if (k.startswith('minecraft/textures/gui/title/background/panorama_') and k.endswith('.png')) or k.startswith('minecraft/font/') or k in('minecraft/lang/zh_cn.json','minecraft/lang/en_us.json','minecraft/sounds.json')or(k.startswith('icons/')and k.endswith('.png')and '/snapshot/'not in k)}
    def fetch(kv):
        k,a=kv.items()if isinstance(kv,dict)else kv;h=a['hash'];assert re.fullmatch('[0-9a-f]{40}',h)
        p=D/'assets/objects'/h[:2]/h;get('https://resources.download.minecraft.net/'+h[:2]+'/'+h,p,h,'sha1');assert p.stat().st_size==a['size'];return k,digest(p)
    # Pre-write runtime readiness; completing visual objects can be retried independently.
    rec=dict(platform='Linux x86_64',minecraft=MC,forge=F,archives=PINS,derived=derived,classpathEntries=len(cp),orderedClasspathSHA=digest(D/'client-classpath.json'),minecraftClientSHA=digest(dest),graphicsOnly=True,audioRecordsFetched=False,visualRequests=list(subset),visual={},notes='No Java or game launched; SRG intermediate matches historical archive, no official SRG output digest exposed.')
    (D/'client-runtime-receipt.json').write_text(json.dumps(rec,indent=2)+'\n')
    with ThreadPoolExecutor(max_workers=4)as ex:rec['visual']=dict(ex.map(fetch,subset.items()))
    (D/'client-runtime-receipt.json').write_text(json.dumps(rec,indent=2)+'\n');print(len(cp),'official client classpath entries;',len(rec['visual']),'visual/metadata objects verified;',digest(D/'client-runtime-receipt.json'))
if __name__=='__main__':main()
