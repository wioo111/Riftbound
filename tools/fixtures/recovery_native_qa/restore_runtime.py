"""Rehydrate the cloud-only native Forge server, without deploying or running any game."""
import hashlib,json,re
from pathlib import Path,PurePosixPath
from zipfile import ZipFile
from restore_toolchain import WORK,digest
BUNDLES={'forge-47.3.0-existing-runtime-linux-args.zip':'d543c4240aed2cebd978e9f8aac978954a9ab2f3344b26c70e085ea8e186fa2e','forge-47.3.0-dynamic-server-libs.zip':'288e46881ba8292725a9e6fbab35f49bb21c4f1c6dfcead001fee8f3e7e07651'}
FORGE='1.20.1-47.3.0';SRG='libraries/net/minecraft/server/1.20.1-20230612.114412/server-1.20.1-20230612.114412-srg.jar'
def main():
    dest=WORK/'forge-runtime';dest.mkdir(exist_ok=True);rec={}
    installer=WORK/f'forge-{FORGE}-installer.jar'
    if digest(installer)!='6018abce95cc058768e365865fd7cf3bd31b5c553231daf885dc385fcd6d875a':raise ValueError('different installer')
    with ZipFile(installer) as z:
        profile=json.loads(z.read('install_profile.json'));ver=json.loads(z.read('version.json'));args=z.read('data/unix_args.txt')
    vd=WORK/'gradle-home/caches/forge_gradle/minecraft_repo/versions/1.20.1/version.json'
    if digest(vd,'sha1')!='7d22ec1fc932b4fcd0606ad7d076e47c31bb98c9':raise ValueError('different MC descriptor')
    bypath={r['downloads']['artifact']['path']:r['downloads']['artifact'] for doc in (json.loads(vd.read_bytes()),ver,profile) for r in doc['libraries'] if 'artifact' in r.get('downloads',{})}
    for name,ex in BUNDLES.items():
        fp=WORK/'archives'/name
        if digest(fp)!=ex:raise ValueError(name)
        with ZipFile(fp) as z:
            for entry in z.infolist():
                key=entry.filename;p=PurePosixPath(key)
                if p.is_absolute()or p.as_posix()!=key or '..' in p.parts or p.parts[0]!='libraries' or key in rec or entry.is_dir()or '\\' in key:raise ValueError(key)
                if entry.external_attr>>28==10:raise ValueError('symlink: '+key)
                blob=z.read(entry);one=hashlib.sha1(blob).hexdigest()
                if key[10:] in bypath:
                    ref=bypath[key[10:]];assert len(blob)==ref['size'] and one==ref['sha1'],key;auth='upstream version/installer manifest'
                elif key==f'libraries/net/minecraftforge/forge/{FORGE}/unix_args.txt':
                    assert blob==args;auth='installer data/unix_args.txt'
                elif key==f'libraries/net/minecraftforge/forge/{FORGE}/forge-{FORGE}-server.jar' or key==SRG.replace('-srg.jar','-extra.jar'):
                    typ='PATCHED_SHA' if key.endswith('-server.jar')else'MC_EXTRA_SHA'
                    assert one==profile['data'][typ]['server'].strip("'"),key;auth='installer '+typ
                elif key==SRG:
                    assert one=='f144368124d2c3b031b1707b74dc68b4de0a2271';auth='archived installer intermediate; no upstream digest exposed'
                else:raise ValueError('unknown: '+key)
                out=dest/key
                if not out.resolve().is_relative_to(dest.resolve()) or out.is_symlink():raise ValueError('unsafe path')
                out.parent.mkdir(exist_ok=True,parents=True)
                if out.exists():assert out.is_file() and digest(out,'sha1')==one,key
                else:
                    with out.open('xb')as f:f.write(blob)
                rec[key]={'bytes':len(blob),'sha256':hashlib.sha256(blob).hexdigest(),'authority':auth}
    argsRefs=set(re.findall(r'libraries/[^:\s]+?\.jar(?=[:\s]|$)',args.decode()))
    if len(rec)!=66 or not argsRefs or not argsRefs<=set(rec):raise ValueError('absent native runtime inputs')
    out=WORK/'server-runtime-receipt.json';out.write_text(json.dumps({'version':FORGE,'javaArgumentsJarPaths':len(argsRefs),'launch':False,'bundles':BUNDLES,'entries':rec},indent=2)+'\n')
    print('VERIFIED',len(rec),'argsPaths',len(argsRefs),'receipt',digest(out))
if __name__=='__main__':main()
