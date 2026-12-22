#!/usr/bin/env python3
"""Generate the original 16px prism and 32 directional compass needle frames (no borrowed assets)."""
from pathlib import Path
import json, math
from PIL import Image, ImageDraw
ASSETS=Path(__file__).resolve().parents[1]/"src/main/resources/assets/riftstrata"
def model(name,texture,ext=None):
    d={"parent":"minecraft:item/generated","textures":{"layer0":"riftstrata:item/"+texture}}
    if ext:d.update(ext)
    (ASSETS/"models/item"/(name+".json")).write_text(json.dumps(d,indent=2)+"\n")
p=Image.new("RGBA",(16,16));d=ImageDraw.Draw(p)
d.polygon([(8,1),(12,4),(13,9),(8,14),(3,11),(3,5)],fill="#14234a")
d.polygon([(8,2),(11,5),(11,9),(8,13),(4,10),(4,6)],fill="#4598db")
d.polygon([(8,2),(7,8),(4,10),(4,6)],fill="#abf7ff")
d.polygon([(7,8),(9,7),(11,9),(8,13),(4,10)],fill="#5861a9")
d.line([(8,4),(6,8),(9,7),(7,11)],fill="#eefbff")
p.save(ASSETS/"textures/item/charged_prism.png");model("charged_prism","charged_prism")
frames=[]
for j in range(32):
    p=Image.new("RGBA",(16,16));d=ImageDraw.Draw(p)
    d.ellipse((1,1,14,14),fill="#182944")
    d.ellipse((2,2,13,13),fill="#8d9cab",outline="#b6d9dd")
    d.ellipse((4,4,11,11),fill="#273d51",outline="#44657b")
    angle=j*math.tau/32
    x,y=math.sin(angle),-math.cos(angle)
    d.line((7.5-x*3,7.5-y*3,7.5,7.5),fill="#514580",width=1)
    d.line((7.5,7.5,7.5+x*4,7.5+y*4),fill="#91f5ff",width=2)
    d.point((7,7),fill="#fbffff")
    name=f"storm_compass_{j:02d}"
    p.save(ASSETS/"textures/item"/(name+".png"))
    model(name,name)
    if j: frames.append({"predicate":{"angle":j/32},"model":"riftstrata:item/"+name})
model("storm_compass","storm_compass_00",{"overrides":frames})
