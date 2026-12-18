from pathlib import Path
from time import sleep,time
import re
assert Path('winter.lab').exists()
p=Path('input.txt')
def send(s):
    while p.exists():sleep(.05)
    p.write_text(s)
    print(s,flush=True)
start=time()
a=0
controls=[(10,'hold'),(115,'release'),(132,'hold'),(220,'release'),(240,'hold'),(270,'release'),(292,'hold'),(420,'release'),(450,'sword')]
import sys
record = '--record' in sys.argv
if 'forest' in sys.argv:
    a=1
    controls=[(130,'hold'),(160,'release'),(170,'hold'),(200,'release'),(210,'hold'),(240,'release'),(810,'exit')]
while time()-start<200:
    sleep(.08)
    if not Path('client.log').exists():continue
    log=Path('client.log').read_bytes().replace(b'\0',b'').decode('gb18030',errors='ignore')
    if 'views' in sys.argv:
        if a==0 and 'VIEW_READY' in log:
            sleep(1)
            record and send('film')
            a=1
        if a==1 and '[Server] REPEAT' in log:
            send('use')
            sleep(.45)
            send('use')
            a=2
        if '[Server] VIEW_DONE' in log:
            send('exit')
            break
        continue
    if 'crystal' in sys.argv:
        if a==0 and 'SNOW_READY' in log:
            sleep(16)
            record and send('film')
            a=1
            controls=[(48,'hold'),(75,'release'),(86,'hold'),(115,'release'),(300,'sword')]
        if a==1 and '[Server] CRYSTAL_READY' in log:
            sleep(2)
            send('use')
            a=2
        t=re.findall(r'ICE (\d+)',log)
        if t and controls and int(t[-1])>=controls[0][0]:send(controls.pop(0)[1])
        if '[Server] CRYSTAL_DOWN' in log:
            send('stop')
            sleep(3)
            send('exit')
            break
        continue
    if 'duel' in sys.argv:
        if a==0 and '[Server] DUEL_READY' in log:
            record and send('film')
            sleep(.5)
            send('use')
            a=1
            walking=blocking=False
        if '[Server] IRON_WIN' in log or '[Server] DOWN_PLAYER' in log or ('DUEL ' in log and 'Dev被独眼巨鹿' in log):
            send('stop')
            sleep(3)
            send('exit')
            break
        rows=re.findall(r'DUEL (\w+) (\d+) [^\n]*?\[([^\]]+)\][^\n]*?\[([^\]]+)\]',log)
        if a and rows:
            action,t,boss,player=rows[-1]
            gap=float(player.split(',')[2][:-1])-float(boss.split(',')[2][:-1])
            mobile='mobile' in sys.argv
            if mobile:
                dodge=action=='pound' and 15<=int(t)<=33
                step='back' if dodge else 'advance' if gap>3.9 else 'stand'
                if 'flank' in sys.argv:
                    if 'early' in sys.argv and action=='pound' and 11<=int(t)<=34:
                        step='back'
                    dx=float(player.split(',')[0][:-1])-float(boss.split(',')[0][:-1])
                    if action=='fissure' and 13<=int(t)<=29:
                        step='left'
                    elif action=='rake' and (5 if 'early' in sys.argv else 10)<=int(t)<=(28 if 'early' in sys.argv else 27):
                        step='back'
                    elif abs(dx)>.68:
                        step='right' if dx<0 else 'left'
                if walking!=step:
                    send(step)
                    walking=step
            elif a==1 or walking!=(gap>3.9):
                walking=gap>3.9
                send('advance' if walking else 'stand')
            guard=(action=='swipe' and int(t)<24) or (not mobile and action=='pound' and int(t)<36)
            if a==1 or guard!=blocking:
                blocking=guard
                send('guard' if guard else 'sword')
            a=2
        continue
    if a==1 and 'gallery'  in sys.argv and 'GALLERY_READY' in log:
        sleep(3)
        record and send('film')
        sleep(1)
        send('use')
        a=2
    if 'restore' in sys.argv:
        if a==0 and '[Server] TABLE' in log:
            record and send('film')
            for cmd in ['use','hostile_flare','take','eyebrella','take','close']:
                sleep(.75)
                send(cmd)
            a=1
        if '[Server] DONE' in log:
            send('exit')
            break
        continue
    if a==0 and 'WINTER_READY' in log:
        sleep(3)
        record and send('film')
        sleep(1)
        send('use')
        a=1
    t=re.findall(('FOREST ' if 'forest' in sys.argv else 'WIN ')+'(\\d+)',log)
    if t and controls and int(t[-1])>=controls[0][0]:
        send(controls.pop(0)[1])
        if not controls and 'forest' in sys.argv:break
    if '[Server] DOWN' in log:
        send('stop')
        sleep(4)
        send('pause')
        break
