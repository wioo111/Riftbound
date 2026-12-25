#!/usr/bin/env python3
"""Final idempotent exact scene sound-index merge; other keys remain untouched."""
import json,sys
from pathlib import Path
root=Path(__file__).resolve().parents[1]
path=root/'src/main/resources/assets/riftstrata/sounds.json'
before=json.loads(path.read_text())
out=dict(before)
for cue in ('wind','bell','chain','creak','drip','step','latch','stone'):
    assert (path.parent/'sounds/badlands'/f'{cue}.ogg').read_bytes().startswith(b'OggS'),cue
    out['badlands.'+cue]={'sounds':['riftstrata:badlands/'+cue]}
assert all(out[k]==v for k,v in before.items() if not k.startswith('badlands.'))
if '--check' in sys.argv:assert before==out
elif before!=out:path.write_text(json.dumps(out,ensure_ascii=False,indent=2)+'\n')
print('PASS 8 exact Badlands audio index entries; existing other keys preserved')
