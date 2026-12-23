"""Create exact private GUI clones only; never launches a process."""
from pathlib import Path
from contextlib import nullcontext
import argparse,fcntl,gzip,hashlib,json,shutil,sys,zipfile
from hashlib import sha256
d=Path(__file__).resolve().parent;r=d.parent;gui=r/'qa-final-gui-prep';src=gui/'Full-next'
sys.path.insert(0,str(r/'qa-farrift63-route-worker'));import pinned470 as pin
def h(p):return pin.sha(p)
def tree(p):
 return hashlib.sha256(''.join(h(f)+' '+str(f.relative_to(p))+'\n' for f in sorted(p.rglob('*')) if f.is_file() and f.name!='session.lock').encode()).hexdigest()
def prep(arm):
 a=pin.A;b=d/'build/NEVER-SHIP-BrainRenderer-253-complete.jar';o=d/'build/obs-forward.jar'
 main=a if arm=='A' else b
 k='dev/riftstrata/client/BrainRenderer.class'
 with zipfile.ZipFile(a) as original,zipfile.ZipFile(b) as overlay,zipfile.ZipFile(o) as fixture:
  assert original.namelist()==overlay.namelist()
  assert [p for p in original.namelist() if original.read(p)!=overlay.read(p)]==[k]
  assert fixture.testzip() is None and 'privateqa/brain253/BrainWatch.class' in fixture.namelist()
 world=src/'instance/saves/gui-sequence-synthetic'
 lock_path=world/'session.lock'
 with (lock_path.open('rb') if lock_path.exists() else nullcontext()) as lock:
  if lock is not None:fcntl.lockf(lock,fcntl.LOCK_SH|fcntl.LOCK_NB)
  donor=tree(world)
  out=gui/('Run-Brain253-'+arm+'-470e')
  assert not out.exists()
  out.mkdir(); inst=out/'instance';inst.mkdir()
  for name in ('dummy.conf','client_driver.py','native_input.py','relative_mouse.py','clipboard-driver-supported'):
   shutil.copyfile(src/name,out/name)
  for name in ('config','defaultconfigs','resourcepacks'):
   shutil.copytree(src/'instance'/name,inst/name)
  shutil.copyfile(src/'instance/options.txt',inst/'options.txt')
  lines=(inst/'options.txt').read_text().splitlines()
  settings={'fov':'0.0','showSubtitles':'true','renderDistance':'6','simulationDistance':'5','pauseOnLostFocus':'false'}
  (inst/'options.txt').write_text('\n'.join([q for q in lines if q.split(':',1)[0] not in settings]+[f'{k}:{v}' for k,v in settings.items()])+'\n')
  saved=inst/'saves/gui-sequence-synthetic';shutil.copytree(world,saved,ignore=shutil.ignore_patterns('session.lock'))
  assert tree(saved)==tree(world)==donor and (lock is not None or not lock_path.exists())
 for name in ('mods','tmp','logs','screenshots'):(inst/name).mkdir()
 (inst/'private-brain253.sentinel').write_text(donor+'\n')
 shutil.copyfile(main,inst/'mods'/main.name);shutil.copyfile(o,inst/'mods'/o.name)
 args=[arg.replace(str(src),str(out)) for arg in json.loads((src/'client-launch.json').read_text())]
 args.insert(1,'-Dprivatebrain253=true')
 if '--quickPlaySingleplayer' in args:
  idx=args.index('--quickPlaySingleplayer');args[idx+1]='gui-sequence-synthetic'
 else:args+=['--quickPlaySingleplayer','gui-sequence-synthetic']
 assert args[args.index('--gameDir')+1]==str(inst) and args[args.index('--accessToken')+1]=='0'
 assert 'gui-sequence-synthetic' in args
 (out/'client-launch.json').write_text(json.dumps(args,indent=2)+'\n')
 receipt=dict(arm=arm,base_sha=pin.SHA,selected_jar=h(main),observer_sha=h(o),donor_tree=donor,options_sha=h(inst/'options.txt'),gui_started=False)
 (out/'brain-prep.json').write_text(json.dumps(receipt,indent=2)+'\n')
 print(out,json.dumps(receipt))
if __name__=='__main__':
 p=argparse.ArgumentParser();p.add_argument('arm',choices=['A','B']);a=p.parse_args();pin.check();prep(a.arm)
