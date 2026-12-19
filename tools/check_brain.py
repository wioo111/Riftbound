"""Brain-only build-independent checks. The Java roster tests the production class."""
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / 'src/main/resources'
ASSETS = RES / 'assets/riftbound'
DATA = RES / 'data/riftbound'

def load(path):
    return json.loads(path.read_text(encoding='utf8'))

def check_resources():
    expected = dict(brain_of_cthulhu={'brain.idle':38,'brain.open':26,'brain.exposed':32,
                                    'brain.windup':24,'brain.lunge':12,'brain.recover':24,'brain.death':20},
                    brain_guard={'guard.orbit':18,'guard.charge':12})
    files = []
    for eid, lengths in expected.items():
        geo=ASSETS/f'geo/{eid}.geo.json'
        animation=ASSETS/f'animations/{eid}.animation.json'
        skin=ASSETS/f'textures/entity/{eid}.png'
        files += [geo,animation,skin]
        g=load(geo)['minecraft:geometry'][0]
        assert g['description']['identifier']==f'geometry.{eid}'
        seen=set()
        desc=g['description']
        for b in g['bones']:
            assert b['name'] not in seen and b.get('parent','') in seen|{''}
            seen.add(b['name'])
            for c in b['cubes']:
                x,y,z=c['size']; u,v=c['uv']
                assert min(x,y,z)>0 and u>=0 and v>=0
                assert u+2*(x+z)<=desc['texture_width'] and v+y+z<=desc['texture_height']
        assert len(seen)>= (10 if eid=='brain_of_cthulhu' else 2)
        with Image.open(skin) as im:
            assert im.size==(desc['texture_width'],desc['texture_height'])
            im.verify()
        clips=load(animation)['animations']
        assert set(clips)==set(lengths)
        for cid, ticks in lengths.items():
            clip=clips[cid]
            assert round(clip['animation_length']*20)==ticks
            for name,channels in clip['bones'].items():
                assert name in seen
                assert all(0<=float(t)<=ticks/20 for ch in channels.values() for t in ch)
    brain = load(ASSETS/'animations/brain_of_cthulhu.animation.json')['animations']
    recover = brain['brain.recover']
    assert recover['loop'] is False
    assert recover['bones']['root']['position']['1.2']==brain['brain.exposed']['bones']['root']['position']['0.0']
    assert recover['bones']['core']['scale']['1.2']==brain['brain.exposed']['bones']['core']['scale']['0.0']
    for side in ('left','right'):
        assert recover['bones'][side]['rotation']['0.0']==recover['bones'][side]['rotation']['1.2']
        assert recover['bones'][side]['rotation']['1.2']==brain['brain.exposed']['bones'][side]['rotation']['0.0']
    for n in ('bloody_spine','neural_tissue','misdirection_focus'):
        model=ASSETS/f'models/item/{n}.json'
        tex=ASSETS/f'textures/item/{n}.png'
        assert load(model)['textures']['layer0']==f'riftbound:item/{n}'
        with Image.open(tex) as im:
            assert im.mode=='RGBA' and im.size==(32,32)
            im.verify()
        files += [model,tex]
    files += [ASSETS/'models/item/brain_of_cthulhu_spawn_egg.json']
    for n in ('bloody_spine','misdirection_focus'):
        p=DATA/f'recipes/{n}.json'; unlock=DATA/f'advancements/{n}_recipe.json'
        assert load(p)['result']['item']==f'riftbound:{n}'
        assert load(unlock)['rewards']['recipes']==[f'riftbound:{n}']
        files += [p,unlock]
    p=DATA/'advancements/see_through.json'
    assert load(p)['criteria']['kill']['conditions']['entity']['type']=='riftbound:brain_of_cthulhu'
    files.append(p)
    guard=DATA/'loot_tables/entities/brain_guard.json'; brain=DATA/'loot_tables/entities/brain_of_cthulhu.json'
    assert load(guard)['pools']==[]
    pool=load(brain)['pools'][0]
    assert pool['conditions'][0]['condition']=='minecraft:killed_by_player'
    assert pool['entries'][0]['name']=='riftbound:neural_tissue'
    files += [guard,brain]
    for lang in ('en_us','zh_cn'):
        p=ASSETS/f'lang/{lang}.json'
        assert all(k in load(p) for k in ('riftbound.brain.depth','riftbound.brain.blink',
                                         'item.riftbound.misdirection_focus','entity.riftbound.brain_of_cthulhu'))
    before={p:hashlib.sha256(p.read_bytes()).hexdigest() for p in files}
    env=dict(os.environ,PYTHONDONTWRITEBYTECODE='1',PYTHONPATH=str(ROOT/'tools'))
    subprocess.run([sys.executable,str(ROOT/'tools/bosses/brain_of_cthulhu.py')],check=True,env=env)
    assert before=={p:hashlib.sha256(p.read_bytes()).hexdigest() for p in files}
    print(f'Brain resources: {len(files)} files, references/UV/timelines and exact regeneration passed')

TEST=r"""
package dev.riftbound.brain;
import java.util.UUID;
public final class BrainRosterChecks {
    private static int checked;
    private static void check(boolean condition) {
        if(!condition) throw new AssertionError("Brain guard check "+ (checked+1));
        checked++;
    }
    private static UUID id(int tag,int slot) { return new UUID(tag,slot); }
    public static void main(String[] args) {
        for(int n:new int[]{12,16,20}) {
            GuardRoster r=new GuardRoster(n);
            for(int i=0;i<n;i++) r.reserve(i,id(43,i));
            check(r.remaining()==n&&!r.clear());
            check(!r.defeat(0,id(99,0)));
            check(r.defeat(0,id(43,0)));
            check(!r.defeat(0,id(43,0))&&r.remaining()==n-1);
            check(!r.releaseMissing(0,id(43,0)));
            GuardRoster restored=new GuardRoster(n);
            restored.restoreMask(r.mask());
            for(int i=1;i<n;i++)restored.reserve(i,r.id(i));
            check(restored.defeated(0)&&restored.id(0)==null&&restored.owns(1,id(43,1)));
            check(restored.releaseMissing(1,id(43,1))&&restored.remaining()==n-1);
            restored.reserve(1,id(44,1));
            check(!restored.defeat(1,id(43,1))&&restored.owns(1,id(44,1)));
            check(restored.defeat(1,id(44,1)));
            for(int i=n-1;i>=2;i--)check(restored.defeat(i,id(43,i)));
            check(restored.clear()&&restored.remaining()==0);
        }
        System.out.println("Brain guard roster: "+checked+" assertions passed");
    }
}
"""

def check_roster(temp_parent):
    home=Path(os.environ['JAVA_HOME'])/'bin'
    java=str(home/('java.exe' if os.name=='nt' else 'java'))
    javac=str(home/('javac.exe' if os.name=='nt' else 'javac'))
    with tempfile.TemporaryDirectory(dir=temp_parent) as d:
        tmp=Path(d)
        harness=tmp/'BrainRosterChecks.java'
        harness.write_text(TEST,encoding='utf8')
        source=ROOT/'src/main/java/dev/riftbound/brain/GuardRoster.java'
        subprocess.run([javac,'-d',d,str(source),str(harness)],check=True)
        subprocess.run([java,'-cp',d,'dev.riftbound.brain.BrainRosterChecks'],check=True)

if __name__=='__main__':
    check_resources()
    base=Path(os.environ.get('BRAIN_TEST_TEMP',ROOT/'build'))
    base.mkdir(parents=True,exist_ok=True)
    check_roster(base)
