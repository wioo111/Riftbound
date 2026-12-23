"""Only for a new QA world. Seed persisted evidence explicitly; never imply actual discovery."""
import gzip
import pathlib
import struct
import sys

world=pathlib.Path(sys.argv[1])
if "Synthetic" not in world.name or (world/"level.dat").exists():
    raise SystemExit("not a fresh independent synthetic world")

def label(tag,key):
    b=key.encode()
    return struct.pack(">BH",tag,len(b))+b
def text(key,value):
    b=value.encode()
    return label(8,key)+struct.pack(">H",len(b))+b
def point(x,y,z):
    return ((x&0x3ffffff)<<38)|((z&0x3ffffff)<<12)|(y&0xfff)
def row(x,y,z,ruined=False,demolished=False,target="corruption_ravine",evidence="corruption"):
    return (text("Target","riftstrata:"+target)+label(4,"Anchor")+struct.pack(">Q",point(x,y,z))
            +text("Evidence","verified_"+evidence)+label(1,"Ruined")+bytes([ruined])
            +label(1,"Demolished")+bytes([demolished])+b"\0")

fixture=[row(512,62,0,True,True),row(544,71,0,True,False),row(640,68,0),row(704,74,0)]
if "--village-chart" in sys.argv:
    fixture.append(row(640,70,144,target="lost_village",evidence="village"))
fixture.extend([row(704,55,160,target="expansion_mine",evidence="mine"),row(768,40,176,target="deep_sea_trench",evidence="abyss"),row(832,90,192,target="ice_temple",evidence="ice")])
data=(label(10,"")+label(3,"DataVersion")+struct.pack(">I",3465)+label(10,"data")
      +label(9,"Entries")+struct.pack(">BI",10,len(fixture))+b"".join(fixture)+b"\0\0")
path=world/"data"/"riftstrata_wayfinding_directory.dat"
path.parent.mkdir(parents=True,exist_ok=True)
with path.open("xb") as o:o.write(gzip.compress(data,mtime=0))
