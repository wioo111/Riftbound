"""Original editable cuboid rig and shaded box UV for the Crag Burrower."""
from PIL import Image
import rig
from rig import bone, box, clip, save

rig.N = 256
rig.atlas = Image.new("RGBA", (rig.N, rig.N), (0, 0, 0, 0))
rig.colors.update(shell="524466", ridge="80749a", dark="382e46", belly="665568",
                  jaw="443951", fang="c9beaf", eye="b388d7", iris="e0c6f7")
rig.rng.seed(732441)
O = [0, 0, 0]
bone("root", O)
bone("thorax", [0, 4, 0], "root")
bone("head", [0, 4, -3], "thorax")
bone("tail", [0, 4, 3], "thorax")
box("thorax", [0, 4, 0], [9, 5, 8], "shell")
box("thorax", [0, 2, 0], [7, 2, 6], "belly")
for z, w in [(-3,7),(-1,9),(1,9),(3,7)]:
    box("thorax", [0, 6, z], [w, 2, 2], "ridge", [0, 0, 4 if z < 0 else -4])
    box("thorax", [0, 7.5, z], [2, 2, 2], "dark", [22, 0, 0])
box("head", [0, 3.5, -5], [7, 4, 4], "shell")
box("head", [0, 2.75, -7], [5, 2, 2], "jaw")
box("tail", [0, 4, 4], [7, 4, 3], "dark")
box("tail", [0, 4, 6], [5, 3, 3], "shell")
box("tail", [0, 3.5, 7.5], [3, 2, 2], "ridge")

legs=[]
for side in (-1, 1):
    name = "left" if side < 0 else "right"
    for idx,z in enumerate((-2,0,2)):
        n=f"{name}_{idx}"
        legs.append((n,side,idx))
        bone(n,[side*4,3,z],"thorax")
        box(n,[side*5.5,3,z],[4,2,2],"dark",[0,0,side*28])
        box(n,[side*6.5,1.1,z-.4],[2,3,2],"shell",[0,0,side*16])
        box(n,[side*6.7,.5,z-1.25],[2,1,2],"ridge")
    n=f"{name}_mandible"
    bone(n,[side*2,2.5,-6],"head")
    box(n,[side*2,2,-7.4],[2,2,3],"jaw",[0,side*-15,0])
    box(n,[side*1.45,2,-8.75],[1,1,2],"fang",[0,side*-19,0])
    box("head",[side*2.5,4.4,-6.25],[2,1,1],"eye")
    box("head",[side*2.6,4.4,-6.83],[1,1,1],"iris")


def pose(name, ticks, tracks, loop=False):
    clip("burrower." + name, ticks, tracks, loop)


pose("idle", 32, {"thorax.position":{0:O,16:[0,.3,0],32:O},
                  "left_mandible.rotation":{0:O,16:[0,8,0],32:O},
                  "right_mandible.rotation":{0:O,16:[0,-8,0],32:O}}, True)
move = {"thorax.position":{0:O,3:[0,.25,0],6:O,9:[0,.25,0],12:O},
        "tail.rotation":{0:[0,-7,0],6:[0,7,0],12:[0,-7,0]}}
for n,side,idx in legs:
    angle=18*side*(-1 if idx==1 else 1)
    move[n+".rotation"]={0:[angle,0,0],6:[-angle,0,0],12:[angle,0,0]}
pose("move",12,move,True)
pose("warning",12,{"thorax.position":{0:O,5:[0,-.7,0],9:[0,-1.1,0],12:[0,-1.4,0]},
                   "head.rotation":{0:O,6:[-12,0,0],9:[-8,0,0],12:[-15,0,0]},
                   "tail.rotation":{0:O,4:[0,-7,0],8:[0,8,0],12:[-12,0,0]},
                   "left_mandible.rotation":{0:O,12:[0,27,0]},
                   "right_mandible.rotation":{0:O,12:[0,-27,0]}})
pose("dash",5,{"thorax.position":{0:[0,-1.4,0],2:[0,.2,-.8],5:[0,-.2,-.3]},
               "head.rotation":{0:[-15,0,0],2:[9,0,0],5:O},
               "tail.rotation":{0:[-12,0,0],3:[13,0,0],5:[4,0,0]},
               "left_mandible.rotation":{0:[0,27,0],4:[0,-8,0],5:O},
               "right_mandible.rotation":{0:[0,-27,0],4:[0,8,0],5:O}})
pose("recover",18,{"thorax.position":{0:[0,-.2,-.3],5:[0,-.8,0],18:O},
                   "head.rotation":{0:O,4:[16,0,0],18:O}})
pose("hurt",8,{"thorax.rotation":{0:O,2:[0,0,-12],5:[0,0,4],8:O},
               "tail.rotation":{0:O,4:[0,16,0],8:O}})
pose("death",20,{"thorax.rotation":{0:O,8:[0,0,27],20:[0,0,55]},
                 "thorax.position":{0:O,6:[0,.4,0],20:[0,-2,0]},
                 **{n+".rotation":{0:O,8:[0,0,-side*16],20:[0,0,-side*38]} for n,side,i in legs}})

save("geo/crag_burrower.geo.json", {"format_version":"1.12.0","minecraft:geometry":[{
    "description":{"identifier":"geometry.crag_burrower","texture_width":rig.N,
                   "texture_height":rig.N,"visible_bounds_width":2,
                   "visible_bounds_height":1.5,"visible_bounds_offset":[0,.4,0]},
    "bones":list(rig.bones.values())}]})
save("animations/crag_burrower.animation.json", {"format_version":"1.8.0","animations":rig.clips})
target = rig.ASSETS / "textures/entity/crag_burrower.png"
target.parent.mkdir(parents=True, exist_ok=True)
rig.atlas.save(target)
