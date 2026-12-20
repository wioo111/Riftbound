"""Run bounded natural-generation checks against a real Forge production JAR."""
from __future__ import annotations

from argparse import ArgumentParser
from collections import deque
from contextlib import closing
from hashlib import sha256
from pathlib import Path
from queue import Empty, Queue
import gzip
import io
import json
import os
import re
import shutil
import socket
import subprocess
import threading
import time
import zlib

import nbtlib

STRUCTURE = "riftstrata:ancient_waystation"
JAVA_MASK = (1<<48)-1

def seeded_draw(state, bound):
    while True:
        state=(state*0x5DEECE66D+11)&JAVA_MASK
        bits=state>>17
        if bound&(bound-1)==0: return state, (bound*bits)>>31
        v=bits%bound
        if bits-v+(bound-1)<1<<31: return state,v

def ancient_conflict(seed, x, z):
    # 1.20.1 Minecraft ancient_cities: linear random-spread 24/8/20083232.
    tested=set()
    for a in range(x-8,x+9):
        for b in range(z-8,z+9):
            pair=a//24,b//24
            if pair in tested:continue
            tested.add(pair)
            u,v=pair
            state=((u*341873128712+v*132897987541+seed+20083232)^0x5DEECE66D)&JAVA_MASK
            state,i=seeded_draw(state,16)
            state,k=seeded_draw(state,16)
            c,d=24*u+i,24*v+k
            if max(abs(c-x),abs(d-z))<=8:return c,d
    return None

class Regions:
    def __init__(self, folder):
        self.folder=folder
        self.cache={}
    def chunk(self,x,z):
        if (x,z) in self.cache:return self.cache[x,z]
        p = self.folder / f"r.{x//32}.{z//32}.mca"
        if not p.exists():return None
        with p.open("rb") as f:
            f.seek(4*((x%32)+32*(z%32)))
            addr=int.from_bytes(f.read(3),"big")
            sectors=int.from_bytes(f.read(1),"big")
            if not addr or not sectors:return None
            f.seek(addr*4096)
            n=int.from_bytes(f.read(4),"big")
            kind=int.from_bytes(f.read(1),"big")
            if not n or n>sectors*4096:raise RuntimeError("Invalid sector size: "+p.name)
            packed=f.read(n-1)
        if kind==1:raw=gzip.decompress(packed)
        elif kind==2:raw=zlib.decompress(packed)
        elif kind==3:raw=packed
        else:raise RuntimeError("Unexpected region compression for small dedicated fixture")
        result=nbtlib.File.parse(io.BytesIO(raw))
        self.cache[x,z]=result
        return result
    def block_state(self,x,y,z):
        c=self.chunk(x//16,z//16)
        if c is None or str(c.get("Status","")).split(":")[-1]!="full":return None
        for sec in c["sections"]:
            if int(sec["Y"])==y//16:
                states=sec["block_states"]
                palette=states["palette"]
                if len(palette)==1: state=palette[0]
                else:
                    bits=max(4,(len(palette)-1).bit_length())
                    per=64//bits
                    i=(y%16)*256+(z%16)*16+x%16
                    entry=(int(states["data"][i//per])>>((i%per)*bits))&((1<<bits)-1)
                    state=palette[entry]
                return {"Name":str(state["Name"]),
                        "Properties":{str(k):str(v) for k,v in state.get("Properties",{}).items()}}
        return {"Name":"minecraft:air","Properties":{}}
    def block(self,x,y,z):
        s=self.block_state(x,y,z)
        return s["Name"] if s else None

def record_structure(instance,seed,origin):
    regions=Regions(instance/"world/region")
    a,b=(c//16 for c in origin)
    hits=[]
    for x in range(a-2,a+3):
        for z in range(b-2,b+3):
            c=regions.chunk(x,z)
            if not c:continue
            if str(c.get("Status","")).split(":")[-1]!="full":continue
            s=c.get("structures",{}).get("starts",{}).get(STRUCTURE)
            if s and s.get("id")==STRUCTURE:hits.append((x,z,s))
    if len(hits)!=1:raise RuntimeError(f"Expected one natural saved structure start, got {len(hits)}")
    x,z,start=hits[0]
    assert int(start["ChunkX"])==x and int(start["ChunkZ"])==z
    assert ancient_conflict(seed,x,z) is None, "Origin lies too close to vanilla ancient city placement candidate"
    children=start["Children"]
    names=[str(child.get("pool_element",{}).get("location","")) for child in children]
    assert len(names) in (1,2,3),names
    root_name=names[0]
    preserved,railway="riftstrata:ancient/waystation","riftstrata:ancient/waystation_railway"
    if root_name not in (preserved,railway):
        raise RuntimeError(f"Unexpected saved Ancient starter template: {root_name}")
    bb=children[0]["BB"]
    height=int(bb[4])-int(bb[1])+1
    # Older test-only candidates used the old ID for the larger template.
    # Never certify such starts as published-baseline legacy or current new saves.
    if height!=(35 if root_name==railway else 25):
        raise RuntimeError(f"Saved {root_name} has unexpected height {height}")
    def advance_upper(piece):
        return 10 if str(piece["pool_element"].get("location",""))==railway else 0
    def transform(piece,pt):
        sx,sy,sz=(int(piece[f"Pos{u}"]) for u in "XYZ")
        i,j,k=pt
        turn=str(piece["rotation"]).upper()
        i,k={"NONE":(i,k),"CLOCKWISE_90":(-k,i),"CLOCKWISE_180":(-i,-k),"COUNTERCLOCKWISE_90":(k,-i)}[turn]
        return sx+i,sy+j+(advance_upper(piece) if piece is children[0] else 0),sz+k
    def facing(piece,direction):
        order=("north","east","south","west")
        turn=str(piece["rotation"]).upper()
        return order[(order.index(direction)+("NONE","CLOCKWISE_90","CLOCKWISE_180","COUNTERCLOCKWISE_90").index(turn))%4]
    marker=(11,19,6)
    samples={}
    root=children[0]
    def check(piece,pt,wanted,props):
        world=transform(piece,pt)
        actual=regions.block_state(*world)
        if actual is None or actual["Name"]!=wanted or any(actual["Properties"].get(k)!=v for k,v in props.items()):
            raise RuntimeError(f"Natural missing/mismatched block at {world} in seed {seed}: {actual}, expected {wanted} {props}")
        samples[str(world)]=actual
    face=facing(root,"east")
    ladder={"facing":facing(root,"south"),"waterlogged":"false"}
    for local in (marker,(11,20,6),(11,1,6)):check(root,local,"minecraft:ladder",ladder)
    check(root,(15,1,6),"minecraft:sculk_sensor",{"waterlogged":"false"})
    check(root,(15,1,7),"minecraft:dispenser",{"facing":face})
    for y,half in ((1,"lower"),(2,"upper")):
        check(root,(19,y,7),"minecraft:iron_door",{"facing":face,"half":half,"hinge":"left","open":"false","powered":"false"})
    for pos in ((19,1,3),(19,2,3),(19,1,9),(19,2,9)):check(root,pos,"minecraft:air",{})
    for pos in ((17,1,6),(22,1,7)):check(root,pos,"minecraft:barrel",{"facing":"up"})
    for piece,name in zip(children,names):
        if name == "riftstrata:ancient/lower_court":
            check(piece,(4,2,8),"minecraft:spruce_stairs",
                  {"facing":facing(piece,"south"),"half":"bottom","shape":"straight","waterlogged":"false"})
    candidate=dict(seed=seed,locate_block=list(origin),start_chunk=[x,z],well=transform(root,marker),
                rotation=str(root["rotation"]).upper(),children=names,blocks=samples)
    if advance_upper(root):
        from railway_saved import inspect
        candidate["railway"]=inspect(regions, lambda t:transform(root,(t[0],t[1]-10,t[2])),
                                      candidate["rotation"])
    return candidate


def format_command(java,libs,temp):
    raw=(libs/"net/minecraftforge/forge/1.20.1-47.3.0/win_args.txt").read_text()
    args=[]
    for t in raw.split():
        if t=="-DlibraryDirectory=libraries": t="-DlibraryDirectory="+libs.as_posix()
        else:t=t.replace("libraries/", libs.as_posix()+"/")
        args.append(t)
    assert "forgeserver" in args and "1.20.1" in args and "47.3.0" in args
    return [str(java),"-Xms512m","-Xmx1792m","-XX:ActiveProcessorCount=3",
            f"-Djava.io.tmpdir={temp}",*args,"nogui"]

def run_seed(qa, java, libs, mods, eula, seed, previous=None, exercise_rail=False):
    root=qa/f"ancient-normal-{seed}"
    root.mkdir()
    temp=root/"temp";temp.mkdir()
    mp=root/"mods";mp.mkdir()
    for f in mods:shutil.copyfile(f,mp/f.name)
    if eula.read_text().strip()!="eula=true":raise RuntimeError("No accepted project test EULA")
    shutil.copyfile(eula,root/"eula.txt")
    with closing(socket.socket()) as port:
        port.bind(("127.0.0.1",0)); n=port.getsockname()[1]
    cfg={
        "server-ip":"127.0.0.1","server-port":n,"online-mode":"true","white-list":"true",
        "enforce-whitelist":"true","enable-rcon":"false","enable-query":"false","max-players":1,
        "view-distance":5,"simulation-distance":4,"level-type":"minecraft:normal","level-name":"world",
        "level-seed":seed,"generate-structures":"true","gamemode":"survival","spawn-protection":0}
    (root/"server.properties").write_text("".join(f"{k}={v}\n" for k,v in cfg.items()),encoding="ascii")
    q=Queue()
    exercise_result=None
    wait_start=time.monotonic()
    with (root/"forge.log").open("xb") as log:
        env=dict(os.environ,TEMP=str(temp),TMP=str(temp),TMPDIR=str(temp),PYTHONDONTWRITEBYTECODE="1")
        p=subprocess.Popen(format_command(java,libs,temp),cwd=root,env=env,
          stdout=subprocess.PIPE,stderr=subprocess.STDOUT,stdin=subprocess.PIPE)
        def read():
            for line in iter(p.stdout.readline,b""):
                log.write(line);log.flush()
                q.put(line.decode("utf-8","replace"))
            q.put(None)
        reader=threading.Thread(target=read,daemon=True)
        reader.start()
        def wait(pred,seconds):
            deadline=time.monotonic()+seconds
            while time.monotonic()<deadline:
                try:line=q.get(timeout=max(.05,deadline-time.monotonic()))
                except Empty: break
                if line is None:raise RuntimeError("Forge exited before expected receipt")
                if pred(line):return line.strip()
            raise TimeoutError("No Forge receipt by requested deadline")
        def send(cmd):p.stdin.write((cmd+"\n").encode());p.stdin.flush()
        try:
            wait(lambda l:'For help, type "help"' in l,170)
            loaded=time.monotonic()-wait_start
            send(f"locate structure {STRUCTURE}")
            line=wait(lambda l:STRUCTURE in l and "blocks away" in l or "Could not find" in l,80)
            xy=re.search(r"\[(-?\d+),\s*[^,]+,\s*(-?\d+)\]",line)
            if not xy:raise RuntimeError("Natural locate failed: "+line)
            pos=tuple(int(x) for x in xy.groups())
            # Save physically generated chunks around the result. This explicit
            # diagnostic is bounded and exists only on the disposable server.
            x,z=pos
            startx=16*(x//16-2);startz=16*(z//16-2)
            endx=16*(x//16+2);endz=16*(z//16+2)
            before=time.monotonic()
            send(f"forceload add {startx} {startz} {endx} {endz}")
            wait(lambda l:"force load" in l.lower() and "marked" in l.lower(),75)
            if previous and (x//16,z//16)!=(previous[0]//16,previous[1]//16):
                # One prior candidate chunk only in this disposable fixture.
                if not (startx//16<=previous[0]//16<=endx//16 and startz//16<=previous[1]//16<=endz//16):
                    send(f"forceload add {previous[0]} {previous[1]}")
                    wait(lambda l:"force load" in l.lower() and "marked" in l.lower(),75)
            time.sleep(8)
            send("save-all flush")
            wait(lambda l:"Saved the game" in l,90)
            seconds=time.monotonic()-before
            if exercise_rail:
                from railway_runtime import exercise
                natural=record_structure(root,seed,pos)
                if "railway" not in natural:raise RuntimeError("This natural station has no v0.13 railway")
                # Preserve the original saved broken state before command-driven changes.
                (root/"pre-exercise-natural.json").write_text(json.dumps(natural,indent=2)+"\n",encoding="utf-8")
                try:exercise_result=exercise(natural,send,wait)
                except (RuntimeError,TimeoutError,ValueError) as err:
                    exercise_result={"pass":False,"error":str(err)}
                (root/"railway-motion.json").write_text(json.dumps(exercise_result,indent=2)+"\n",encoding="utf-8")
                send("save-all flush")
                wait(lambda l:"Saved the game" in l,90)
        finally:
            if p.poll() is None:
                try:send("stop");p.wait(timeout=45)
                except (BrokenPipeError,subprocess.TimeoutExpired):
                    if p.poll() is None:p.terminate();p.wait(timeout=15)
            reader.join(timeout=3)
        if p.returncode!=0:raise RuntimeError("Dedicated Forge exit: "+str(p.returncode))
    out=(json.loads((root/"pre-exercise-natural.json").read_text(encoding="utf-8"))
         if exercise_result is not None else record_structure(root,seed,pos))
    if exercise_result is not None:out["railway_motion"]=exercise_result
    if previous:
        cx,cz=(i//16 for i in previous)
        prior=Regions(root/"world/region").chunk(cx,cz)
        full=prior is not None and str(prior.get("Status","")).split(":")[-1]=="full"
        found=(prior.get("structures",{}).get("starts",{}).get(STRUCTURE,{})
               .get("id")==STRUCTURE) if full else None
        out["previous_origin_probe"]={"requested_block":list(previous),"chunk":[cx,cz],
                                     "saved_status":str(prior.get("Status","unknown")) if prior else None,
                                     "contains_actual_start":found}
    out.update({"start_seconds":round(loaded,2),"diagnostic_load_and_save_seconds_including_8s_wait":round(seconds,2)})
    receipt=root/"receipt.json"
    receipt.write_text(json.dumps(out,indent=2)+"\n",encoding="utf-8")
    # Check the actual saved blocks in this run. Preserve the independent
    # natural registration receipt even if the required egress fails.
    from check_route import terrain_route
    try:
        access=terrain_route(root)
        out["saved_route"]=access
        out["route_gate_pass"]=all(access[k] for k in
            ("southern_archive_steps","northern_archive_steps","outside_well_exit")) and out.get("railway",{}).get("pass",True)
    except (ValueError, RuntimeError, KeyError) as e:
        out["route_gate_pass"]=False
        out["route_error"]=f"{type(e).__name__}: {e}"
    receipt.write_text(json.dumps(out,indent=2)+"\n",encoding="utf-8")
    return out

def main():
    ap=ArgumentParser(description=__doc__)
    ap.add_argument("--jar",type=Path,required=True);ap.add_argument("--gecko",type=Path,required=True)
    ap.add_argument("--java",type=Path,required=True);ap.add_argument("--forge-libraries",type=Path,required=True)
    ap.add_argument("--accepted-eula",type=Path,required=True);ap.add_argument("--out",type=Path,required=True)
    ap.add_argument("--seed",type=int,action="append",required=True)
    ap.add_argument("--previous",type=int,nargs=2,help="Check an earlier candidate block X Z in the same seed")
    ap.add_argument("--exercise-first",action="store_true",help="Operate carts through the first isolated natural world using test commands")
    opt=ap.parse_args()
    prefix=(Path.cwd()/".local").resolve()
    out=opt.out.resolve()
    if not out.is_relative_to(prefix) or out.drive.lower()!="a:":raise SystemExit("Output must reside in the current A-drive worktree .local")
    out.mkdir(parents=True,exist_ok=True)
    assert len(set(opt.seed))==len(opt.seed)
    if opt.previous and len(opt.seed)!=1: raise SystemExit("Previous-origin probe applies to one matching seed")
    results=[]
    mods=[opt.jar.resolve(strict=True),opt.gecko.resolve(strict=True)]
    for i,seed in enumerate(opt.seed):
        try:
            record=run_seed(out,opt.java.resolve(strict=True),opt.forge_libraries.resolve(strict=True),mods,opt.accepted_eula.resolve(strict=True),seed,opt.previous,opt.exercise_first and i==0)
        except Exception as e:
            record={"seed":seed,"error":f"{type(e).__name__}: {e}"}
        print(json.dumps(record,ensure_ascii=False),flush=True)
        results.append(record)
    (out/"summary.json").write_text(json.dumps({"jar_sha256":sha256(mods[0].read_bytes()).hexdigest(),
       "forge":"47.3.0","test_scope":"normal-world natural saved structures, no manual survival or rendering",
       "seeds":results},indent=2)+"\n",encoding="utf-8")
    if any("error" in r or not r.get("route_gate_pass") or not r.get("railway_motion",{}).get("pass",True) for r in results):raise SystemExit(1)

if __name__=="__main__":main()
