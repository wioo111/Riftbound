"""Verify/rebuild just the authored collapsed Palace standard template."""
from argparse import ArgumentParser
import gzip
import io
from pathlib import Path
from abyss import named, tagmap, strtag, seq, integer

SIZE = (17, 14, 19)
PATH = Path(__file__).resolve().parents[2] / "src/main/resources/data/riftbound/structures/far_rift/sites/collapsed_palace.nbt"


def template():
    blocks = {}
    def put(x, y, z, name, nbt=None, **states):
        assert all(0 <= a < b for a,b in zip((x,y,z),SIZE))
        blocks[x,y,z] = (('minecraft:'+name, tuple(sorted(states.items()))), nbt)
    # Preserve original seven-by-seven pad and both side lanes. North/right
    # decorative wings are gone; beyond local z12 the terrain stays intact.
    for x in range(5,12):
        for z in range(6,13):
            put(x,0,z,'smooth_basalt')
    for x in (5,11):
        for y in (1,2):
            put(x,y,6,'cracked_polished_blackstone_bricks')
    for x in range(6,11):
        put(x,1,6,'polished_blackstone_wall')
    for x in (6,7,9,10):
        put(x,3,6,'chiseled_polished_blackstone')
    put(6,1,6,'tuff')
    put(10,1,6,'tuff')
    put(6,1,8,'sea_lantern')  # Exact CourtLordContent marker.
    put(11,1,12,'barrel',tagmap({'id':strtag('minecraft:barrel'),
                               'LootTable':strtag('minecraft:chests/stronghold_corridor')}),
        facing='up',open='false')
    # No written air outside the pad, no deck blocks at z13..18, no supports
    # suspended down into void, and no gameplay event in the template.
    palette = sorted({state for state,_ in blocks.values()})
    raw = named("",tagmap({
        'DataVersion':integer(3465), 'size':seq(3,*SIZE), 'entities':seq(10),
        'palette':seq(10,*[{'Name':strtag(name),**({'Properties':tagmap({k:strtag(v) for k,v in props})} if props else {})}
                            for name,props in palette]),
        'blocks':seq(10,*[{'pos':seq(3,*p), 'state':integer(palette.index(state)),
                            **({'nbt':nbt} if nbt else {})} for p,(state,nbt) in sorted(blocks.items())]),
    }))
    return raw


def main():
    parser = ArgumentParser(description=__doc__)
    parser.add_argument('--write', action='store_true')
    args = parser.parse_args()
    data=template()
    if PATH.is_file() and gzip.decompress(PATH.read_bytes()) == data:
        print('Collapsed Palace terrace: verified exact raw NBT')
        return
    if not args.write: parser.error('template missing or differs; use --write for intentional regeneration')
    buf=io.BytesIO()
    with gzip.GzipFile(fileobj=buf,mode='wb',mtime=0) as stream: stream.write(data)
    PATH.parent.mkdir(parents=True,exist_ok=True)
    PATH.write_bytes(buf.getvalue())
    print('Collapsed Palace terrace: updated only the intended NBT')


if __name__=='__main__':
    main()
