"""Make repeatable native GUI inputs; --execute is allowed only in the root-assigned QA window."""
from pathlib import Path
import argparse,json,re,subprocess,sys,time
p=argparse.ArgumentParser()
p.add_argument('driver',type=Path)
p.add_argument('stage',choices=['matrix-open','matrix','lamp-potion','eye','feather','bench-open','custom-click','leave','exit'])
p.add_argument('--locale',choices=['zh_cn','en_us'],default='zh_cn')
p.add_argument('--size',nargs=4,type=int,metavar=('X','Y','W','H'),default=(213,120,854,480))
p.add_argument('--scale',type=int,choices=(1,2),default=1)
p.add_argument('--select',nargs='+',type=int);p.add_argument('--slot0',nargs=2,type=int,metavar=('FIRST_ITEM_X','FIRST_ROW_Y'))
p.add_argument('--click',nargs=2,type=int);p.add_argument('--label',default='control');p.add_argument('--execute',action='store_true')
p.add_argument('--approved',action='store_true');a=p.parse_args()
d=a.driver.resolve(); x,y,w,h=a.size
ids='blind_eye ash_pocket_watch hunter_finger silent_copper_bell drowned_heart rift_featherbone blood_rosary old_king_seal miners_lamp star_fragment iron_coffin_nail hollow_mask'.split()
opt=d/'instance/options.txt'
def opts():
 return dict(line.split(':',1) for line in opt.read_text().splitlines() if ':' in line)
def run(lines):
 if not a.execute:print(json.dumps(lines,ensure_ascii=False));return
 assert a.approved and d.is_dir() and (d/'GUI-SLOT-APPROVED').is_file() and (d/'clipboard-driver-supported').is_file(),'missing explicit GUI/clipboard approval'
 assert 'qa-final-gui-prep' in d.parts and 'Full-next' not in d.parts,'use your own copy of the isolated GUI'
 settings=opts()
 assert settings['key_key.use']=='key.keyboard.r' and settings['key_key.swapOffhand']=='key.keyboard.f',('unexpected controls',settings.get('key_key.use'),settings.get('key_key.swapOffhand'))
 assert settings['key_key.sneak']=='key.keyboard.left.shift'
 assert settings['key_key.inventory']=='key.keyboard.e'
 if a.stage in ('matrix','matrix-open'):
  assert settings['lang']==a.locale and int(settings['guiScale'])==a.scale,(settings['lang'],settings['guiScale'])
 if a.stage not in ('leave','exit'):
  mem=int(next(s.split()[1] for s in Path('/proc/meminfo').read_text().splitlines() if s.startswith('MemAvailable:')))
  if mem<1536*1024:raise RuntimeError('memory below 1536 MiB; stop via normal Save and Quit')
 log=d/'instance/logs/latest.log'
 logpos=log.stat().st_size
 tool=subprocess.run([sys.executable,'-B',str(d/'native_input.py'),*lines],cwd=d,text=True,capture_output=True,timeout=100)
 print(tool.stdout,end='');print(tool.stderr,end='',file=sys.stderr)
 if tool.returncode or ' ERROR ' in tool.stdout:raise RuntimeError('native input failed')
 if any(line.startswith('paste function guiseq:') for line in lines):
  name=next(line.split(':')[-1] for line in lines if line.startswith('paste function guiseq:'))
  for _ in range(14):
   with log.open('rb') as f:
    f.seek(logpos); delta=f.read().decode('utf-8',errors='replace')
   if any('Server thread/INFO' in line and 'QA fixture '+name+' ready' in line for line in delta.splitlines()):break
   if re.search(r'Unknown (or incomplete|function)|未知或不完整',delta):raise RuntimeError('fixture command rejected: '+name)
   time.sleep(.25)
  else:raise RuntimeError('no actual server acknowledgement for '+name)
def fn(s):run(['key slash','wait .45','paste function guiseq:'+s,'key Return','wait .8'])
def snap(name):return 'shot relic261-'+a.locale+'-s'+str(a.scale)+'-'+name
if a.stage=='matrix-open':
 fn('qa256_grid');run(['key e','wait .5',snap('layout-before-hover')])
if a.stage=='matrix':
 l=x+(w-176*a.scale)//2;t=y+(h-166*a.scale)//2
 x0,y0=a.slot0 or (l+16*a.scale,t+92*a.scale)
 seq=a.select or list(range(12)); assert len(set(seq))==len(seq) and all(0<=i<12 for i in seq)
 for i in seq:
  xp=x0+(i%9)*18*a.scale; yp=y0+(i//9)*18*a.scale
  run([f'move {xp} {yp}','wait .55',snap(ids[i]+'-normal'),'down Shift_L','wait 1.7',snap(ids[i]+'-shift'),'up Shift_L','wait .2'])
if a.stage=='lamp-potion':
 fn('qa256_cave')
 run(['key 1','wait .3',snap('lamp-off'),'key f','wait 1.45',snap('lamp-on'),'key 9','key f','wait .7',snap('lamp-removed'),
      'key f','wait 1.3','key 2','wait .25',snap('potion-before-use'),'down r','wait 2.3','up r','wait .4',snap('actual-potion-used'),
      'key 3','key f','wait .65',snap('potion-after-offhand-shield'),'key e','wait .4',snap('potion-glass-bottle-and-effect'),'key e'])
if a.stage=='eye':
 fn('qa256_eye')
 run(['key 4','key f','wait .55',snap('eye-standing'),'down Shift_L','wait .22']+
     [v for i in range(10) for v in (snap('eye-crouch-'+str(i)),'wait .26')]+
     ['up Shift_L','key 3','key f','wait .9',snap('eye-release-shield')])
if a.stage=='feather':
 fn('qa256_pad')
 run(['key F3','wait .4','key 1',snap('feather-baseline-floor')])
 for label,change in [('ordinary',[]),('feather',['key f']),('removed',['key f'])]:
  run(change+['wait .2','down space','wait .10','up space']+
      [v for i in range(8) for v in (snap(label+'-jump-'+str(i)),'wait .085')]+['wait 1.1',snap(label+'-landed')])
 run(['key F3'])
if a.stage=='bench-open':
 fn('qa261_bench_abys');run([snap('bench-crosshair'),'key r','wait .55',snap('bench-recipe-book-layout')])
if a.stage=='custom-click':
 assert a.click
 run([f'click {a.click[0]} {a.click[1]}','wait .6',snap(a.label)])
if a.stage=='leave':run(['up r','up Shift_L','up space','key Escape','wait .55',snap('leave-checkpoint')])
if a.stage=='exit':
 assert a.click,'supply Save and Quit coordinates from verified screenshot'
 run([f'click {a.click[0]} {a.click[1]}','wait 2',snap('exit-to-title')])
