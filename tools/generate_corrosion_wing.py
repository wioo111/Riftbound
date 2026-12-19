"""Hand-authored editable topology: two segmented wings, thorax and steerable fork-tail."""
from PIL import Image
import rig
from rig import bone, box, clip, save

rig.N=256
rig.atlas=Image.new("RGBA",(rig.N,rig.N),(0,0,0,0))
rig.rng.seed(931783)
rig.colors.update(chitin="303347", skin="5c465f", membrane="705467",
                  strut="493d52", spine="aaa58b", eye="bee79a", shade="242639")
O=[0,0,0]
bone("spindle",O)
bone("thorax",[0,5,0],"spindle")
bone("head",[0,5,-3],"thorax")
bone("tail",[0,4,3],"thorax")
box("thorax",[0,5,0],[5,5,8],"chitin")
box("thorax",[0,3,0],[4,2,5],"skin")
box("head",[0,5,-4],[5,4,4],"chitin")
box("head",[0,4,-6],[3,2,2],"shade")
box("tail",[0,4,4.5],[3,3,4],"chitin",[12,0,0])
for s,n in ((-1,"port"),(1,"starboard")):
    box("head",[s*1.5,5.75,-6],[1,1,1],"eye")
    box("head",[s*1.5,7,-4],[1,3,1],"spine",[13,0,16*s])
    box("tail",[s*1.2,3.4,7],[1,1,3],"strut",[0,17*s,0])
    bone(n,[s*2,5,0],"thorax")
    bone(n+"_tip",[s*6,5,.3],n)
    box(n,[s*4.0,5.1,-.3],[5,1,1],"spine",[0,-9*s,0])
    box(n,[s*4.1,5.0,1.5],[4,1,4],"membrane",[0,9*s,0])
    box(n,[s*3.6,5.1,2.5],[3,1,1],"strut",[0,-31*s,0])
    box(n+"_tip",[s*8.1,5,.3],[5,1,1],"spine",[0,14*s,0])
    box(n+"_tip",[s*8,5,1.6],[4,1,3],"skin",[0,15*s,0])
    box(n+"_tip",[s*10.3,5,1.1],[2,1,1],"strut",[0,27*s,0])
    box(n+"_tip",[s*7.3,5.07,2.6],[2,1,1],"strut",[0,40*s,0])

def add(key,t,tracks,loop=False):
    clip("corrosion_wing."+key,t,tracks,loop)
def flap(n,a,b,c,d):
    return {n+".rotation":{0:[0,0,a],4:[0,0,b],7:[0,0,c],12:[0,0,d]}}
add("fly",12,{**flap("port",-27,49,-38,-27),**flap("starboard",27,-49,38,27),
    "port_tip.rotation":{0:O,4:[0,1,19],7:[0,0,-13],12:O},
    "starboard_tip.rotation":{0:O,4:[0,-1,-19],7:[0,0,13],12:O},
    "thorax.position":{0:O,4:[0,.35,0],9:[0,-.25,0],12:O},
    "tail.rotation":{0:[2,0,0],4:[8,0,0],9:[-9,0,0],12:[2,0,0]}},True)
for label,s in (("left",-1),("right",1)):
    add("warn_"+label,12,{
        "thorax.rotation":{0:O,4:[-14,0,12*s],12:[-12,0,30*s]},
        "port.rotation":{0:O,5:[0,0,-35],12:[0,15,-43]},
        "starboard.rotation":{0:O,5:[0,0,35],12:[0,-15,43]},
        "tail.rotation":{0:O,8:[14,-18*s,0],12:[10,-11*s,0]}})
    add("dive_"+label,8,{
        "thorax.rotation":{0:[-12,0,30*s],3:[32,0,21*s],8:[26,0,14*s]},
        "port.rotation":{0:[0,15,-43],4:[3,12,-17],8:[0,15,-20]},
        "starboard.rotation":{0:[0,-15,43],4:[3,-12,17],8:[0,-15,20]},
        "port_tip.rotation":{0:O,4:[0,37,9],8:[0,29,9]},
        "starboard_tip.rotation":{0:O,4:[0,-37,-9],8:[0,-29,-9]}})
add("recover",18,{"thorax.rotation":{0:[26,0,0],6:[-16,0,0],18:O},
    "port.rotation":{0:[3,12,-17],6:[0,0,57],12:[0,0,-31],18:O},
    "starboard.rotation":{0:[3,-12,17],6:[0,0,-57],12:[0,0,31],18:O}})
add("hurt",8,{"thorax.rotation":{0:O,2:[-15,0,21],5:[0,0,-8],8:O},
    "tail.rotation":{0:O,5:[0,-19,0],8:O}})
add("death",20,{"thorax.rotation":{0:O,7:[18,0,39],20:[0,0,88]},
    "thorax.position":{0:O,8:[0,-2,0],20:[0,-4,0]},
    "port.rotation":{0:O,7:[0,11,-29],20:[0,23,76]},
    "starboard.rotation":{0:O,7:[0,-13,35],20:[0,-32,-81]}})

save("geo/corrosion_wing.geo.json",{"format_version":"1.12.0","minecraft:geometry":[{
    "description":{"identifier":"geometry.corrosion_wing","texture_width":rig.N,
                   "texture_height":rig.N,"visible_bounds_width":2.4,"visible_bounds_height":2,
                   "visible_bounds_offset":[0,.5,0]},"bones":list(rig.bones.values())}]})
save("animations/corrosion_wing.animation.json",{"format_version":"1.8.0","animations":rig.clips})
(rig.ASSETS/"textures/entity").mkdir(parents=True,exist_ok=True)
rig.atlas.save(rig.ASSETS/"textures/entity/corrosion_wing.png")
