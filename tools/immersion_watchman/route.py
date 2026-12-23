"""Two genuinely unlit fixtures inside original library variant zero, after existing overlays."""
import sys,gzip,json
from pathlib import Path
ROOT=Path(__file__).resolve().parents[2];sys.path.insert(0,str(ROOT/'tools'))
from wild_old_dungeon_cues import mark,read_int
from wild_dungeon_loot import parse_spans
DATA=ROOT/'src/main/resources/data/riftstrata'
REL='structures/ancient/library_courtyard_0.nbt'
LAMPS=((18,2,4),(18,2,9));HOOKS=((17,4,4),(17,4,9))
def layout(data):
    d=parse_spans(gzip.decompress(data));p=d['palette'][1];bl={tuple(map(read_int,x['pos'][1])):p[read_int(x['state'][1])] for x in d['blocks'][1]}
    return d,bl
def install(data):
    d,bl=layout(data)
    for x,y,z in LAMPS:
        assert bl[(x,y,z)]['Name'][1] in ('minecraft:deepslate_bricks','minecraft:redstone_lamp')
        assert bl[(17,1,z)]['Name'][1]=='minecraft:air' and bl[(17,2,z)]['Name'][1]=='minecraft:air'
        assert bl[(17,0,z)]['Name'][1]=='minecraft:deepslate_tiles'
        assert bl[(18,4,z)]['Name'][1]=='minecraft:deepslate_bricks'
        assert bl[(17,3,z)]['Name'][1]=='minecraft:air'
    # Support and block collision remain in wall; chain projects above head space.
    data=mark(data,'minecraft:deepslate_bricks','minecraft:redstone_lamp',LAMPS,{'lit':'false'})
    data=mark(data,'minecraft:air','minecraft:chain',HOOKS,{'axis':'x','waterlogged':'false'})
    return data
def generate(target=DATA):
    p=target/REL;data=p.read_bytes();new=install(data);assert install(new)==new
    a,old=layout(data);b,after=layout(new)
    assert a['entities'][1]==b['entities'][1] and a['size'][1]==b['size'][1]
    changed={k for k in old if old[k]!=after[k]};assert changed<=set(LAMPS+HOOKS)
    p.write_bytes(new)
if __name__=='__main__':generate();print('Watchman existing library route: two unlit collision-equivalent wall lamps and two empty high chains; idempotent.')
