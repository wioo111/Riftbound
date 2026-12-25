"""Build/remap the private density observer with an official clean Forge classpath. No game launched."""
from pathlib import Path
import argparse,json,os,re,shutil,subprocess
from restore_toolchain import WORK,ROOT,digest
def main():
    a=argparse.ArgumentParser();a.add_argument('--sole-java-slot',required=True);a.add_argument('--fixture-source-sha',required=True);a.add_argument('--kind',choices=('density','footing'),default='density');v=a.parse_args()
    assert all(re.fullmatch('[a-f0-9]{40}|[a-f0-9]{64}',sha) for sha in(v.sole_java_slot,v.fixture_source_sha))
    assert subprocess.run(['pgrep','-x','java'],stdout=subprocess.DEVNULL).returncode==1 and shutil.disk_usage(WORK).free>5*1024**3
    O=WORK/('actual-'+v.sole_java_slot[:12]);r=json.loads((O/'official-receipt.json').read_text());M=O/'mapped.jar';assert r['sourceCommit']==v.sole_java_slot and r['mapped']==digest(M)
    cp=[Path(s)for s in (O/'compile-classpath.txt').read_text().strip().split(os.pathsep)]
    assert r['actualCompileClasspath']==[{'name':p.name,'sha256':digest(p)}for p in cp];j=Path(json.loads((WORK/'jdk-receipt.json').read_text())['java_home'])/'bin';assert digest(j/'java')==r['java']
    prefix,srcdir,filename=('density','reshape_ecology','SpawnDensity.java') if v.kind=='density' else ('footing','native_footing_parity','FootingParity.java');out=O/(prefix+'-'+v.fixture_source_sha[:12]);out.mkdir();cls=out/'classes';(cls/'META-INF').mkdir(parents=True)
    def blob(k):return subprocess.check_output(['git','show',v.fixture_source_sha+':tools/fixtures/'+srcdir+'/'+k],cwd=ROOT)
    src=out/filename;src.write_bytes(blob(filename));(cls/'META-INF/mods.toml').write_bytes(blob('META-INF/mods.toml'))
    renamer=WORK/'mappings/renamer-2.0.4-all.jar';maps=WORK/'mappings/mappings.tsrg';assert digest(renamer)=='86a5c5d35b87e19c3ea99ffdc6d8e12b2bca3067a646a40a9fd91b6dc0d9376c'and digest(maps)=='bedbe39c5d32a2b2f59889b25eab290db3b0f5c82cdc3ece9ba24a28dfb16c15'
    with (out/'javac.log').open('xb')as log:rc=subprocess.run([j/'javac','-J-Xmx300m','-J-XX:ActiveProcessorCount=1','-proc:none','--release','17','-cp',os.pathsep.join(map(str,[M,*cp])),'-d',cls,src],stdout=log,stderr=subprocess.STDOUT).returncode
    if rc:print((out/'javac.log').read_text());return rc
    mapped=out/'observer-mapped.jar';srg=out/'observer-srg.jar';subprocess.run([j/'jar','--create','--file',mapped,'-C',cls,'.'],check=True)
    args=[j/'java','-Xmx380m','-XX:ActiveProcessorCount=1','-jar',renamer,'--input',mapped,'--output',srg,'--names',maps,*[x for p in [M,*cp]for x in ('--lib',p)],'--disable-abstract-param']
    with (out/'fart.log').open('xb') as log:subprocess.run(args,stdout=log,stderr=subprocess.STDOUT,check=True)
    f=out/'observer-manifest.json';f.write_text(json.dumps(dict(kind=v.kind,fixtureSource=v.fixture_source_sha,sourceFile=digest(src),observer=digest(srg),officialSHA=digest(O/'official-receipt.json'),official=v.sole_java_slot,mapped=digest(M),compileLog=digest(out/'javac.log')),indent=2)+'\n');print('NATIVE_OBSERVER_REAL_COMPILED',v.kind,v.fixture_source_sha,digest(f));return 0
if __name__=='__main__':raise SystemExit(main())
