"""Create new build snapshots without re-expanding archival evidence media. No old worktree edits."""
from pathlib import Path
import hashlib,json,subprocess
from restore_toolchain import ROOT
PREFIX=(b'docs/world/evidence/',b'docs/world/immersion/',b'art/world/badlands/views/',b'art/world/badlands/before/views/')
MEDIA=(b'.png',b'.jpg',b'.jpeg',b'.gif',b'.webp',b'.mkv',b'.mp4')
def excluded(path):return path.startswith(PREFIX) and path.lower().endswith(MEDIA)
def git(args,cwd,input=None):return subprocess.run(['git',*args],cwd=cwd,input=input,stdout=subprocess.PIPE,stderr=subprocess.PIPE,check=True).stdout
def checkout(source,rev,index):
    strs=('build.gradle','settings.gradle','tools/package_riftstrata_single.py')
    for x in strs:
        v=git(['show',rev+':'+x],ROOT)
        assert all(p not in v for p in (b'docs/',b'art/',b'docs\\',b'art\\')),'build references artifacts/archives; use normal complete checkout'
    git(['worktree','add','--no-checkout','--detach',str(source),rev],ROOT);git(['read-tree',rev],source)
    raw=git(['ls-tree','-rlz',rev],source)
    skipped={}
    for s in raw.split(b'\x00'):
        if not s:continue
        data,p=s.split(b'\t',1);mode,obj,oid,n=data.split()
        if excluded(p):assert mode==b'100644'and obj==b'blob';skipped[p.decode('utf8')]={'gitBlob':oid.decode(),'bytes':int(n)}
    assert skipped and not any(p.startswith('src/')or p.endswith('.md') for p in skipped)
    git(['update-index','--skip-worktree','-z','--stdin'],source,b''.join(p.encode()+b'\0'for p in skipped));git(['checkout-index','-a'],source)
    indexes=git(['ls-files','-t','-z'],source).split(b'\0')
    assert {p[2:].decode() for p in indexes if p.startswith(b'S ')}==set(skipped)
    assert all(not (source/p).exists()for p in skipped) and not git(['status','--porcelain'],source)
    assert all((source/q).exists() for q in ('AGENTS.md','build.gradle','docs/BOSS_DEVELOPMENT.md','src/main/resources','src/main/java','art/world/badlands/grid.bin'))
    manifest=dict(source=rev,omittedFromNewCheckoutOnly=skipped,count=len(skipped),bytes=sum(n['bytes']for n in skipped.values()),description='Prior photos and videos available byte-identically from Git objects and full archives. All runtime source, resources, originals, generator inputs and Markdown documents materialized.')
    index.write_text(json.dumps(manifest,indent=2)+'\n');return manifest
