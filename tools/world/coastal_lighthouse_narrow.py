"""Author a smaller shore deck without altering the wide historical template."""
from pathlib import Path
from coastal_lighthouse import ROOT, Tower, write as write_registry

SIZE=(11,21,15)
MIN_X,MIN_Z=3,2
KEY="riftstrata:facility/coastal_lighthouse_narrow"

def project(pos):
    x,y,z=pos
    return x-MIN_X,y,z-MIN_Z

def tower():
    built=Tower()
    # Author in old coordinates to preserve tower, lamp, signs and ladder.
    # Only reduce the hard foundation and move the four decorative moorings to its new corners.
    for x in (MIN_X,MIN_X+SIZE[0]-1):
        for z in (MIN_Z,MIN_Z+SIZE[2]-1):
            built.rect(x,1,z,x,2,z,"stripped_spruce_log",axis="y")
            built.put(x,3,z,"spruce_fence")
    built.blocks={project(pos): v for pos,v in built.blocks.items()
                  if MIN_X <= pos[0] < MIN_X+SIZE[0] and MIN_Z <= pos[2] < MIN_Z+SIZE[2]}
    return built

def write(root=ROOT):
    write_registry(root,element_location=KEY,write_wide=False)
    p=root/"structures/facility/coastal_lighthouse_narrow.nbt"
    p.parent.mkdir(parents=True,exist_ok=True)
    p.write_bytes(tower().encode(SIZE))

if __name__=="__main__":write()
