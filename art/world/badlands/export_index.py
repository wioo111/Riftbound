"""Write an integration index to stdout. Positions here consistently use X,Y,Z."""
import json
import re
from pathlib import Path

from atmosphere import CHANGES, CUES, DELAY, EXTRA
from check import routes
from export import FUN, OFF, STRUCT
from world import D, H, W, Y, loot, tables, zones


def xyz(xzy):
    x, z, y = xzy
    return [int(x), int(y), int(z)]


def box_xyz(box):
    return [xyz(box[:3]), xyz(box[3:])]


def index():
    parts = []
    for i in range(len(list(STRUCT.glob('*.nbt')))):
        row = (FUN / 'stage' / f'p{i}.mcfunction').read_text().splitlines()[0]
        template, x, y, z = row.split('run place template ')[1].split()
        name = template.split(':')[1]
        dx, dz, dy = map(int, re.fullmatch(r'c(\d+)_(\d+)_(\d+)', name).groups())
        base = [int(x), int(y) - OFF, int(z)]
        if base != [32*dx, 32*dy, 32*dz] or not (STRUCT / (name+'.nbt')).is_file():
            raise ValueError(row)
        parts.append(dict(order=i, template=template, origin=base,
                          size=[min(32, limit-pos) for limit,pos in zip([W,H,D],base)]))
    if len({p['template'] for p in parts}) != 127:
        raise ValueError('Check placement order and chunk count')
    areas = {}
    for key, cues in CUES.items():
        box, spawns = zones[key] if key in zones else (EXTRA[key], [])
        events = [dict(tick=t, sound=s, block=xyz([x,z,y])) for t,s,x,z,y in cues]
        edits = [dict(tick=t, block=xyz(p), expected=before, replacement=after)
                 for (k,t), changes in CHANGES.items() if k==key for p,before,after in changes]
        areas[key] = dict(bounds_inclusive=box_xyz(box),
                          trigger_source='devpack/data/badlands_test/functions/watch.mcfunction',
                          spawn_tick=DELAY.get(key), cues=events,
                          edits=sorted(edits,key=lambda e:e['tick']),
                          spawn_feet=[dict(entity='riftstrata:'+m,block=xyz([x,z,y])) for m,x,z,y in spawns])
    return dict(schema=1,axes='local XYZ, no world offset',size=[W,H,D],ground_support_y=Y,
                sandbox_only_y_offset=OFF,approach_feet=[91.5,35,198.5],
                parts=parts,route_support_blocks={k:list(map(xyz,ps)) for k,ps in routes.items()},
                containers=[dict(block=xyz(p),table=tables.get(p),sample_items=items) for p,items in loot.items()],
                areas=areas)


if __name__ == '__main__':
    print(json.dumps(index(),ensure_ascii=False,indent=2))
