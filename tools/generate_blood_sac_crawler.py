"""Editable Blood Sac Crawler: translucent joint seams, a low eight-leg silhouette and three lobe sacs."""
from PIL import Image
import rig
from rig import bone, box, clip, save

rig.N=256
rig.atlas=Image.new("RGBA",(rig.N,rig.N),(0,0,0,0))
rig.rng.seed(497691)
rig.colors.update(armor="552f41", toe="926b6a", seam="783c56", sac="ac4c59",
                  sac_high="ce746d", clot="743547", eye="f3cc99", buckle="472c41")
O=[0,0,0]
bone("root",O)
bone("sled",[0,2.9,0],"root")
bone("head",[0,2.5,-3.6],"sled")
bone("abdomen",[0,3.1,2],"sled")
bone("sac",[0,4.9,3.8],"abdomen")
box("sled",[0,2.8,-.5],[7,3,8],"armor")
box("sled",[0,1.5,-.1],[5,2,5],"buckle")
box("head",[0,2.2,-4.9],[6,3,3],"armor")
box("head",[0,1.6,-6.2],[4,1,1],"clot")
for x in (-2,-1,1,2):
    box("head",[x,2.8,-6.5],[1,1,1],"eye" if abs(x)==2 else "toe")
box("abdomen",[0,3.3,3.8],[8,4,6],"clot")
box("sac",[0,4.6,4.4],[6,5,6],"sac")
box("sac",[0,7.05,4.15],[4,2,3],"sac_high")
for s in (-1,1):
    box("sac",[s*3.1,4.45,4.6],[3,3,4],"sac",[0,15*s,17*s])
    box("abdomen",[s*3.65,3.35,5],[2,2,4],"seam",[0,0,22*s])
    box("abdomen",[s*3.35,5.4,5.1],[2,1,4],"toe",[0,0,26*s])

legs=[]
for s,side in ((-1,"port"),(1,"starboard")):
    for i,z in enumerate((-3.2,-1.3,.6,2.5)):
        n=f"{side}{i}"
        tip=f"{n}_toe"
        sweep=(i-1.5)*16*s
        bone(n,[s*2.75,2.6,z],"sled")
        bone(tip,[s*5.5,2.2,z],n)
        box(n,[s*4.2,2.65,z],[4,1,2],"seam",[0,sweep,12*s])
        box(tip,[s*6.2,1.8,z],[2,3,1],"armor",[0,0,24*s])
        box(tip,[s*6.9,.55,z-.45],[2,1,2],"toe",[0,sweep,0])
        legs.append((n,tip,s,i))

def add(key,t,tracks,loop=False):
    clip("blood_sac_crawler."+key,t,tracks,loop)
add("idle",32,{"sac.scale":{0:[1,1,1],16:[1.05,1.08,1.02],32:[1,1,1]},
                "head.rotation":{0:O,17:[-3,5,0],32:O}},True)
for name,t,tilt,angle in (("walk",16,0,16),("climb",14,-31,20),("flee",8,-8,24)):
    tracks={"sled.rotation":{0:[tilt,0,0],t//2:[tilt-2,0,0],t:[tilt,0,0]},
            "sac.rotation":{0:[5,0,2],t//2:[-4,0,-2],t:[5,0,2]}}
    for n,tip,s,i in legs:
        a=s*angle*(-1 if i%2 else 1)
        tracks[n+".rotation"]={0:[0,a,0],t//2:[0,-a,0],t:[0,a,0]}
        tracks[tip+".rotation"]={0:[0,0,s*14],t//2:[0,0,-s*14],t:[0,0,s*14]}
    add(name,t,tracks,True)
add("hurt",8,{"sled.position":{0:O,2:[0,.4,.8],8:O},
              "sac.rotation":{0:O,2:[9,0,-8],5:[-4,0,6],8:O}})
add("death",20,{"sled.rotation":{0:O,10:[0,0,32],20:[0,0,53]},
                "sac.scale":{0:[1,1,1],10:[1,.71,1],20:[1,.44,1]},
                **{n+".rotation":{0:O,10:[0,0,s*24],20:[0,0,s*40]} for n,_,s,_ in legs}})

save("geo/blood_sac_crawler.geo.json",{"format_version":"1.12.0","minecraft:geometry":[{
    "description":{"identifier":"geometry.blood_sac_crawler","texture_width":rig.N,
                   "texture_height":rig.N,"visible_bounds_width":2,"visible_bounds_height":1.5,
                   "visible_bounds_offset":[0,.38,0]},"bones":list(rig.bones.values())}]})
save("animations/blood_sac_crawler.animation.json",{"format_version":"1.8.0","animations":rig.clips})
(rig.ASSETS/"textures/entity").mkdir(parents=True,exist_ok=True)
rig.atlas.save(rig.ASSETS/"textures/entity/blood_sac_crawler.png")
