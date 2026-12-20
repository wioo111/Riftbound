"""Offline passable-cell planning and optional client input trace for the Abyss test.

The same original player movement and interaction keys run in the disposable Forge
client. Exactly one pre-route positioning command is allowed. The solver receives
coordinates from natural-generation evidence, so this is not unguided play.
"""
from argparse import ArgumentParser
from heapq import heappop, heappush
from pathlib import Path
import json
import math
import os
import re
import sys
import time

sys.path.insert(0,str(Path(__file__).resolve().parent.parent))
from abyss import BELLS
from probe_abyss_v013 import Regions

PASS={"minecraft:water","minecraft:bubble_column","minecraft:air","minecraft:cave_air"}
AIR={"minecraft:air","minecraft:cave_air"}
DIR=((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1))

def make_plan(world, origin):
    bounds=tuple(origin)
    r=Regions(world/"region")
    def cell(loc):return r.block(*(a+b for a,b in zip(loc,bounds)))
    def route(a,b):
        root=(a,None)
        todo=[(0.,0,root)]; found={root:None}; costs={root:0.}; order=0; target=None
        while todo:
            cost,_,key=heappop(todo)
            if cost!=costs[key]:continue
            p,last=key
            if p==b:target=key;break
            for d in DIR:
                q=tuple(v+w for v,w in zip(p,d)); x,y,z=q
                if not(-4<=x<=34 and 2<=y<=52 and -4<=z<=32) or cell(q) not in PASS:continue
                k=(q,d); value=cost+1.0+(0.95 if last and last!=d else 0)
                if value>=costs.get(k,float("inf")):continue
                order+=1; costs[k]=value;found[k]=key;heappush(todo,(value,order,k))
        if target is None:raise AssertionError((a,b,cell(a),cell(b)))
        xs=[]
        while target is not None:xs.append(target[0]);target=found[target]
        whole=xs[::-1]
        directions=[tuple(b-a for a,b in zip(i,j)) for i,j in zip(whole,whole[1:])]
        turns=[whole[k] for k in range(1,len(whole)-1) if directions[k-1]!=directions[k]]
        return dict(raw_moves=len(whole)-1, turns=turns+[b])
    surface=(4,48,14)
    stations=[(x+(i<3),y+2,z+1) for i,(x,y,z) in enumerate(BELLS)]
    wreck=(13,26,7)
    city=(26,6,14)
    expected=[(x,cy,cz) for x,cy,cz in stations]
    assert all(cell(p) in AIR and cell((p[0],p[1]+1,p[2])) in AIR for p in expected)
    # Include actual side sites and the original station reward, then reverse the stations.
    names=["surface","bell_1","bell_2","wreck","bell_2_recovery","bell_3","bell_4",
           "city","bell_4_reward","bell_3_return","bell_2_return","bell_1_return","surface_return"]
    anchors=[surface,stations[0],stations[1],wreck,stations[1],stations[2],stations[3],
             city,stations[3],stations[2],stations[1],stations[0],surface]
    legs=[]
    for name,a,b in zip(names[1:],anchors,anchors[1:]):
        path=route(a,b)
        if name=="wreck":
            # At the second bell, leave dry flooring laterally before descending the
            # center of the two-wide native mouth. Check both occupied body cells.
            opening=(13,28,13)
            bottom=(13,25,13)
            via=[opening,bottom]+route(bottom,b)["turns"]
            assert all(cell((13,y,13)) in PASS and cell((13,y+1,13)) in PASS for y in range(25,29))
            path["turns"]=via
        assert path["raw_moves"]<=37,(name,path)
        legs.append(dict(name=name,local_goal=b,**path))
    return dict(origin=bounds,start=surface,legs=legs)

class Client:
    def __init__(self,instance):
        self.instance=instance
        self.log=instance/"probe-console.log"
        self.input=instance/"progression.input"
    def read(self):
        return self.log.read_text(encoding="utf-8",errors="replace") if self.log.exists() else ""
    @staticmethod
    def wait(f,t=5):
        end=time.monotonic()+t
        while time.monotonic()<end:
            k=f()
            if k:return k
            time.sleep(.03)
        raise RuntimeError("No client receipt before deadline")
    def send(self,*lines):
        self.wait(lambda:not self.input.exists())
        tmp=self.input.with_suffix(".next")
        tmp.write_text("\n".join(lines)+"\n",encoding="ascii")
        os.replace(tmp,self.input)
        self.wait(lambda:not self.input.exists())
    def scan(self,pattern,prev):
        return self.wait(lambda:re.search(pattern,self.read()[prev:]))
    def state(self):
        base=len(self.read())
        self.send("cmd data get entity Dev Pos","cmd data get entity Dev Air","cmd data get entity Dev Health")
        m=self.scan(r"following entity data: \[([-+.0-9]+)d, ([-+.0-9]+)d, ([-+.0-9]+)d\]",base)
        a=self.scan(r"following entity data: (-?\d+)s",base)
        h=self.scan(r"following entity data: ([-+.0-9]+)f",base)
        return dict(pos=tuple(map(float,m.groups())),air=int(a[1]),hp=float(h[1]))
    def look_at(self,x,y,z,move="stop"):
        a,b,c=self.state()["pos"]
        d=math.hypot(x-a,z-c)
        yaw=math.degrees(math.atan2(a-x,z-c))
        pitch=math.degrees(math.atan2(b+1.62-y,max(.001,d)))
        self.send(f"swim {yaw} {pitch} {move}")
    def swim_to(self,target, *, trace, max_seconds=9, precise=False, clearance=False):
        xg,yg,zg=target
        start=time.monotonic()
        while time.monotonic()-start<max_seconds:
            st=self.state();trace.append(st)
            if st["hp"]<=0 or st["air"]<28:raise AssertionError(("oxygen boundary",target,st))
            x,y,z=st["pos"]; h=math.hypot(xg-x,zg-z); dy=yg-y
            if h<(.12 if precise else .30) and abs(dy)<.54:return st
            yaw=math.degrees(math.atan2(x-xg,zg-z))
            # Upright movement uses natural swimming gravity/jump/sneak near each narrow
            # throat. On straight horizontal runs do not slam into a local obstacle.
            pitch=max(-75,min(75,math.degrees(math.atan2(-dy,max(.2,h)))))
            kind="up" if dy>.62 else "down" if dy<-.62 else "sprint" if h>2.4 else "level"
            if h<(.15 if precise else .32) and abs(dy)>.62:
                # No real forward key while fine-aligning a vertical shaft. Jump/sneak
                # alone uses the native movement controls rather than moving the entity.
                kind="vertical_"+kind
            elif precise and h>=.15:
                # Keep the original movement key but align horizontally before
                # attempting to cross the lip into the shaft.
                kind="level"
                pitch=0
            if clearance and not precise and h>.3 and abs(dy)<.6:
                kind="level"
                if h<.9:
                    self.send(f"swim {yaw} 0 level")
                    time.sleep(.045)
                    self.stop()
                    continue
            self.send(f"swim {yaw} {pitch} {kind}")
            time.sleep(.08)
        raise RuntimeError(("Waypoint not reached",target,self.state()))
    def stop(self):self.send("swim 0 0 stop")
    def take_city_reward(self,world):
        box=tuple(a+b+.5 for a,b in zip((24,13,16),world))
        self.look_at(*box)
        self.send("use")
        self.wait(lambda:"Barrel" in self.read() or "PROGRESSION_PROBE ready" in self.read(),2)
        time.sleep(.55)
        for i in range(27):self.send(f"take_slot {i}")
        self.send("close")
        start=len(self.read())
        self.send("cmd data get entity Dev Inventory")
        line=self.scan(r"following entity data: ([^\n]+)",start)[1]
        if not any("minecraft:"+item in line for item in ("redstone","prismarine")):
            raise RuntimeError("Expected original reward is not in the actual player inventory")
        return line

def active(opt,plan):
    instance=opt.client.resolve(strict=True)
    boundary=(Path.cwd()/".local").resolve()
    if not instance.is_relative_to(boundary):raise RuntimeError("Disposable .local test only")
    if not (instance/"riftstrata-progression-test").is_file():raise RuntimeError("Missing disposable test marker")
    w=plan["origin"];c=Client(instance)
    c.wait(lambda:"PROGRESSION_PROBE ready" in c.read() and "logged in with entity id" in c.read(),120)
    result=dict(seed=12001,fixture="naturally generated structure; exactly one pre-route spawn position; commanded key inputs thereafter",
                legs=[],ordinary="empty gear and inventory until actual chest opening",complete=False)
    leg=None;trace=[];point=None
    try:
        x,y,z=(a+b+.5 for a,b in zip(w,plan["start"]))
        c.send("cmd seed","cmd gamemode survival Dev","cmd difficulty normal","cmd clear Dev","cmd effect clear Dev",
               f"cmd tp Dev {x} {y+.3} {z} 0 0")
        time.sleep(.9)
        for leg in plan["legs"]:
            trace=[];run=time.monotonic()
            wide={
                "bell_1":[(4.5,44.25,14.5),(9.5,44.25,14.5),(9.5,35.90,14.5),
                          (5.5,35.90,14.5),(5.5,40.00,14.5),(5.5,40.00,15.5)],
                "surface_return":[(5.5,40.00,14.5),(5.5,35.90,14.5),(9.5,35.90,14.5),
                                  (9.5,44.25,14.5),(4.5,44.25,14.5),(4.5,48.8,14.5)]
            }.get(leg["name"])
            if wide:
                for dx,dy,dz in wide:
                    point=(w[0]+dx,w[1]+dy,w[2]+dz)
                    c.swim_to(point,trace=trace,max_seconds=9,clearance=True)
            else:
                for xx,yy,zz in leg["turns"]:
                    point=(w[0]+xx+.5,w[1]+yy+.35,w[2]+zz+.5)
                    c.swim_to(point,trace=trace,max_seconds=14,precise=(leg["name"]=="wreck" and (xx,zz)==(13,13)))
            c.stop()
            at=c.state()
            trace.append(at)
            if leg["name"].startswith("bell"):
                # Vanilla air restoration is capped at 300; no called effect grants.
                c.wait(lambda:c.state()["air"]>=295,4)
            if opt.capture and leg["name"]=="bell_1":
                # Collect only this disposable game's framebuffer; no desktop capture.
                # Do this at a dry station, with input stopped and air restored.
                c.look_at(w[0]+5.5,w[1]+42.1,w[2]+13.5)
                c.send("record_start")
                time.sleep(.65)
                c.send("record_stop")
                result["native_frame_recording_requested"]=True
            if leg["name"]=="bell_4_reward":
                result["actual_inventory_after_chest"]=c.take_city_reward(w)
            result["legs"].append(dict(name=leg["name"],seconds=round(time.monotonic()-run,3),
                                       min_air=min(t["air"] for t in trace),end=at,actual_samples=trace))
        c.wait(lambda:c.state()["air"]>=295,4)
        result["complete"]=True
    except Exception as failure:
        result["failure"]=repr(failure)
        result["failed_leg"]=leg["name"] if leg else None
        result["failed_target"]=point
        result["failed_leg_samples"]=trace
        raise
    finally:
        c.stop()
        (instance/"survival-receipt.json").write_text(json.dumps(result,indent=2)+"\n",encoding="utf-8")
        c.send("quit")

def main():
    p=ArgumentParser(description=__doc__)
    p.add_argument("--world",type=Path,required=True)
    p.add_argument("--anchor",type=Path,required=True)
    p.add_argument("--client",type=Path)
    p.add_argument("--capture",action="store_true")
    a=p.parse_args()
    gen=json.loads(a.anchor.read_text(encoding="utf-8"))
    assert gen["seed"]==12001 and gen["all_landmarks_pass"]
    plan=make_plan(a.world.resolve(strict=True),gen["bounding_box"][:3])
    print(json.dumps(plan),flush=True)
    if a.client:active(a,plan)

if __name__=="__main__":main()
