"""Read the actual FULL blocks of a naturally saved v0.13 waystation cellar."""
from collections import deque
PASSABLE={"minecraft:air","minecraft:rail","minecraft:powered_rail"}
def inspect(regions, transform, rotation):
    states={};errors=[]
    def b(x,y,z):
        q=x,y,z
        if q not in states:states[q]=regions.block_state(*transform(q))
        return states[q]
    def check(q,id,props=None):
        state=b(*q)
        if state is None or state["Name"]!="minecraft:"+id or any(state["Properties"].get(k)!=v for k,v in (props or {}).items()):
            errors.append({"local":q,"world":transform(q),"state":state,"expected":id,"properties":props})
        return state
    shape="east_west" if rotation in ("NONE","CLOCKWISE_180") else "north_south"
    rail_states=[]
    for x in range(2,23):
        state=check((x,2,7),"air" if x==11 else "powered_rail" if x in (2,6,17,22) else "rail",
                    None if x==11 else {"shape":shape,"waterlogged":"false",**({"powered":str(x in (6,17)).lower()} if x in (2,6,17,22) else {})})
        rail_states.append({"local_x":x,"xyz":transform((x,2,7)),"state":state})
        check((x,1,7),"yellow_terracotta" if x==11 else "cut_copper")
        check((x,3,7),"air")
    button_states={}
    for bumper,x in ((1,2),(23,22)):
        check((bumper,2,7),"deepslate_bricks")
        button_states[x]=check((x,2,8),"stone_button",{"face":"floor","powered":"false"})
    for x in (6,17):check((x,2,6),"redstone_torch",{"lit":"true"})
    for q,name in { (11,2,6):"air",(11,1,6):"yellow_terracotta",(3,2,5):"barrel",(20,2,5):"barrel",
                    (20,2,3):"crafting_table",
                    (15,2,3):"sculk_sensor",(16,2,3):"redstone_lamp" }.items():check(q,name)
    check((22,3,5),"hopper",{"facing":"down","enabled":"true"})
    check((22,2,5),"barrel",{"facing":"up"})
    for q in [(22,y,6) for y in (2,3,4)]+[(22,y,7) for y in (3,4)]:
        check(q,"air")
    def name(q):
        s=b(*q)
        return s["Name"] if s else None
    def free(q):
        x,y,z=q
        return 1<=x<=23 and 2<=y<=11 and 8<=z<=13 and name(q) in PASSABLE and name((x,y+1,z)) in PASSABLE and name((x,y-1,z)) in {
            "minecraft:cobbled_deepslate","minecraft:yellow_wool","minecraft:deepslate_tiles","minecraft:ochre_froglight",
            "minecraft:deepslate_bricks","minecraft:white_wool","minecraft:cut_copper"}
    def route(start,end):
        if not free(start):return []
        q=deque([start]);parent={start:None}
        while q:
            p=q.popleft()
            if p==end:
                path=[]
                while p is not None:path.append(transform(p));p=parent[p]
                return path[::-1]
            x,y,z=p
            for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)):
                for dy in (0,1,-1):
                    n=x+dx,y+dy,z+dz
                    if n in parent or not free(n):continue
                    if dy==1 and name((x,y+2,z)) not in PASSABLE:continue
                    if dy==-1 and name((n[0],y+1,n[2])) not in PASSABLE:continue
                    q.append(n);parent[n]=p
        return []
    foot=route((2,11,13),(22,11,13))
    chunks=sorted({(v["xyz"][0]//16,v["xyz"][2]//16) for v in rail_states})
    return {"pass":not errors and bool(foot) and len(chunks)>1,"missing_or_mismatched":errors,
            "rail_blocks":rail_states,"foot_return_path":foot,"rail_chunks":chunks,
            "terminals":[transform((x,2,7)) for x in (2,22)],
            "repair":[transform(q) for q in ((11,2,7),(11,2,6))],
            "buttons":[transform((x,2,8)) for x in (2,22)],"button_states":[button_states[x] for x in (2,22)],
            "scope":"natural FULL geometry; static rail state only, not cart motion, actual power, or player discovery"}
