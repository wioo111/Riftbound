"""Check recorded 0.4.0 client runs. No simulated combat or replacement of live tests."""
from pathlib import Path
import hashlib
import re

root = Path(__file__).resolve().parents[1]
base = root/'evidence/v0.4.0'

def log(name):
    return (base/(name+'.log')).read_text(encoding='utf8')

def rows(name):
    return [s.split() for s in log(name).splitlines() if s.startswith('EYE ')]

def passes(sequence):
    return [int(r[7]) for r in sequence if r[3:5]==['rush','0']]

gallery, reload_run, hard = map(rows, ('gallery','reload','hard'))
assert [s for s in log('gallery').splitlines() if s.startswith('USE ')] == [
    'USE 330 FAIL left=1', 'USE 345 CONSUME left=0', 'USE 345 FAIL left=1']
for seq in (gallery, hard):
    assert all(any(r[3:5]==['transform',str(age)] and r[6]==teeth for r in seq)
               for age,teeth in ((26,'false'),(27,'true'),(54,'true')))
assert gallery[-1][3:5]==['rush','1'] and gallery[-1][5]==reload_run[0][5]
assert reload_run[0][3:5]==['idle','0'] and reload_run[0][6:8]==['true','0']
assert gallery[-1][12]==reload_run[0][12]
assert all(r[3]=='idle' for r in reload_run if 91<=int(r[2])<105)
assert reload_run[-1][3]=='death' and reload_run[-1][-1]=='true'
assert '1234' in ''.join(map(str,passes(hard)))
assert any(r[7]=='4' and r[12]=='28.00' for r in hard)
assert any(float(r[11])<float(prev[11]) and prev[3]=='rush' for prev,r in zip(hard,hard[1:]))
print('PASS summon conditions, change at age 27, interrupt, save, death, hard chain',passes(hard))

duel=log('duel')
assert 'SUMMON CONSUME remaining=0' in duel and 'removed=true adv=true' in duel
assert [int(r[5]) for r in map(str.split,duel.splitlines()) if r[0]=='DUEL'
        and r[2:5]==['rush','0','true']][:3]==[1,2,3]
for form in ('iris','jaw'):
    for side in ('front','back','above','below','side','angle'):
        assert (base/'screenshots'/f'eye_{form}_{side}.png').read_bytes().startswith(b'\x89PNG')
print('PASS three passes, iron kit kill, 12 game views')

prod=log('production')
for mark in ('RIFT_SURVIVAL_SUMMON','RIFT_PICKUP_ADV','RIFT_RESTORED'):
    assert mark in prod
hp=list(map(int,re.findall(r'RIFT_HP (\d+)',prod)))
assert len(hp)>2 and max(hp)>80>min(hp) and hp==sorted(hp,reverse=True)
assert hashlib.sha256((root/'artifacts/riftstrata-0.4.0.jar').read_bytes()).hexdigest() in prod
print('PASS packaged Forge summon, HP samples, loot and advancement after reload')

waves=log('waves')
assert 'OVERLAP' not in waves and 'clipped=true' in waves
assert len({s.split()[1] for s in waves.splitlines() if s.startswith('WAVE ')})==12
saved=waves.split('saving=')[-1].split()[0]
assert all(f'CASE resume {t} {saved} CRUISE' in log('resume') for t in (1,30))
print('PASS 12 ray scenes including guardian coexistence, clipped wave and save recovery')
