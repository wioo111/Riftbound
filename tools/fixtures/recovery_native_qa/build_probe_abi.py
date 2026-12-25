"""Independently compile native test suites against one genuine fixed ForgeGradle output; no game launch."""
from pathlib import Path
import argparse,json,os,subprocess
from restore_toolchain import WORK,digest
GROUPS={'marine':('combat/district/MarineDonor.java','combat/district/DistrictCombat.java'),'hostiles':('combat/hostiles/HostileAudit.java',),'equipment':('combat/equipment/EquipmentAudit.java',),'maps-checkout':('wayfinding/checkout/NativeRecovery.java',),'density':('reshape_ecology/SpawnDensity.java',)}
def main():
    p=argparse.ArgumentParser();p.add_argument('--official',type=Path,required=True);p.add_argument('--receipt-sha',required=True);a=p.parse_args()
    f=a.official.resolve(strict=True);assert f.is_relative_to(WORK.resolve()) and digest(f)==a.receipt_sha
    assert subprocess.run(['pgrep','-x','java'],stdout=subprocess.DEVNULL).returncode==1
    r=json.loads(f.read_bytes());o=f.parent;src=WORK/('source-'+r['sourceCommit'][:12])
    assert subprocess.check_output(['git','rev-parse','HEAD'],cwd=src,text=True).strip()==r['sourceCommit']
    m=o/'mapped.jar';assert digest(m)==r['mapped']
    cp=[Path(s) for s in (o/'compile-classpath.txt').read_text().strip().split(os.pathsep)]
    assert r['actualCompileClasspath']==[dict(name=q.name,sha256=digest(q))for q in cp]
    j=Path(json.loads((WORK/'jdk-receipt.json').read_bytes())['java_home'])/'bin';assert digest(j/'java')==r['java']
    out=o/'abi-combat';out.mkdir();rows={};groups=dict(GROUPS);notInSource=[]
    for key,path in {'daily-contact':'combat/daily/DailyContactAudit.java','footing':'native_footing_parity/FootingParity.java','part-cache':'adaptive_part_cache_qa/AdaptiveCacheParity.java'}.items():
        if (src/'tools/fixtures'/path).is_file():groups[key]=(path,)
        else:notInSource.append(path)
    for group,files in groups.items():
        cls=out/group;cls.mkdir();sources=[src/'tools/fixtures'/s for s in files];log=out/(group+'.log')
        with log.open('xb')as f1:rc=subprocess.run([j/'javac','-J-Xmx300m','-J-XX:ActiveProcessorCount=1','-proc:none','--release','17','-cp',os.pathsep.join(map(str,[m,*cp])),'-d',cls,*sources],stdout=f1,stderr=subprocess.STDOUT).returncode
        rows[group]=dict(source={s:digest(q)for s,q in zip(files,sources)},compiled=sorted(str(q.relative_to(cls))for q in cls.rglob('*.class')),result=rc,compileLog=digest(log))
        (out/(group+'.status')).write_text('PASS\n'if rc==0 else 'FAIL\n')
        print('PROBE_ABI',group,rc,flush=True)
        if rc:print(log.read_text(),flush=True)
    (out/'receipt.json').write_text(json.dumps(dict(source=r['sourceCommit'],officialSHA=a.receipt_sha,mapped=digest(m),groups=rows,declaredFutureFixturesAbsentFromThisSource=notInSource,java=digest(j/'javac'),scope='Official Java compiler ABI signatures only, separate from Forge mounting and actual battles, maps or densities.'),indent=2)+'\n')
    return 0 if all(not v['result'] for v in rows.values())else 2
if __name__=='__main__':raise SystemExit(main())
