"""Private native screenshot/input procedure for assigned isolated GUI. No game launch or installation."""
import argparse,json,subprocess,sys,time
from pathlib import Path
P=argparse.ArgumentParser()
P.add_argument('driver',type=Path)
P.add_argument('stage',choices=['setup','tooltip','crossbow','rocket','bow','enchanted','finish'])
P.add_argument('--execute',action='store_true')
P.add_argument('--locale',choices=['zh_cn','en_us'],default='zh_cn')
P.add_argument('--layout',type=Path)
P.add_argument('--use-key',default='r')
P.add_argument('--slot',type=int,nargs='+')
a=P.parse_args();d=a.driver.resolve()
names=['nightwatch','pale-hunter','deep-well','gravedigger','funeral-bell','nameless','ash-oath','silverlight','armor-piercing','ringing','holy-salt','corrosion']
def ops(rows):
    if not a.execute:return print(json.dumps(rows,ensure_ascii=False))
    assert (d/'GUI-SLOT-APPROVED').is_file(), 'Only a root-assigned private QA GUI slot'
    avail=int(next(x.split()[1] for x in Path('/proc/meminfo').read_text().splitlines() if x.startswith('MemAvailable:')))
    assert avail>=1536*1024 or a.stage=='finish','memory below safe threshold'
    result=subprocess.run([sys.executable,'-B',str(d/'native_input.py'),*rows],cwd=d,capture_output=True,text=True,timeout=100)
    print(result.stdout,end='');print(result.stderr,end='',file=sys.stderr)
    if result.returncode or ' ERROR ' in result.stdout:raise RuntimeError('native input failure')
def command(cmd,marker=None):
    line=('paste ' if (d/'clipboard-driver-supported').exists() else 'text ')+cmd
    log=d/'instance/logs/latest.log'
    offset=log.stat().st_size if a.execute else 0
    ops(['key slash','wait .7',line,'key Return','wait .8'])
    if a.execute and marker:
        for _ in range(15):
            with log.open('rb') as f:f.seek(offset);content=f.read().decode(errors='replace')
            if marker in content:return
            time.sleep(.3)
        raise RuntimeError('No actual server log acknowledgement '+marker)
def cap(name):return ['shot '+a.locale+'-'+name]
def use(on):return ('down ' if on else 'up ')+a.use_key
if a.stage=='setup':
    command('function wild258gui:setup','WILD258GUI_SETUP_OK')
    ops(['key e','wait 1']+cap('inventory-layout'))
if a.stage=='tooltip':
    assert a.layout, 'Measure 12 actual inventory coordinates from setup screenshot'
    loc=json.loads(a.layout.read_text());assert len(loc)==12
    for i,(x,y) in enumerate(loc):
        if a.slot and i not in a.slot:continue
        ops([f'move {x} {y}','wait .5']+cap(names[i]+'-normal')+['down Shift_L','wait .65']+cap(names[i]+'-shift')+['up Shift_L','wait .2'])
if a.stage=='crossbow':
    command('function wild258gui:ordinary','WILD258GUI_ORDINARY_OK')
    ops(['key 1','wait .5']+cap('crossbow-idle')+[use(True),'wait .22']+cap('crossbow-pull0')+['wait .48']+cap('crossbow-pull1')+['wait .8']+cap('crossbow-full-pull')+['wait .6',use(False),'wait .4']+cap('crossbow-loaded')+[use(True),'wait .12',use(False),'wait .4']+cap('crossbow-fired'))
if a.stage=='rocket':
    command('function wild258gui:rocket','WILD258GUI_ROCKET_OK')
    ops(['key 1','wait .25',use(True),'wait 2',use(False),'wait .4']+cap('crossbow-rocket-loaded'))
if a.stage=='bow':
    command('function wild258gui:ordinary','WILD258GUI_ORDINARY_OK')
    ops(['key 2','wait .5']+cap('bow-idle')+[use(True),'wait .18']+cap('bow-pull0')+['wait .55']+cap('bow-pull1')+['wait .65']+cap('bow-full-pull')+[use(False),'wait .5']+cap('bow-fired'))
if a.stage=='enchanted':
    command('item replace entity @s hotbar.2 with riftstrata:deep_well_staff{Enchantments:[{id:"riftstrata:mana_efficiency",lvl:3s}]}')
    ops(['key e','wait .65']+cap('enchanted-layout'))
if a.stage=='finish':
    ops([use(False),'up Shift_L','key Escape','wait .75']+cap('finish-menu'))
