#!/usr/bin/env python3
"""Opt-in synthetic profile flow. Chunk tickets here simulate approaching coordinates; production never sets them."""
from pathlib import Path
import hashlib
import json
import re
import shutil
import subprocess
import sys
import threading
import time

base=Path.cwd()
jar, observer, data, fixture, java, output=(Path(x).resolve() for x in sys.argv[1:7])
seed,vx,vz,rx,rz=map(int,sys.argv[7:12])
near=tuple(map(int,sys.argv[12:16]))
output.mkdir()
(output/'libraries').symlink_to(data/'libraries',target_is_directory=True)
(output/'mods').mkdir()
shutil.copy2(jar,output/'mods'/jar.name)
shutil.copy2(observer,output/'mods'/observer.name)
(output/'eula.txt').write_text('eula=true\n')
(output/'server.properties').write_text(f'level-seed={seed}\nlevel-name=wayfinding\nlevel-type=minecraft:normal\nserver-ip=127.0.0.1\nserver-port=25594\nonline-mode=false\nview-distance=3\nsimulation-distance=3\nmax-tick-time=180000\n')
if fixture.is_dir():
    shutil.copytree(fixture,output/'wayfinding')

def digest(p): return hashlib.sha256(p.read_bytes()).hexdigest()
def header(x,z):
    reg=output/'wayfinding'/'region'/f'r.{x>>9}.{z>>9}.mca'
    if not reg.is_file(): return 0
    with reg.open('rb') as f:
        f.seek(4*(((z>>4)&31)*32+((x>>4)&31)))
        return int.from_bytes(f.read(4),'big')

receipt={'candidate':digest(jar),'observer':digest(observer),'seed':seed,'preexisting':[header(vx,vz),header(rx,rz)],'tests':[]}

def execute(log,cold):
    with log.open('w',buffering=1) as fp:
        p=subprocess.Popen([java,'-Xms384m','-Xmx1600m','-XX:ActiveProcessorCount=2',
             '@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=output,
              stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1)
        lines=[]
        cv=threading.Condition()
        def reader():
            for line in p.stdout:
                fp.write(line)
                with cv:
                    lines.append(line)
                    cv.notify_all()
        t=threading.Thread(target=reader,daemon=True)
        t.start()
        def wait(pattern,start=0,seconds=140):
            pattern=re.compile(pattern); until=time.monotonic()+seconds
            with cv:
                while True:
                    for line in lines[start:]:
                        if pattern.search(line): return line.strip()
                    if p.poll() is not None: raise RuntimeError(f'Process exit {p.returncode}, looking for {pattern.pattern}')
                    left=until-time.monotonic()
                    if left<=0: raise TimeoutError(pattern.pattern)
                    cv.wait(min(2,left))
        def action(cmd,pattern=None):
            start=len(lines); fp.write(f'QA> {cmd}\n')
            p.stdin.write(cmd+'\n'); p.stdin.flush()
            if pattern: return wait(pattern,start)
        def tickets(add,x,z,n):
            action(f'forceload {"add" if add else "remove"} {x-n} {z-n} {x+n+15} {z+n+15}',
                r'Marked .* chunks? .*force' if add else r'Unmarked .* chunks?')
        def probe(x,z,target='corruption_ravine',dimension='overworld'):
            time.sleep(2)
            out=action(f'execute in minecraft:{dimension} positioned {x} 70 {z} run wayfindingprobe {target}',r'N1 RESULT')
            receipt['tests'].append(out); print(out,flush=True)
            return out
        try:
            print(wait(r'Done \(.+\)! For help',seconds=380),flush=True)
            if cold:
                probe(vx,vz)
            else:
                tickets(True,vx,vz,16)
                probe(vx,vz)
                tickets(True,rx,rz,16)
                probe(vx,vz)
                probe(rx,rz)
                tickets(False,rx,rz,16)
                tickets(False,vx,vz,16)
                time.sleep(4)
                probe(vx,vz)
                probe(vx,vz,dimension='the_nether')
                probe(vx,vz,target='not_a_known_target')
                action('save-all flush','Saved the game')
                if near:
                    ax,az,bx,bz=near
                    tickets(True,ax,az,16)
                    tickets(True,bx,bz,24)
                    action('save-all flush','Saved the game')
                    probe(ax,az)
                    tickets(False,ax,az,16)
                    tickets(False,bx,bz,24)
        finally:
            if p.poll() is None:
                action('stop')
                try: p.wait(timeout=120)
                except subprocess.TimeoutExpired: p.terminate(); p.wait(timeout=20)
            t.join(timeout=4)
        return p.returncode

logs=[output/'warm.log',output/'cold.log']
receipt['exit']=[execute(logs[0],False),execute(logs[1],True)]
receipt['logs']={log.name:digest(log) for log in logs}
receipt['saved_region_headers']=[header(vx,vz),header(rx,rz)]
tests=receipt['tests']
entry_pattern=r'phase=ENTRANCE evidence=verified_corruption anchor=(BlockPos\{[^}]+\})'
candidate_entries=[re.search(entry_pattern, line) for line in tests]
receipt['verified_reopen']=(len(tests)>=7 and bool(candidate_entries[-1]) and any(
    match and match.group(1)==candidate_entries[-1].group(1) for match in candidate_entries[:-1]))
receipt['wrong_dimension_rejected']=any('phase=UNAVAILABLE evidence=wrong_dimension' in line for line in tests)
receipt['unknown_origin_rejected']=any('phase=UNAVAILABLE evidence=unknown_target' in line for line in tests)
receipt['positive_selector']=any('phase=AREA evidence=placement_candidate' in line
    or 'phase=ENTRANCE evidence=verified_corruption' in line for line in tests)
receipt['verdict']='PASS' if (all(receipt[field] for field in ('verified_reopen','wrong_dimension_rejected',
    'unknown_origin_rejected','positive_selector')) and receipt['exit']==[0,0]) else 'HOLD'
(output/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n')
sys.exit(max(receipt['exit']) or int(receipt['verdict']!='PASS'))
