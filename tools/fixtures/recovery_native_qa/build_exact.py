"""Build one clean committed revision with the official wrapper; never publish or launch it."""
from pathlib import Path
import hashlib, json, os, re, shutil, signal, subprocess, sys, time, zipfile
from restore_toolchain import ROOT,WORK,GECKO,digest

options=('--omit-historical-media','--prepare-lean','--resume-prepared-lean')
if len(sys.argv) not in(3,4) or (len(sys.argv)==4 and sys.argv[3]not in options) or sys.argv[1]!='--sole-build-slot' or not re.fullmatch('[a-f0-9]{64}|[a-f0-9]{40}',sys.argv[2]):sys.exit('usage: build_exact.py --sole-build-slot FULL_GIT_SHA [--omit-historical-media|--prepare-lean|--resume-prepared-lean]')
sha=sys.argv[2];spec=Path(__file__).resolve().parent;mode=sys.argv[3]if len(sys.argv)==4 else None
# A fully materialized preflight has already spent its checkout budget. Preserve the same 5 GiB absolute reserve.
floor=5*1024**3
# Four previously completed offline builds used 95–106 MB for all new Gradle/checkpoint
# outputs (including Geckolib, .gradle and both JAR copies). Bound temporary scratch separately.
build_budget=384*1024**2
reserve=floor+(build_budget if mode=='--resume-prepared-lean'else 1024**3)
if mode in ('--omit-historical-media','--prepare-lean'):
    from lean_checkout import excluded
    listing=subprocess.check_output(['git','ls-tree','-rlz',sha],cwd=ROOT)
    alloc=0
    for record in listing.split(b'\x00'):
        if not record:continue
        header,name=record.split(b'\t',1);modebits,obj,oid,n=header.split()
        assert obj==b'blob','unexpected source tree entry'
        if not excluded(name):alloc+=max(4096,((int(n)+4095)//4096)*4096)
    # Compute the frozen snapshot's real remaining tracked footprint, then retain 32 MiB metadata
    # plus the full build budget above a distinct 5 GiB absolute floor.
    reserve=floor+alloc+32*1024**2+build_budget
if shutil.disk_usage(WORK).free<reserve:raise ValueError('reserved 5 GiB floor plus remaining detached build budget')
src=WORK/('source-'+sha[:12]);out=WORK/('actual-'+sha[:12]);hist=out/'archival-media-checkout-manifest.json'if mode else None
def head():return subprocess.check_output(['git','rev-parse','HEAD'],cwd=src,text=True).strip()
def status():return subprocess.check_output(['git','status','--porcelain'],cwd=src)
go=out/'prepared-source-only.json'
if mode=='--resume-prepared-lean':
    assert src.is_dir()and not src.is_symlink()and {p.name for p in out.iterdir()}=={hist.name,go.name}
    assert not (src/'build').exists()and not status()
    prepared=json.loads(go.read_bytes());assert prepared['source']==sha==head()and prepared['archivedMediaReceipt']==digest(hist)and not prepared['startedJVM']
else:
    if src.exists():raise ValueError('want new detached checkout')
    out.mkdir(exist_ok=False)
    if mode:
        from lean_checkout import checkout
        thin=checkout(src,sha,hist);print('Archival-only media already held in immutable Git:',thin['count'],thin['bytes'],'bytes not duplicated in this new QA snapshot',flush=True)
    else:subprocess.run(['git','worktree','add','--detach',str(src),sha],check=True,cwd=ROOT,stdout=subprocess.DEVNULL)
if head()!=sha:raise ValueError('wrong revision')
if mode=='--prepare-lean':
    assert not status();go.write_text(json.dumps(dict(source=sha,archivedMediaReceipt=digest(hist),startedJVM=False),indent=2)+'\n');print('NEW_SNAPSHOT_CHECKOUT_ONLY',sha,digest(go));raise SystemExit(0)
if subprocess.run(['pgrep','-x','java'],stdout=subprocess.DEVNULL).returncode==0:raise RuntimeError('an active JVM still holds the single-use QA lease')
java=Path(json.loads((WORK/'jdk-receipt.json').read_text())['java_home'])
gecko=ROOT/'libs'/GECKO
expected=json.loads((WORK/'gecko-receipt.json').read_text())['sha256']
if digest(gecko)!=expected:raise ValueError('geckolib SHA mismatch')
(src/'libs').mkdir(exist_ok=True);shutil.copyfile(gecko,src/'libs'/GECKO)
if subprocess.check_output(['git','status','--short'],cwd=src).strip():raise ValueError('dirty build')
env={**os.environ,'JAVA_HOME':str(java),'PATH':str(java/'bin')+os.pathsep+os.environ['PATH'],'GRADLE_USER_HOME':str(WORK/'gradle-home'),'RIFT_QA_MAVEN':str(WORK/'maven'),'RIFT_QA_RECEIPTS':str(out)}
args=['bash','gradlew','--no-daemon','--offline','--max-workers=1','-Dorg.gradle.jvmargs=-Xmx1700m -Dfile.encoding=UTF-8 -XX:ActiveProcessorCount=2','--init-script',str(spec/'verified-cache.init.gradle'),'build','--console=plain']
log=out/'official-build.log'
min_free=shutil.disk_usage(WORK).free;guarded=False
assert min_free >= floor+build_budget
with log.open('xb') as f:
    proc=subprocess.Popen(args,cwd=src,env=env,stdout=f,stderr=subprocess.STDOUT,start_new_session=True)
    while proc.poll()is None:
        free=shutil.disk_usage(WORK).free;min_free=min(min_free,free)
        if free<floor+128*1024**2:
            guarded=True;f.write(b'\nQA DISK GUARD: stop this isolated Gradle session with evidence intact.\n');f.flush()
            os.killpg(proc.pid,signal.SIGTERM)
            try:proc.wait(timeout=5)
            except subprocess.TimeoutExpired:
                os.killpg(proc.pid,signal.SIGKILL);proc.wait()
            break
        time.sleep(.25)
(out/'build-disk-guard.json').write_text(json.dumps(dict(hold=guarded,minimumFreeBytes=min_free,absoluteFloorBytes=floor,stopCushionBytes=128*1024**2,buildBudgetBytes=build_budget,pollSeconds=.25),indent=2)+'\n')
if guarded:raise SystemExit('Stopped for disk pressure; no build receipt.')
if proc.returncode:raise SystemExit(f'Gradle failed rc={proc.returncode} log={log}')
v=next(l.split('=',1)[1] for l in (src/'gradle.properties').read_text().splitlines() if l.startswith('mod_version='))
raw=src/'build/libs'/f'riftstrata-{v}.jar';outjar=out/'private-complete.jar'; pre=out/'mapped.jar';post=src/'build/reobfJar/output.jar'
if not pre.is_file() or digest(raw)!=digest(post) or digest(raw)==digest(pre) or 'BUILD SUCCESSFUL' not in log.read_text():raise ValueError('missing or mismatched outputs')
subprocess.run([sys.executable,'-B',str(src/'tools/package_riftstrata_single.py'),str(raw),str(gecko),str(src/'licenses/McLib-MIT.txt'),str(outjar),'--version',v,'--input-sha256',digest(raw)],cwd=src,check=True)
cp=(out/'compile-classpath.txt').read_text().strip().split(os.pathsep)
if not cp or not all(Path(f).is_file() for f in cp):raise ValueError('incorrect exported compile classpath')
with zipfile.ZipFile(outjar) as z:
    if z.testzip() is not None or len(z.namelist())!=len(set(z.namelist())):raise ValueError('bad single JAR')
    ns=z.namelist();classes=sum(n.endswith('.class') for n in ns)
if subprocess.check_output(['git','status','--short'],cwd=src).strip():raise ValueError('source changed during build')
from class_payload_gate import check
if not check(src/'build/classes/java/main',{'mapped':pre,'reobf':post,'complete':outjar},out/'class-payload.json'):raise SystemExit('Production class payload mismatch; see class-payload.json. No official test receipt issued.')
assert shutil.disk_usage(WORK).free>floor
receipt={'diskEvidence':digest(out/'build-disk-guard.json'),'classPayloadGateSHA':digest(out/'class-payload.json'),'buildCheckoutArchivedMedia':digest(hist)if hist else None,'ship':False,'sourceCommit':sha,'version':v,'production':digest(outjar),'mapped':digest(pre),'rawReobf':digest(raw),'entries':len(ns),'classes':classes,'size':outjar.stat().st_size,'buildLog':digest(log),'gradleWrapper':digest(src/'gradle/wrapper/gradle-wrapper.jar'),'args':args,'java':digest(java/'bin/java'),'actualCompileClasspath':[{'name':Path(f).name,'sha256':digest(Path(f))} for f in cp],'scope':'official compile, reobf and single package only; no game tests and no release'}
(out/'official-receipt.json').write_text(json.dumps(receipt,ensure_ascii=False,indent=2)+'\n');print('OFFICIAL_PRIVATE',sha,outjar,digest(outjar),'mapped',digest(pre),'receipt',digest(out/'official-receipt.json'))
