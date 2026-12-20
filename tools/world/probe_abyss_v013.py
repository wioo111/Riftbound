"""Run bounded natural Abyss generation against an isolated Forge server. No player-input claims."""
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

from check_abyss import nbt_lite
from abyss import BELLS, LIFT, TIDE_CORE, TIDE_GAP, THERMAL_CACHE

STRUCTURE = "riftstrata:abyss_trench"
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
        result=nbt_lite(raw)
        self.cache[x,z]=result
        return result
    def block(self,x,y,z):
        c=self.chunk(x//16,z//16)
        if c is None or str(c.get("Status","")).split(":")[-1]!="full":return None
        for sec in c["sections"]:
            if int(sec["Y"])==y//16:
                states=sec.get("block_states");
                if not states:return "minecraft:air"
                palette=states["palette"]
                if len(palette)==1:return str(palette[0]["Name"])
                bits=max(4,(len(palette)-1).bit_length())
                per=64//bits
                i=(y%16)*256+(z%16)*16+x%16
                entry=(int(states["data"][i//per])>>((i%per)*bits))&((1<<bits)-1)
                return str(palette[entry]["Name"])
        return "minecraft:air"

    def biome(self,x,y,z):
        c=self.chunk(x//16,z//16)
        if not c or str(c.get("Status","")).split(":")[-1]!="full":return None
        sec=next((q for q in c["sections"] if q["Y"]==y//16),None)
        if not sec or not (biomes:=sec.get("biomes")):return None
        pal=biomes["palette"]
        if len(pal)==1:return pal[0]
        bits=(len(pal)-1).bit_length();per=64//bits
        index=(y%16//4)*16+(z%16//4)*4+(x%16//4)
        return pal[(biomes["data"][index//per]>>((index%per)*bits))&((1<<bits)-1)]

CANDIDATES={12001:(360,-536),948123:(-2328,-408),-50119:(-1096,-1912)}

def record_structure(instance,seed,origin):
    regions=Regions(instance/"world/region")
    x,z=(v//16 for v in origin)
    c=regions.chunk(x,z)
    if not c or str(c.get("Status","")).split(":")[-1]!="full":
        raise RuntimeError("Located start chunk is not FULL")
    st=c.get("structures",{}).get("starts",{}).get(STRUCTURE)
    if not st or str(st.get("id"))!=STRUCTURE:
        raise RuntimeError("Missing natural Anvil start")
    if (int(st["ChunkX"]),int(st["ChunkZ"]))!=(x,z):
        raise RuntimeError("Start chunk coordinates differ")
    child,=st["Children"]
    box=list(map(int,child["BB"]))
    size=[box[i+3]-box[i]+1 for i in range(3)]
    if size!=[31,53,29] or str(child["rotation"]).upper()!="NONE":
        raise RuntimeError(f"Unexpected piece: {box}")
    variant=str(child["pool_element"]["location"])
    if variant not in ("riftstrata:abyss/trench","riftstrata:abyss/thermal"):
        raise RuntimeError(f"Unexpected template: {variant}")
    positions={
        "surface_mast":((2,52,14),"sea_lantern"),
        "surface_dive":((4,47,14),"water"),
        "wreck_light":((15,26,8),"sea_lantern"),
        "city_repair_lamp":((26,13,17),"redstone_lamp"),
        "city_supply":((24,13,16),"chest"),
    }
    wet = {"minecraft:water", "minecraft:bubble_column"}
    positions.update({"lift_foot":(LIFT,"soul_sand"),
        "lift_middle":((LIFT[0],LIFT[1]+5,LIFT[2]),"bubble_column"),
        "lift_top":((LIFT[0],47,LIFT[2]),"bubble_column"),
        "tide_core":(TIDE_CORE,"conduit"),"tide_gap":(TIDE_GAP,"water")})
    for idx,(a,b,c) in enumerate(BELLS,1):
        positions[f"bell_{idx}_mouth"]=((a,b,c),"water")
        sx=a+int(idx<4)
        positions[f"bell_{idx}_foot"]=((sx,b+2,c+1),"air")
        positions[f"bell_{idx}_head"]=((sx,b+3,c+1),"air")
        positions[f"bell_{idx}_support"]=((sx,b+1,c+1),"smooth_stone")
        positions[f"bell_{idx}_return_light"]=((a-2,b,c),"shroomlight")
    if variant.endswith("/thermal"):
        positions["thermal_cache"] = (THERMAL_CACHE,"chest")
    samples={}
    for key,(relative,expected) in positions.items():
        pos=tuple(box[i]+relative[i] for i in range(3))
        observed=regions.block(*pos)
        samples[key]={"xyz":pos,"expected":"minecraft:"+expected,"observed":observed,
                      "pass":observed=="minecraft:"+expected}
    def cell(local):
        return regions.block(*(box[i]+v for i,v in enumerate(local)))
    cx,cy,cz=TIDE_CORE
    frame=[cell((cx+i,cy,cz+j)) for i in range(-2,3) for j in range(-2,3) if max(abs(i),abs(j))==2]
    envelope=[cell((cx+i,cy+j,cz+k)) for i in (-1,0,1) for j in (-1,0,1) for k in (-1,0,1) if (i,j,k)!=(0,0,0)]
    surface_biome=regions.biome(*samples["surface_dive"]["xyz"])
    valid_frame=frame.count("minecraft:prismarine")==15 and frame.count("minecraft:water")==1
    all_wet=all(x in wet for x in envelope)
    full=sum(bool(r) and str(r.get("Status","")).split(":")[-1]=="full" for r in
        (regions.chunk(xx,zz) for xx in range(x-2,x+3) for zz in range(z-2,z+3)))
    return dict(seed=seed,locate_block=origin,start_chunk=[x,z],bounding_box=box,volume=size,variant=variant,
                blocks=samples, full_sampled_chunks=full, surface_biome=surface_biome, tide_frame_15_present=valid_frame,
                tide_envelope_26_wet=all_wet,
                all_landmarks_pass=all(v["pass"] for v in samples.values()) and valid_frame and all_wet and full==25 and surface_biome in
                    {"minecraft:deep_ocean","minecraft:deep_cold_ocean","minecraft:deep_lukewarm_ocean"},
                generated_by_natural_world=True,player_swim_tested=False)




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

def run_seed(qa, java, libs, mods, eula, seed):
    root=qa/f"abyss-normal-{seed}"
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
        print(f"Started isolated Forge PID {p.pid}, seed {seed}",flush=True)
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
            x,z=CANDIDATES[seed]
            send(f"execute positioned {x} 63 {z} run locate structure {STRUCTURE}")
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
            test_started=time.monotonic()
            for _ in range(75):
                send(f"execute if loaded {endx} 63 {endz}")
                receipt=wait(lambda l:"Test passed" in l or "Test failed" in l,20)
                if "Test passed" in receipt: break
                time.sleep(.25)
            else:raise TimeoutError("Target boundary did not become loaded")
            corner_ready=time.monotonic()-test_started
            time.sleep(6)  # permit normal fluid/neighbor ticks before reading the saved NBT
            send("save-all flush")
            wait(lambda l:"Saved the game" in l,90)
            seconds=time.monotonic()-before
        finally:
            if p.poll() is None:
                try:send("stop");p.wait(timeout=45)
                except (BrokenPipeError,subprocess.TimeoutExpired):
                    if p.poll() is None:p.terminate();p.wait(timeout=15)
            reader.join(timeout=3)
        if p.returncode!=0:raise RuntimeError("Dedicated Forge exit: "+str(p.returncode))
    out=record_structure(root,seed,pos)
    out.update({"start_seconds":round(loaded,2),"diagnostic_corner_chunk_ready_seconds":round(corner_ready,2),"diagnostic_load_and_save_seconds_including_6s_wait":round(seconds,2)})
    receipt=root/"receipt.json"
    receipt.write_text(json.dumps(out,indent=2)+"\n",encoding="utf-8")
    return out

def main():
    ap=ArgumentParser(description=__doc__)
    ap.add_argument("--jar",type=Path,required=True);ap.add_argument("--gecko",type=Path,required=True)
    ap.add_argument("--java",type=Path,required=True);ap.add_argument("--forge-libraries",type=Path,required=True)
    ap.add_argument("--accepted-eula",type=Path,required=True);ap.add_argument("--out",type=Path,required=True)
    ap.add_argument("--seed",type=int,action="append",required=True)
    opt=ap.parse_args()
    prefix=(Path.cwd()/".local").resolve()
    out=opt.out.resolve()
    if not out.is_relative_to(prefix) or out.drive.lower()!="a:":raise SystemExit("Output must reside in the current A-drive worktree .local")
    out.mkdir(parents=True,exist_ok=True)
    assert len(set(opt.seed))==len(opt.seed) and all(s in CANDIDATES for s in opt.seed)
    results=[]
    mods=[opt.jar.resolve(strict=True),opt.gecko.resolve(strict=True)]
    for seed in opt.seed:
        try:
            record=run_seed(out,opt.java.resolve(strict=True),opt.forge_libraries.resolve(strict=True),mods,opt.accepted_eula.resolve(strict=True),seed)
        except Exception as e:
            record={"seed":seed,"error":f"{type(e).__name__}: {e}"}
        print(json.dumps(record,ensure_ascii=False),flush=True)
        results.append(record)
    (out/"summary.json").write_text(json.dumps({"jar_sha256":sha256(mods[0].read_bytes()).hexdigest(),
       "forge":"47.3.0","test_scope":"normal-world natural saved structures, no manual survival or rendering",
       "seeds":results},indent=2)+"\n",encoding="utf-8")
    if any("error" in r or not r.get("all_landmarks_pass") for r in results):raise SystemExit(1)

if __name__=="__main__":main()
