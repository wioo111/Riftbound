"""Seal a private official build pair or complete closed synthetic world; no upload, release, live save or user state."""
import argparse,hashlib,json,re,zipfile
from pathlib import Path
from restore_toolchain import WORK,digest

def seal(files,dest):
    assert files and not dest.exists()
    assert all(p.resolve(strict=True).is_relative_to(WORK.resolve()) and p.is_file() and not p.is_symlink() for p in files.values())
    assert all(re.fullmatch(r'[\w./$-]+',k) and '..' not in Path(k).parts and not Path(k).is_absolute() for k in files)
    sha=lambda b:hashlib.sha256(b).hexdigest()
    m={}
    with zipfile.ZipFile(dest,'x',compression=zipfile.ZIP_DEFLATED,compresslevel=5) as z:
        for name,p in sorted(files.items()):
            z.write(p,name);m[name]={'bytes':p.stat().st_size,'sha256':digest(p)}
        z.writestr('archive-sha256-manifest.json',json.dumps(m,indent=2)+'\n')
    with zipfile.ZipFile(dest)as z:
        assert set(m)==set(z.namelist())-{'archive-sha256-manifest.json'} and len(z.namelist())==len(set(z.namelist()))
        assert json.loads(z.read('archive-sha256-manifest.json'))==m
        for name,v in m.items():
            data=z.read(name)
            assert len(data)==v['bytes'] and sha(data)==v['sha256']
    print(dest,dest.stat().st_size,digest(dest),len(m),flush=True)

def main():
    p=argparse.ArgumentParser();p.add_argument('--build',required=True);p.add_argument('--failed-build');p.add_argument('--closed-run',type=Path);p.add_argument('--client-run',type=Path);p.add_argument('--name',required=True);a=p.parse_args()
    assert re.fullmatch('[a-f0-9]{40}|[a-f0-9]{64}',a.build) and re.fullmatch('[A-Za-z0-9_-]+',a.name)
    out=WORK/('actual-'+a.build[:12]);r=json.loads((out/'official-receipt.json').read_text())
    assert r['sourceCommit']==a.build and digest(out/'private-complete.jar')==r['production'] and r['ship'] is False
    if a.client_run:
        assert not a.closed_run and not a.failed_build
        d=a.client_run.resolve(strict=True);assert d.is_relative_to(out)
        rr=json.loads((d/'client-receipt.json').read_bytes());assert rr['sourceCommit']==a.build and rr['production']==r['production'] and rr['onlyOneProductionJar'] and not (d/'private-xauth').exists()
        files={k:d/k for k in ('client-receipt.json','client-console.log','window-tree.log','xvfb.log','actual-town-staged-view.json','actual-authored-tour.json','manual-test-inputs.jsonl','latest-frame.json')if(d/k).is_file()}
        files.update({f.name:f for f in d.glob('*.png')})
        for directory in (d/'instance/logs',d/'instance/saves/NativeQA',d/'instance/config'):
            for f in directory.rglob('*'):
                if f.is_file()and not f.is_symlink()and f.name!='session.lock':files[str(f.relative_to(d))]=f
        files['instance/options.txt']=d/'instance/options.txt'
        for row in rr['screenshots']:assert digest(d/row['name'])==row['sha256']
    elif a.closed_run:
        d=a.closed_run.resolve(strict=True);assert d.is_relative_to(out) and not a.failed_build
        assert (d/'boot-receipt.json').is_file() or (d/'receipt.json').is_file()
        # No synthetic donor opened while the native process is writing it.
        if (d/'boot-receipt.json').is_file():
            i=json.loads((d/'boot-receipt.json').read_bytes());assert i['exitCode']==0 and i['cleanSave']
        else:
            i=json.loads((d/'receipt.json').read_bytes());assert i.get('javaExit',i.get('exit'))==0 and i['clean'] is True
            if (d/'native-pairs.tsv').exists():assert i['input']['source']==a.build and i['input']['package']==r['production'] and i['rawSHA']==digest(d/'native.log')
        world=d/'OneJarSynthetic' if (d/'OneJarSynthetic').is_dir()else d/'World'
        if not world.is_dir():
            options=[q for q in d.iterdir() if q.is_dir() and (q/'level.dat').is_file()];assert len(options)==1;world=options[0]
        files={str(f.relative_to(d)):f for folder in (world,d/'config',d/'logs') for f in folder.rglob('*') if f.is_file()}
        for k in ('server.properties','boot-receipt.json','native.log','native-memory-milestones.jsonl','receipt.json','input.json','witnesses.tsv','owned-java-child.json','samples.json','steps.tsv','native-qa.jfr','native-profile-window.json','native-server-window-stacks.tsv','native-before-first-eligible-allthreads.tsv','startup-stacks.json','native-profile-summary.json','native-pairs.tsv','native-bench.tsv','failed-independent-cold-anvil.json','closed-anvil-readback.json'):
            if (d/k).is_file():files[k]=d/k
    else:
        files={k:out/k for k in ('build-disk-guard.json','class-payload.json','whole-package-palette-format.json','archival-media-checkout-manifest.json','compile-classpath.txt','mapped.jar','official-receipt.json','private-complete.jar','official-build.log','observer-compile.log','observer-built/observer-manifest.json','observer-built/observer-srg.jar')if(out/k).is_file()}
        for k in ('cache-receipt.json','jdk-receipt.json','gradle-receipt.json','gecko-receipt.json','forge-receipt.json','server-runtime-receipt.json','renamer-receipt.json'):files['provenance/'+k]=WORK/k
        abi=out/'abi-combat'
        if abi.is_dir():
            for f in sorted(abi.rglob('*')):
                if f.is_file():files[str(f.relative_to(out))]=f
        for d in sorted([*out.glob('density-*'),*out.glob('footing-*')]):
            for k in ('SpawnDensity.java','FootingParity.java','javac.log','fart.log','observer-manifest.json','observer-srg.jar','classes/META-INF/mods.toml'):
                if (d/k).is_file():files[d.name+'/'+k]=d/k
        if a.failed_build:
            assert re.fullmatch('[a-f0-9]{12}',a.failed_build)
            f=WORK/('actual-'+a.failed_build)/'official-build.log';assert 'BUILD FAILED'in f.read_text();files['failed-build-'+a.failed_build+'.log']=f
    seal(files,WORK/(a.name+'.zip'))
if __name__=='__main__':main()
