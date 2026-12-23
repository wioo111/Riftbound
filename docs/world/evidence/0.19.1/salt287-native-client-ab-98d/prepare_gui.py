"""Prepare isolated copies only; no JVM or GUI launch."""
from pathlib import Path
from contextlib import nullcontext
import argparse,fcntl,hashlib,json,shutil,zipfile,uuid
d=Path(__file__).resolve().parent;r=d.parent;gui=r/'qa-final-gui-prep';src=gui/'Full-next'
a=r/'qa-integrated-20261223/offline-1047bbfe-full/riftstrata-0.19.1-candidate-complete.jar'
b=d/'build/NEVER-SHIP-Salt287-B-complete.jar';o=d/'build/obs-forward.jar'
stocksha='98d39e2041c4a04246d5f798509b02368908c4570f542639f077497a3e99ff19'
def h(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def tree(p):
 return hashlib.sha256(''.join(h(f)+' '+str(f.relative_to(p))+'\n' for f in sorted(p.rglob('*')) if f.is_file() and f.name!='session.lock').encode()).hexdigest()
def prep(arm):
 assert h(a)==stocksha
 main=a if arm=='A' else b
 wanted={'dev/riftstrata/world/wildweapons/WildWeaponItems$Bottle.class','dev/riftstrata/world/crafts/rites/SoulFireRites.class'}
 with zipfile.ZipFile(a) as original,zipfile.ZipFile(b) as overlay,zipfile.ZipFile(o) as fixture:
  assert original.namelist()==overlay.namelist()
  assert {p for p in original.namelist() if original.read(p)!=overlay.read(p)}==wanted
  assert fixture.testzip() is None and 'privateqa/salt287/SaltWatch.class' in fixture.namelist()
 world=src/'instance/saves/gui-sequence-synthetic';lock_path=world/'session.lock'
 with (lock_path.open('rb') if lock_path.exists() else nullcontext()) as lock:
  if lock is not None:fcntl.lockf(lock,fcntl.LOCK_SH|fcntl.LOCK_NB)
  donor=tree(world)
  out=gui/('Run-Salt287-'+arm+'-98d')
  assert not out.exists()
  out.mkdir();inst=out/'instance';inst.mkdir()
  for name in ('dummy.conf','client_driver.py','native_input.py','relative_mouse.py','clipboard-driver-supported'):
   shutil.copyfile(src/name,out/name)
  for name in ('config','defaultconfigs','resourcepacks'):shutil.copytree(src/'instance'/name,inst/name)
  lines=(src/'instance/options.txt').read_text().splitlines()
  settings={'fov':'0.0','showSubtitles':'true','renderDistance':'4','simulationDistance':'5','pauseOnLostFocus':'false','key_key.use':'key.mouse.right','guiScale':'1'}
  (inst/'options.txt').write_text('\n'.join([q for q in lines if q.split(':',1)[0] not in settings]+[f'{k}:{v}' for k,v in settings.items()])+'\n')
  saved=inst/'saves/Salt280Synthetic';shutil.copytree(world,saved,ignore=shutil.ignore_patterns('session.lock'))
  assert tree(saved)==tree(world)==donor and (lock is not None or not lock_path.exists())
 for name in ('mods','tmp','logs','screenshots'):(inst/name).mkdir()
 (inst/'private-salt287.sentinel').write_text(donor+'\n')
 shutil.copyfile(main,inst/'mods'/main.name);shutil.copyfile(o,inst/'mods'/o.name)
 args=[arg.replace(str(src),str(out)) for arg in json.loads((src/'client-launch.json').read_text())]
 player=str(uuid.UUID(args[args.index('--uuid')+1]))
 assert player=='29553319-af1c-3b7e-bdd8-36de7bfa00a1'
 args[1:1]=['-Dprivateqa.salt287=true','-Dprivateqa.salt287.world=Salt280Synthetic','-Dprivateqa.salt287.player='+player]
 if '--quickPlaySingleplayer' in args:args[args.index('--quickPlaySingleplayer')+1]='Salt280Synthetic'
 else:args+=['--quickPlaySingleplayer','Salt280Synthetic']
 assert args[args.index('--gameDir')+1]==str(inst) and args[args.index('--accessToken')+1]=='0'
 (out/'client-launch.json').write_text(json.dumps(args,indent=2)+'\n')
 receipt=dict(arm=arm,base_sha=stocksha,selected_jar=h(main),observer_sha=h(o),donor_tree=donor,player=player,options_sha=h(inst/'options.txt'),gui_started=False)
 (out/'salt-prep.json').write_text(json.dumps(receipt,indent=2)+'\n')
 print(out,json.dumps(receipt))
if __name__=='__main__':
 p=argparse.ArgumentParser();p.add_argument('arm',choices=['A','B']);prep(p.parse_args().arm)
