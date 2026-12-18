"""Check real tick traces from -PaerialTest, plus fresh independent boss regressions."""
from pathlib import Path
from collections import defaultdict
import math, sys, subprocess

base=Path(sys.argv[1]) if len(sys.argv)>1 else Path(__file__).resolve().parents[1]/'evidence/v0.4.0-dev'
def read(name):
    return (base/(name+'.log')).read_text(encoding='utf8')

rows=defaultdict(list)
events=defaultdict(list)
for line in read('air').splitlines():
    r=line.split()
    if r[0]=='AIR': rows[r[1]].append(r)
    if r[0]=='EVENT': events[r[1],int(r[3])].append(r)

audio={(s[1],int(s[3])):int(s[2]) for l in read('air').splitlines()
       if (s:=l.split())[0]=='AUDIO' and s[4]=='ray_lock'}
assert len(audio)==16
for key,part in events.items():
    lock=next(int(r[2]) for r in part if r[4]=='LOCK')
    assert abs(audio[key]-lock)<=2,key

for name in ('straight','diagonal','high','near','shield','wall','side','repeat','evade','creative','death','save'):
    trace=rows[name]
    assert trace and len(trace)==int(trace[-1][2])-int(trace[0][2])+1
    if name in ('creative','death'):
        assert trace[-1][4]=='CANCEL' and not any(r[4]=='DASH' for r in trace)
        continue
    n=3 if name in ('repeat','evade') else 1
    losses=[(int(b[2]),float(a[14])-float(b[14])) for a,b in zip(trace,trace[1:]) if float(a[14])>float(b[14])]
    expected=n if name in ('straight','diagonal','high','near','repeat') else 0
    assert len(losses)==expected and all(d==5 for t,d in losses),(name,losses)
    for i in range(1,n+1):
        part=events[name,i]
        ev={e[4]:e for e in part}
        assert len(part)==len(ev) and int(ev['LOCK'][2])-int(ev['WARNING'][2])==10
        assert int(ev['PASS'][2])-int(ev['LOCK'][2])==12
        assert ev['LOCK'][8:11]==ev['PASS'][8:11]
        direction=list(map(float,ev['LOCK'][8:11]))
        for r in trace:
            if int(r[3])!=i or r[4] not in ('DASH','BRAKE'): continue
            delta=list(map(float,r[9:12]))
            assert math.hypot(*delta)<=1.801
            assert abs(math.hypot(*delta)-sum(a*b for a,b in zip(delta,direction)))<.001,(name,r)
        if name=='save': continue
        assert ('CONTACT' in ev)==(expected>0 or name=='shield'),name
        stop=ev['STOP']
        print(name,i,'lock',ev['LOCK'][2],'from',ev['PASS'][5:8],'to',stop[5:8],
              'contact',ev.get('CONTACT',['','','-'])[2],'hp',stop[11])
    if name!='save':
        assert sum(r[4]=='RECOVERY' for r in trace)==32
        if name not in ('side','evade','wall'): assert sum(r[4]=='RECOVERY' and r[15]=='true' for r in trace)>=20,name
assert int(rows['shield'][-1][16])>0
assert max(float(r[8]) for r in rows['wall'])<=6.51
assert any(e[4]=='BLOCKED' for e in events['wall',1])
assert sum(r[4]=='REPOSITION' for r in rows['repeat'])==36
assert abs(float(rows['side'][-1][12])-.5)>1
uid=read('air').split('SAVE cancelOnLoad=')[1].split()[0]
assert 'cancelled='+uid+' hp=20.0' in read('airload') and 'safe=20.0 remaining=0' in read('airload')
print('PASS pursuit geometry, contact, shield, dodges, recovery, cancellation and reload')

for case in ('side','evade'):
    closing=[l.split() for l in read('counter').splitlines() if l.startswith('AIR '+case+' ')]
    assert closing and all(float(r[14])==20 for r in closing)
    opportunity=sum(r[4]=='RECOVERY' and r[15]=='true' for r in closing)
    assert opportunity>0
    print('PASS',case,'ticks in sword reach after closing',opportunity)
waves=read('retune')
assert 'OVERLAP' not in waves and 'clipped=true' in waves
for label in ('diagonal','wall','grove','slope'):
    case=[s.split() for s in waves.splitlines() if s.startswith('WAVE '+label+' ')]
    assert case and all(float(r[5])==20 for r in case),label
    assert all(r[3] in ('CRUISE','WEAVE','MOLT','BRAKE','GLIDE') for r in case)
    if label=='diagonal':
        assert sum(r[3]=='WEAVE' for r in case)==100 and min(float(r[6]) for r in case)<75
subprocess.run([sys.executable,str(Path(__file__).with_name('check_encounter.py')),str(base/'suite.log'),str(base/'reload.log')],check=True)
print('PASS guardian and ray regressions')
