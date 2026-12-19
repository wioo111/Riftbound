"""Original Crimson Hunter: long spring-loaded haunches, ruff and steering tail."""
from PIL import Image
import rig
from rig import bone, box, clip, save

rig.N=256
rig.atlas=Image.new("RGBA",(rig.N,rig.N),(0,0,0,0))
rig.rng.seed(494232)
rig.colors.update(slate="3d2c39", hide="753443", red="9a4651", ruff="542e42",
                  muzzle="ae6262", paw="4f3141", claw="cbad96", eye="ffb887")
O=[0,0,0]
bone("root",O)
bone("body",[0,6,0],"root")
bone("chest",[0,7,-2],"body")
bone("head",[0,8,-5.3],"chest")
bone("jaw",[0,6.5,-7],"head")
bone("tail",[0,6.7,4],"body")
bone("tail_tip",[.4,7.4,8],"tail")
box("body",[0,6.6,1.8],[7,5,8],"hide")
box("body",[0,5.2,2.35],[5,2,6],"slate")
box("chest",[0,7.7,-2],[8,7,6],"ruff",[11,0,0])
box("chest",[0,7.5,-3.8],[6,5,4],"red")
box("head",[0,8.8,-5.95],[6,5,5],"hide",[9,0,0])
box("head",[0,7.6,-8.2],[5,3,3],"muzzle")
box("head",[0,7.6,-9.8],[3,2,1],"slate")
box("jaw",[0,6.3,-8],[4,1,4],"paw")
box("tail",[0,7.1,5.9],[3,3,5],"hide",[-16,0,0])
box("tail_tip",[.4,7.8,8.4],[2,2,4],"red",[-12,7,0])
box("tail_tip",[.85,8.1,10.5],[2,2,2],"slate",[-10,14,0])
for s,n in ((-1,"port"),(1,"starboard")):
    box("chest",[s*3,9,0],[3,4,3],"hide",[23,0,s*18])
    box("head",[s*2,12,-5.25],[2,4,2],"ruff",[22,0,s*15])
    box("head",[s*2.8,9,-7.65],[1,1,2],"eye",[0,s*21,0])
    box("jaw",[s*1.6,6,-8.9],[1,2,1],"claw")
    bone(n+"_front",[s*3.1,7,-3],"chest")
    bone(n+"_forepaw",[s*3.5,3.4,-3.4],n+"_front")
    box(n+"_front",[s*3.45,5,-3.15],[3,5,3],"ruff",[12,0,3*s])
    box(n+"_forepaw",[s*3.6,1.9,-3.6],[2,4,2],"hide")
    box(n+"_forepaw",[s*3.6,.55,-4.15],[3,1,3],"paw")
    box(n+"_forepaw",[s*3.6,.57,-5.2],[2,1,1],"claw")
    bone(n+"_thigh",[s*2.7,6.6,2.85],"body")
    bone(n+"_hock",[s*3.25,3.15,4.2],n+"_thigh")
    box(n+"_thigh",[s*3.15,5,2.8],[4,5,4],"hide",[-32,0,s*5])
    box(n+"_hock",[s*3.4,2,3.7],[2,4,2],"ruff",[27,0,0])
    box(n+"_hock",[s*3.4,.58,2.9],[3,1,3],"paw")
    box(n+"_hock",[s*3.4,.60,1.8],[2,1,1],"claw")

def add(n,t,d,loop=False):
    clip("crimson_hunter."+n,t,d,loop)
add("idle",30,{"chest.scale":{0:[1,1,1],14:[1,1.07,1],30:[1,1,1]},
               "tail.rotation":{0:[0,-9,0],15:[0,9,0],30:[0,-9,0]}},True)
for n,dur,h,a in (("move",14,0,25),("stalk",20,-1.35,14)):
    d={"body.position":{0:[0,h,0],dur//2:[0,h+.31,0],dur:[0,h,0]},
       "head.rotation":{0:[4,0,0],dur//2:[-3,0,0],dur:[4,0,0]},
       "tail.rotation":{0:[0,8,0],dur//2:[0,-8,0],dur:[0,8,0]}}
    for s,side in ((-1,"port"),(1,"starboard")):
        for name,amp in (("front",a),("thigh",-a),("hock",-a/2),("forepaw",a/2)):
            f=s*amp
            d[f"{side}_{name}.rotation"]={0:[f,0,0],dur//2:[-f,0,0],dur:[f,0,0]}
    add(n,dur,d,True)
add("warning",13,{"body.position":{0:[0,-1.35,0],5:[0,-1.8,.5],13:[0,-2.35,1.25]},
                  "body.rotation":{0:O,13:[-11,0,0]},
                  "head.rotation":{0:O,13:[12,0,0]},
                  "jaw.rotation":{0:O,7:[16,0,0],13:[29,0,0]},
                  "tail.rotation":{0:O,13:[-24,0,0]},
                  **{side+"_thigh.rotation":{0:O,13:[-35,0,s*10]} for s,side in ((-1,"port"),(1,"starboard"))}})
add("pounce",5,{"body.position":{0:[0,-2.35,1.25],2:[0,1.15,-1.2],5:[0,-.4,-.3]},
                "body.rotation":{0:[-11,0,0],2:[-13,0,0],5:[12,0,0]},
                "jaw.rotation":{0:[29,0,0],3:[5,0,0],5:O},
                "tail.rotation":{0:[-24,0,0],2:[-3,0,0],5:[11,0,0]},
                **{side+"_front.rotation":{0:O,2:[-42,0,0],5:[22,0,0]} for side in ("port","starboard")}})
add("retreat",11,{"body.position":{0:[0,-.4,-.3],3:[0,-.7,.6],7:[0,-.2,.25],11:O},
                  "body.rotation":{0:[12,0,0],4:[-8,0,0],11:O},
                  "tail.rotation":{0:[11,0,0],5:[23,10,0],11:O},
                  "port_front.rotation":{0:O,3:[16,0,0],8:[-13,0,0],11:O},
                  "starboard_front.rotation":{0:O,3:[-13,0,0],8:[16,0,0],11:O}})
add("hurt",8,{"body.rotation":{0:O,2:[-8,0,11],5:[0,0,-6],8:O},
               "jaw.rotation":{0:O,3:[20,0,0],8:O}})
add("death",20,{"body.position":{0:O,8:[0,-1,0],20:[0,-4.5,0]},
                "body.rotation":{0:O,9:[0,0,34],20:[0,0,77]},
                "tail.rotation":{0:O,20:[22,19,0]}})
save("geo/crimson_hunter.geo.json",{"format_version":"1.12.0","minecraft:geometry":[{
    "description":{"identifier":"geometry.crimson_hunter","texture_width":rig.N,
                   "texture_height":rig.N,"visible_bounds_width":2.2,"visible_bounds_height":1.8,
                   "visible_bounds_offset":[0,.45,0]},"bones":list(rig.bones.values())}]})
save("animations/crimson_hunter.animation.json",{"format_version":"1.8.0","animations":rig.clips})
(rig.ASSETS/"textures/entity").mkdir(parents=True,exist_ok=True)
rig.atlas.save(rig.ASSETS/"textures/entity/crimson_hunter.png")
