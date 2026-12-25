"""One authorized synthetic offline Forge client, isolated from all user data. Captures true X11 frames."""
from pathlib import Path
from PIL import ImageGrab,ImageStat
import argparse,ctypes as ct,datetime,json,os,queue,re,shutil,socket,struct,subprocess,threading,time,uuid
from restore_client import D,L,MC,F,WORK,eligible
from client_checkpoint import Checkpoint
from restore_toolchain import digest
from saved_upgrade import checked_clone

def main():
    a=argparse.ArgumentParser();a.add_argument('--sole-java-slot',required=True);g=a.add_mutually_exclusive_group(required=True);g.add_argument('--old-synthetic-archive',type=Path);g.add_argument('--physical-receipt',type=Path);a.add_argument('--archive-sha',required=True);a.add_argument('--id',default='client-onejar');a.add_argument('--diagnose-failed-town',action='store_true');a.add_argument('--art-view',choices=('approach','market','saloon-street','upper-walk'),default='approach');a.add_argument('--staged-tour',action='store_true');a.add_argument('--open-advancements',action='store_true');a.add_argument('--journal-review-seconds',type=int,choices=(0,45,90),default=0);a.add_argument('--language',choices=('zh_cn','en_us'),default='en_us');v=a.parse_args()
    assert not v.staged_tour or v.physical_receipt and v.art_view=='saloon-street'
    assert not v.journal_review_seconds or v.open_advancements
    assert re.fullmatch('[0-9a-f]{64}|[0-9a-f]{40}',v.sole_java_slot)and re.fullmatch('[a-zA-Z0-9._-]+',v.id)
    assert subnet_ok()and shutil.disk_usage(WORK).free>5*1024**3 and subprocess.run(['pgrep','-x','java'],stdout=subprocess.DEVNULL).returncode==1
    O=WORK/('actual-'+v.sole_java_slot[:12]);r=json.loads((O/'official-receipt.json').read_text());jar=O/'private-complete.jar';assert digest(jar)==r['production'] and r['sourceCommit']==v.sole_java_slot and r['ship']is False
    out=O/v.id;out.mkdir();game=out/'instance';game.mkdir();(game/'mods').mkdir();(game/'mods/riftstrata-complete.jar').symlink_to(jar)
    assert list((game/'mods').iterdir())==[game/'mods/riftstrata-complete.jar']
    archive=(v.old_synthetic_archive or v.physical_receipt).resolve(strict=True);assert archive.is_relative_to(WORK.resolve())
    assert not v.diagnose_failed_town or v.physical_receipt
    if v.physical_receipt:
        from staged_view import prepare
        donor=prepare(game/'saves/NativeQA',archive,v.archive_sha,v.sole_java_slot,v.diagnose_failed_town,v.art_view,v.staged_tour);(out/'actual-town-staged-view.json').write_text(json.dumps(donor,indent=2)+'\n')
    else:
        donor=checked_clone(archive,v.archive_sha,game/'saves/NativeQA');assert donor['cleanSave']
    (game/'config').mkdir();(game/'config/fml.toml').write_text('versionCheck=false\n');(game/'options.txt').write_text(f'onboardAccessibility:false\ntutorialStep:none\nrawMouseInput:false\nrenderDistance:4\nsimulationDistance:5\nmaxFps:20\nenableVsync:false\nfullscreen:false\nautoJump:false\nlang:{v.language}\nsoundCategory_master:0.0\n')
    cr=json.loads((D/'client-runtime-receipt.json').read_bytes());mc=json.loads((D/'metadata/1.20.1-version.json').read_bytes());fg=json.loads((D/'metadata/forge-version.json').read_bytes());idx=json.loads((D/'assets/indexes/5.json').read_bytes())
    assert cr['minecraft']==MC and cr['forge']==F and len(cr['visual'])==len(cr['visualRequests'])>1
    for k,h in cr['visual'].items():
        orig=idx['objects'][k]['hash'];assert digest(D/'assets/objects'/orig[:2]/orig)==h
    libs=json.loads((D/'client-classpath.json').read_text());spec={i['downloads']['artifact']['path']:i['downloads']['artifact']['sha1']for i in fg['libraries']+mc['libraries']if eligible(i)}
    assert set(libs)==set(spec)and all(digest(L/k,'sha1')==spec[k]for k in libs)
    jp=Path(json.loads((WORK/'jdk-receipt.json').read_bytes())['java_home'])/'bin/java';assert digest(jp)==r['java']
    ver='1.20.1-forge-47.3.0';base=D/'versions'/ver/(ver+'.jar');assert digest(base,'sha1')==mc['downloads']['client']['sha1']
    cp=os.pathsep.join([*(str(L/k)for k in libs),str(base)]);natives=out/'natives';natives.mkdir()
    jargs=[s for s in mc['arguments']['jvm'] if type(s)is str]+fg['arguments']['jvm'];values=dict(library_directory=str(L),classpath_separator=os.pathsep,version_name=ver,classpath=cp,natives_directory=str(natives),launcher_name='RiftstrataOfflineQA',launcher_version='1')
    for k,x in values.items():jargs=[s.replace('${'+k+'}',x)for s in jargs]
    assert not any('${' in s for s in jargs)
    command=[str(jp),'-Xms192m','-Xmx1536m','-XX:ActiveProcessorCount=2',*jargs,fg['mainClass'],'--username','RiftstrataQA','--uuid','29553319af1c3b7ebdd836de7bfa00a1','--accessToken','offline','--userType','legacy','--version',ver,'--versionType','release','--gameDir',str(game),'--assetsDir',str(D/'assets'),'--assetIndex',mc['assetIndex']['id'],'--width','900','--height','490','--quickPlaySingleplayer','NativeQA',*fg['arguments']['game']]
    x=WORK/'native-graphics/xserver/usr/bin/Xvfb';assert digest(x)=='16667b1eaafbe0b09527c2152e45f81b4b8e977012281062fc2fb2427afa66ce'
    n=191;display=f'127.0.0.1:{n}'
    with socket.socket()as s:s.bind(('127.0.0.1',6000+n))
    auth=out/'private-xauth';auth.touch(mode=0o600);key=os.urandom(16);w=lambda b:struct.pack('>H',len(b))+b
    auth.write_bytes(b''.join(struct.pack('>H',fam)+w(addr)+w(str(n).encode())+w(b'MIT-MAGIC-COOKIE-1')+w(key) for fam,addr in ((0,socket.inet_aton('127.0.0.1')),(256,socket.gethostname().encode()))))
    guard=out/'loopback-only.so';subprocess.run(['cc','-fPIC','-shared','-Wall','-Werror',str(Path(__file__).with_name('display_loopback_only.c')),'-o',str(guard)],check=True)
    env={**os.environ,'DISPLAY':display,'XAUTHORITY':str(auth),'LIBGL_ALWAYS_SOFTWARE':'1','LP_NUM_THREADS':'1','ALSOFT_DRIVERS':'null'}
    def capture(name):
        im=ImageGrab.grab(xdisplay=display);im.save(out/name);return dict(name=name,sha256=digest(out/name),size=im.size,extrema=im.getextrema(),rgbStdDev=ImageStat.Stat(im.convert('RGB')).stddev)
    os.environ['XAUTHORITY']=str(auth);server=client=None;rc=None;clog=out/'client-console.log';snaps=[];guiSeen=join=None;errors=[];reason=None
    try:
        with (out/'xvfb.log').open('xb')as xlog:
            server=subprocess.Popen([str(x),f':{n}','-nolisten','local','-nolisten','unix','-listen','tcp','-auth',str(auth),'-screen','0','960x540x24','+extension','GLX','-noreset'],env={**env,'LD_PRELOAD':str(guard)},stdout=xlog,stderr=xlog)
            for _ in range(100):
                if subprocess.run(['xdpyinfo'],env=env,capture_output=True).returncode==0:break
                if server.poll()is not None:raise RuntimeError('private display stopped')
                time.sleep(.12)
            listen=subprocess.check_output(['ss','-H','-ltn',f'sport = :{6000+n}'],text=True).splitlines();assert listen and all(any(v in s for v in ('127.0.0.1:', '[::1]:'))for s in listen)
            assert subprocess.run(['xdpyinfo'],env={**env,'XAUTHORITY':str(out/'nonexistent')},capture_output=True).returncode!=0
            client=subprocess.Popen(command,cwd=game,env=env,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,start_new_session=True)
            q=queue.Queue(maxsize=256)
            def pump():
                for s in client.stdout:q.put(s)
                q.put(None)
            threading.Thread(target=pump,daemon=True).start();begin=time.monotonic();closed=None
            check=Checkpoint(out,display,env,capture);reviewUntil=None;tour=[];tourN=0;tourSent=None;confirmed=[]
            if v.staged_tour:
                from client_art_tour import itinerary,enter
                tour=itinerary(donor,game/'saves/NativeQA');(out/'actual-authored-tour.json').write_text(json.dumps(tour,indent=2)+'\n')
            with clog.open('x')as raw:
                while True:
                    now=time.monotonic()
                    if server.poll()is not None:reason='display stopped';break
                    if now-begin>420 or shutil.disk_usage(WORK).free<5*1024**3:reason='time/disk stop';break
                    if guiSeen and not join:check.step(now)
                    if join and now-join>12 and not snaps:
                        snaps.append(capture('actual-integrated-client-frame.png'));(out/'window-tree.log').write_bytes(subprocess.check_output(['xwininfo','-root','-tree'],env=env))
                    elif join and snaps and tourN<len(tour)and not closed:
                        if tourSent is None:
                            enter(check,tour[tourN]);tourSent=time.monotonic()
                        elif len(confirmed)>tourN and now-tourSent>4:
                            snaps.append(capture('actual-art-'+tour[tourN]['view']+'.png'));tourN+=1;tourSent=None
                        elif now-tourSent>25:
                            reason='native command confirmation absent';break
                    elif join and v.art_view=='market' and not closed and len(snaps)<4 and now-join>12+len(snaps)*6:
                        check.look(600)
                        time.sleep(1.4)
                        snaps.append(capture('actual-market-turn-%02d.png'%len(snaps)))
                    worldTarget=(1+len(tour)) if tour else 4 if v.art_view=='market' else 1
                    if len(snaps)==worldTarget and v.open_advancements and not closed and now-join>12+(worldTarget-1)*6+3:
                        check.journal();time.sleep(3)
                        snaps.append(capture('actual-L-advancements.png'))
                        if v.journal_review_seconds:
                            reviewUntil=time.monotonic()+v.journal_review_seconds;check.record=snaps[-1];check.last=time.monotonic()
                            (out/'latest-frame.json').write_text(json.dumps(check.record,indent=2)+'\n')
                    if reviewUntil and now<reviewUntil:
                        # Only input on the actual window following a programmatically SHA-bound, visually inspected frame.
                        before=check.seq;check.step(now)
                        if check.seq!=before:
                            time.sleep(.8);shot=capture('actual-journal-input-%02d.png'%check.seq);snaps.append(shot)
                            check.record=shot;check.last=time.monotonic();(out/'latest-frame.json').write_text(json.dumps(shot,indent=2)+'\n')
                    if snaps and not closed and len(snaps)>=worldTarget+int(v.open_advancements) and (not reviewUntil or now>=reviewUntil):
                        # Use a native close event on the actual game window to save the synthetic world normally.
                        win=next((m.group(1)for l in (out/'window-tree.log').read_text().splitlines()if 'Minecraft' in l and (m:=re.search(r'(0x[0-9a-f]+)\s+"',l))),None)
                        assert win,'game window not found';close_window(display,int(win,16));closed=now
                    if closed and now-closed>70:reason='window did not close';break
                    try:line=q.get(timeout=.3)
                    except queue.Empty:continue
                    if line is None:break
                    raw.write(line);raw.flush()
                    if 'Backend library: LWJGL'in line:guiSeen=True
                    if 'joined the game'in line and 'RiftstrataQA' in line:join=now
                    if tourSent is not None and tourN<len(tour)and len(confirmed)==tourN and 'RiftstrataQA' in line and ('Teleported' in line or '传送' in line):
                        # Only actual server command feedback with the intended x/y/z counts; a typed command echo never suffices.
                        coord=tour[tourN]['feet'];tail=line.split('Teleported')[-1] if 'Teleported' in line else line
                        saw=[float(z)for z in re.findall(r'(?<![\d.])-?\d+(?:\.\d+)?',tail)]
                        if any(all(abs(n-b)<.011 for n,b in zip(saw[i:i+3],coord))for i in range(len(saw)-2)):
                            confirmed.append(dict(view=tour[tourN]['view'],line=line.strip()))
                    if '/ERROR]'in line or '/FATAL]'in line:errors.append(line.strip())
            if not snaps and guiSeen and client.poll()is None:snaps.append(capture('actual-intermediate-client-frame.png'))
    finally:
        if client is not None and client.poll()is None:
            try:client.wait(timeout=7)
            except subprocess.TimeoutExpired:client.terminate()
            try:client.wait(timeout=12)
            except subprocess.TimeoutExpired:client.kill();client.wait(timeout=10)
        if client is not None:rc=client.returncode
        if server is not None and server.poll()is None:server.terminate();server.wait(timeout=8)
        auth.unlink(missing_ok=True)
    ok=guiSeen and join and snaps and rc==0 and not reason and digest(archive)==v.archive_sha
    report=dict(sourceCommit=v.sole_java_slot,production=r['production'],official=digest(O/'official-receipt.json'),actualForgeClient=True,commandAssistedTour=bool(v.staged_tour),tourServerConfirmations=confirmed if v.staged_tour else [],onlyOneProductionJar=True,offlineSyntheticIdentity=True,stagedRoadSpawn=bool(v.physical_receipt and v.art_view=='approach'),stagedView=v.art_view if v.physical_receipt else None,attemptedNativeAdvancementKey=bool(v.open_advancements),journalInspectionSeconds=v.journal_review_seconds,requestedNativeLanguage=v.language,physicalAcceptance=donor.get('nativePhysicalPassed'),diagnosticFailedTown=bool(v.diagnose_failed_town),inputSHA=v.archive_sha,newestOriginalUntouched=digest(archive)==v.archive_sha,rendererInitialized=bool(guiSeen),joinedWorld=bool(join),cleanExit=rc==0,reason=reason,errorLines=errors,screenshots=snaps,passed=bool(ok),scope='Real graphical Forge cold start and closed prior synthetic save on private cloud Mesa display. File-level image verification still required. No unassisted route, sound, combat, FPS or full feature claim.')
    (out/'client-receipt.json').write_text(json.dumps(report,indent=2)+'\n');print(json.dumps(report));return 0 if ok else 2

def subnet_ok():return os.name=='posix'and Path('/proc/meminfo').is_file()
def close_window(display,window):
    X=ct.CDLL('libX11.so.6');P=ct.c_void_p;L=ct.c_ulong
    class Msg(ct.Structure):_fields_=[('type',ct.c_int),('serial',L),('send_event',ct.c_int),('display',P),('window',L),('message_type',L),('format',ct.c_int),('data',ct.c_long*5)]
    class Event(ct.Union):_fields_=[('client',Msg),('pad',ct.c_long*24)]
    X.XOpenDisplay.argtypes=[ct.c_char_p];X.XOpenDisplay.restype=P;d=X.XOpenDisplay(display.encode());assert d
    X.XInternAtom.argtypes=[P,ct.c_char_p,ct.c_int];X.XInternAtom.restype=L;a=lambda s:X.XInternAtom(d,s,0)
    e=Event();m=e.client;m.type=33;m.display=d;m.window=window;m.message_type=a(b'WM_PROTOCOLS');m.format=32;m.data[0]=a(b'WM_DELETE_WINDOW');m.data[1]=0
    X.XSendEvent.argtypes=[P,L,ct.c_int,ct.c_long,ct.POINTER(Event)];assert X.XSendEvent(d,window,0,0,ct.byref(e));X.XFlush.argtypes=[P];X.XFlush(d);X.XCloseDisplay.argtypes=[P];X.XCloseDisplay(d)
if __name__=='__main__':raise SystemExit(main())
