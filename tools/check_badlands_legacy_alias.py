#!/usr/bin/env python3
"""Published and paused geometry identities, exact original bytes, and regenerated alias parity.
The native constructor transformation and actual partially generated old save still need Forge."""
from pathlib import Path
import gzip,hashlib,json,sys
import generate_wild_badlands as authored
import wild_badlands_story as story
import wild_dungeon_loot as loot
import wild_dungeon_residents as residents
import immersion_bone_den as bone
import wild_hunter_props as hunter
R=Path(__file__).resolve().parents[1];root=R/'src/main/resources/data/riftstrata';P=root/'structures/wild_badlands'
published=['6fdb50c6f69f3b6aa627d687baf674042e7923080ef1b7ac1f53508a8e08659e','c25dd0cbc2aff69e5b3619f66e2e939bbd024d3388253ee4e882954f4d768778','23872658ddeac1eab5f93fd792451abc7d7a625308d36c56960dffe260291f15']
paused=['900f6965f8a2545601a9771b3a152adf3345fba373d63c5951d0855a4f18acc8','6830340a1b9a2deec296b1f621084eadaa3237358da6d9f39d5ca098024ef0dd','1f4dbb8b8b7bab7cd9a539b858375afb2b7f425f5adab468837cf0fa4e9fa3a0']
sha=lambda b:hashlib.sha256(b).hexdigest()
def size(blob):return tuple(int.from_bytes(v,'big')for v in loot.parse_spans(gzip.decompress(blob))['size'][1])
for n,s in enumerate(('','_a','_b')):
    old=(P/f'settlement{s}.nbt').read_bytes();new=(P/f'settlement_compact{s}.nbt').read_bytes()
    assert sha(old)==published[n] and size(old)==(43,18,35)
    assert sha(new)==paused[n] and size(new)==(59,21,51)
old=(root/'worldgen/template_pool/wild_badlands/settlement.json').read_bytes()
alias=(root/'worldgen/template_pool/wild_badlands/settlement_compact.json').read_bytes()
assert alias==old.replace(b'wild_badlands/settlement',b'wild_badlands/settlement_compact')
b=authored.author();story.decorate(b);story.verify(b);authored.verify(b)
raw=authored.generated(b)['structures/wild_badlands/settlement_compact.nbt']
for c in loot.CACHES:
    if c.structure=='wild_badlands_settlement':raw=loot.rewrite(raw,c.previous,loot.PREFIX+c.key)
assert raw==(P/'settlement_compact.nbt').read_bytes()
for i,slots in enumerate(residents.VILLAGES):
    n='settlement_compact_'+('a'if i==0 else'b')+'.nbt'
    d=residents.insert(raw,slots);d=bone.install(d,bone.MARKS[n])
    if i==0:d=hunter.install(d,slots)
    assert d==(P/n).read_bytes()
for n,s in enumerate(('','_a','_b')):assert sha((P/f'settlement{s}.nbt').read_bytes())==published[n]
if '--integrated' in sys.argv:
    cfg=json.loads((R/'src/main/resources/META-INF/coremods.json').read_text())
    assert cfg['riftstrata_legacy_badlands_piece']=='coremods/riftstrata_legacy_badlands_piece.js'
print('LEGACY_STATIC three published 43 old IDs exact; three paused 59 alias source regeneration byte-identical; actual Forge constructor and old partial save NOT_EXECUTED')
