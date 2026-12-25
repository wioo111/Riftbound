"""Collision-equivalent existing vanilla materials at the authored bone den.
No runtime writes, new items, loot rules or extra repeat spawner."""
from pathlib import Path
import gzip
from wild_old_dungeon_cues import mark,read_int
from wild_dungeon_loot import parse_spans
ROOT=Path(__file__).resolve().parents[1]/'src/main/resources/data/riftstrata/structures/wild_badlands'
MARKS={
    'settlement_compact_a.nbt': [('minecraft:coarse_dirt',(24,6,23)),('minecraft:red_sandstone',(25,6,24))],
    'settlement_compact_b.nbt': [('minecraft:terracotta',(11,1,29)),('minecraft:terracotta',(11,1,30))],
}
def mapping(data):
    d=parse_spans(gzip.decompress(data));p=d['palette'][1]
    def logical(state):return (state['Name'][1],tuple(sorted((k,v[1]) for k,v in state.get("Properties",(None,{}))[1].items())))
    return d,{tuple(map(read_int,b['pos'][1])):logical(p[read_int(b['state'][1])]) for b in d['blocks'][1]}
def install(data,marks):
    for old,at in marks:
        data=mark(data,old,'minecraft:bone_block',(at,),{'axis':'y'})
    return data
def generate():
    for n,marks in MARKS.items():
        p=ROOT/n;old=p.read_bytes();new=install(old,marks);assert install(new,marks)==new
        od,before=mapping(old);nd,after=mapping(new)
        raw_o,raw_n=gzip.decompress(old),gzip.decompress(new)
        for key in ('entities','size'):
            a,b=od[key],nd[key]
            assert raw_o[a[2]:a[3]]==raw_n[b[2]:b[3]],key
        assert {k for k in before if before[k]!=after[k]}<={at for _,at in marks}
        assert all(after[at][0]=='minecraft:bone_block' for _,at in marks)
        p.write_bytes(new)
if __name__=='__main__':generate();print('Two collision-equivalent vanilla bone markers per real den; unchanged entities and remaining blocks.')
