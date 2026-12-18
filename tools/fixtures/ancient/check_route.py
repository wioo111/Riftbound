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
    p=nd.chunk(*r["start_chunk"])["structures"]["starts"]["riftbound:ancient_waystation"]["Children"][0]
    sx,sy,sz=(int(p[f"Pos{k}"]) for k in "XYZ")
    turn=str(p["rotation"]).upper()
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
    return {"seed":r["seed"],"world_blocks_not_playtest":True,
      "southern_archive_steps":len(southern)-1 if southern else None,
      "northern_archive_steps":len(northern)-1 if northern else None,
      "outside_well_exit":list(map(lambda p:wp(*p),sky)) or None}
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
