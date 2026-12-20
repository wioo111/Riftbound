from pathlib import Path
import sys,json
from collections import deque
from functools import cache
from verify_natural import Regions
PASSABLE={"air","cave_air","void_air","grass","short_grass","tall_grass","fern","large_fern","ladder",
          "spruce_sign","wall_torch","torch","lever","redstone_wire","snow"}
HAZARD={"lava","water","magma_block","powder_snow","fire","sweet_berry_bush","cactus"}
def terrain_route(folder):
    r=json.loads((folder/"receipt.json").read_text())
    nd=Regions(folder/"world/region")
    p=nd.chunk(*r["start_chunk"])["structures"]["starts"]["riftstrata:ancient_waystation"]["Children"][0]
    sx,sy,sz=(int(p[f"Pos{k}"]) for k in "XYZ")
    turn=str(p["rotation"]).upper()
    if str(p["pool_element"].get("location",""))=="riftstrata:ancient/waystation_railway": sy+=10
    def wp(x,y,z):
        a,b={"NONE":(x,z),"CLOCKWISE_90":(-z,x),"CLOCKWISE_180":(-x,-z),"COUNTERCLOCKWISE_90":(z,-x)}[turn]
        return sx+a,sy+y,sz+b
    @cache
    def block(x,y,z):
        return (nd.block(*wp(x,y,z)) or "minecraft:unknown").split(":",1)[1]
    def fits(x,y,z):
        feet=block(x,y,z); head=block(x,y+1,z)
        below=block(x,y-1,z)
        return (feet in PASSABLE and head in PASSABLE and ((below not in PASSABLE and below not in HAZARD and below!="unknown") or feet=="ladder" or below=="ladder"))
    def path(start,goal,lim,barrier):
        q=deque([start]);seen={start:None}
        if not fits(*start):return []
        while q:
            p=q.popleft()
            if goal(*p):
                out=[]
                while p is not None:out.append(p);p=seen[p]
                return out[::-1]
            x,y,z=p
            nxt=[(x+a,y+d,z+b) for a,b in ((0,-1),(1,0),(0,1),(-1,0)) for d in (-1,0,1)]
            if block(x,y,z)=="ladder" or block(x,y-1,z)=="ladder":nxt.extend(((x,y-1,z),(x,y+1,z)))
            for n in nxt:
                a,b,c=n
                horizontal=(a,c)!=(x,z)
                if horizontal and b>y and block(x,y+2,z) not in PASSABLE:continue
                if horizontal and b<y and block(a,y+1,c) not in PASSABLE:continue
                if n not in seen and lim(*n) and not barrier(*n) and fits(*n):
                    q.append(n);seen[n]=p
        return []
    archive=lambda x,y,z:(x,y,z)==(22,1,6)
    lower=lambda x,y,z:1<=x<=23 and y==1 and 1<=z<=13
    southern=path((11,1,6),archive,lower,lambda x,y,z:x==19 and z<=8)
    northern=path((11,1,6),archive,lower,lambda x,y,z:x==19 and z>=6)
    # A genuine exit from the well must reach ground outside the template;
    # forbid re-entering the lower hall and finding a crack unrelated to the exit.
    sky=path((11,20,6),lambda x,y,z:x<0 or x>=25 or z<0 or z>=15,
             lambda x,y,z:-4<=x<=28 and 11<=y<=27 and -4<=z<=18,lambda *p:False)
    path_to_natural=None
    if sky:
        end_x,end_y,end_z=wp(*sky[-1])
        def within_saved_piece(x,y,z):
            for child in nd.chunk(*r["start_chunk"])["structures"]["starts"]["riftstrata:ancient_waystation"]["Children"]:
                lo_x,lo_y,lo_z,hi_x,hi_y,hi_z=map(int,child["BB"])
                if lo_x<=x<=hi_x and lo_y<=y<=hi_y and lo_z<=z<=hi_z:return True
            return False
        floor_position=(end_x,end_y-1,end_z)
        last_ladder=next((wp(*q) for q in reversed(sky) if block(*q)=="ladder"),None)
        if last_ladder and not within_saved_piece(*floor_position):
            state=nd.block_state(*last_ladder)
            pose=state["Properties"].get("facing") if state else None
            normals={"north":(0,-1),"east":(1,0),"south":(0,1),"west":(-1,0)}
            if pose not in normals:raise ValueError("Final full saved ladder lacks a horizontal state")
            dx,dz=normals[pose]
            lx,ly,lz=last_ladder
            wall=nd.block_state(lx-dx,ly,lz-dz)
            feet=nd.block_state(end_x,end_y,end_z)
            head=nd.block_state(end_x,end_y+1,end_z)
            floor=nd.block_state(*floor_position)
            if not all((wall,feet,head,floor)) or wall["Name"].split(":")[-1] in (PASSABLE|HAZARD):
                raise ValueError("Could not verify final ladder support or natural landing in full saved data")
            path_to_natural={"ladder":list(last_ladder),"ladder_state":state,"ladder_support":wall,
                "landing":[end_x,end_y,end_z],"feet":feet,"head":head,"natural_support":floor}
    return {"seed":r["seed"],"world_blocks_not_playtest":True,
      "southern_archive_steps":len(southern)-1 if southern else None,
      "northern_archive_steps":len(northern)-1 if northern else None,
      "outside_well_exit":list(map(lambda p:wp(*p),sky)) if path_to_natural else None,
      "ladder_to_natural_terrain":path_to_natural}
if __name__=="__main__":
    if len(sys.argv)<2:raise SystemExit("Supply one or more dedicated Forge fixture directories")
    failed=False
    for p in sys.argv[1:]:
        folder=Path(p)
        out=terrain_route(folder)
        (folder/"room-passability.json").write_text(json.dumps(out,indent=2)+"\n",encoding="utf-8")
        print(json.dumps(out))
        failed |= not all(out[key] for key in ("southern_archive_steps","northern_archive_steps","outside_well_exit"))
    if failed:raise SystemExit(1)
