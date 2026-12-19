"""Generate the wreck hermit's original carved spiral, asymmetric claws and rig."""
import argparse
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import rig


def generate(dest=None):
    if dest is not None:
        rig.ASSETS = Path(dest)
    rig.N=128
    rig.atlas=Image.new("RGBA", (128,128))
    rig.colors.update(shell="66534b",edge="87765d",ridge="bea57e",shell_moss="567963",
                      leg="654244",flesh="a36053",claw="bd7755",eye="ecbd70",shadow="303b40")
    rig.bone("root",[0,0,0])
    rig.bone("shell",[0,4,2],"root")
    rig.bone("mantle",[0,3,0],"root")
    rig.bone("claw_l",[-3,2,-3],"mantle")
    rig.bone("claw_r",[3,2,-3],"mantle")
    rig.bone("pincer_l",[-4,2,-5],"claw_l")
    rig.bone("pincer_r",[4,2,-5],"claw_r")
    rig.box("shell",[0,5,2],[9,7,8],"shell")
    rig.box("shell",[.5,8,2],[8,3,7],"edge")
    rig.box("shell",[1,9.5,2.5],[5,1,5],"ridge")
    rig.box("shell",[0,5,5.7],[7,5,1],"edge")
    rig.box("shell",[2,5.6,6.2],[5,3,1],"shell_moss")
    rig.box("shell",[-.4,7,6.8],[4,2,1],"ridge",[0,0,23])
    rig.box("shell",[4.7,6,1.5],[1,5,5],"edge",[25,0,0])
    rig.box("shell",[5.1,7.5,2.0],[1,2,3],"ridge",[25,0,0])
    rig.box("shell",[5.6,6.5,2.5],[1,2,2],"shell_moss",[15,0,0])
    rig.box("shell",[-4.5,5.7,2],[1,4,3],"ridge")
    rig.box("shell",[0,4,-2.1],[6,4,1],"shadow")
    rig.box("mantle",[0,2.6,-1.4],[6,3,5],"flesh")
    for side,label in ((-1,"l"),(1,"r")):
        rig.box("mantle",[1.6*side,4.4,-3.9],[1,2,1],"leg")
        rig.box("mantle",[1.6*side,5.6,-4.05],[1,1,1],"eye")
        rig.box("claw_"+label,[side*3.8,2.5,-4.5],[2,2,3],"leg",[0,side*20,0])
        rig.box("claw_"+label,[side*(4.65 if side>0 else 4.05),2,-6.0],[3 if side>0 else 2,2,3],"claw")
        rig.box("pincer_"+label,[side*(5.5 if side>0 else 4.2),2.2,-7.8],[2,1,2],"ridge")
        for n,z in enumerate((-1.4,.5,2.1)):
            name=f"foot_{label}{n}"
            rig.bone(name,[side*2.9,2.3,z],"mantle")
            rig.box(name,[side*3.8,1.7,z],[3,1,1],"leg",[0,side*(14+12*n),side*-25])
            rig.box(name,[side*5.4,.6,z+.2*n],[2,1,1],"flesh",[0,side*(10+8*n),side*25])

    z=[0,0,0]
    tuck=[0,.5,2.5]
    for name,duration,loop in (("idle",32,True),("scuttle",14,True),("withdraw",6,False),
        ("shell",24,True),("emerge",18,False),("tell",12,False),("snap",9,False),
        ("hurt",10,False),("death",18,False)):
        half=duration//2
        tracks={}
        if name in ("idle","scuttle","hurt"):
            swing={"idle":3,"scuttle":23,"hurt":14}[name]
            tracks["shell"]={0:z,half:[0,0,swing//2],duration:z}
            for side in ("l","r"):
                for n in range(3):
                    direction=1 if (n+(side=="r"))%2 else -1
                    tracks[f"foot_{side}{n}"]={0:z,half:[swing*direction,0,swing],duration:z}
        elif name in ("withdraw","shell","emerge"):
            start,end={"withdraw":(z,tuck),"shell":(tuck,tuck),"emerge":(tuck,z)}[name]
            tracks["mantle.position"]={0:start,half:[0,(start[1]+end[1])/2,(start[2]+end[2])/2],duration:end}
            tracks["mantle.scale"]={0:[1,1,1] if start==z else [.5,.64,.6],
                duration:[1,1,1] if end==z else [.5,.64,.6]}
            tracks["shell"]={0:z,half:[-9 if name!="shell" else -1,0,0],duration:z}
        elif name in ("tell","snap"):
            for side,i in (("l",-1),("r",1)):
                tracks["claw_"+side]={0:z,half:[-20,i*17,0],duration:[-17,i*12,0] if name=="tell" else z}
                tracks["pincer_"+side]={0:[0,i*25,0] if name=="snap" else z,half:[0,i*38 if name=="tell" else 0,0],
                    duration:[0,i*25,0] if name=="tell" else z}
        else:
            tracks["root"]={0:z,9:[0,0,28],18:[0,0,67]}
            tracks["mantle.position"]={0:z,18:tuck}
        rig.clip(name,duration,tracks,loop=loop)

    desc=dict(identifier="geometry.wreck_hermit",texture_width=128,texture_height=128,
              visible_bounds_width=1.8,visible_bounds_height=1.4,visible_bounds_offset=[0,.25,0])
    rig.save("geo/wreck_hermit.geo.json",{"format_version":"1.12.0","minecraft:geometry":[
        {"description":desc,"bones":list(rig.bones.values())}]})
    rig.save("animations/wreck_hermit.animation.json",{"format_version":"1.8.0","animations":rig.clips})
    out=rig.ASSETS / "textures/entity/wreck_hermit.png"
    out.parent.mkdir(parents=True,exist_ok=True)
    rig.atlas.save(out)


if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output",type=Path)
    generate(parser.parse_args().output)
