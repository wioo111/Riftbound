#!/usr/bin/env python3
"""Read-only source gates and finite model regression for existing paid chart chains.
No native server, world edits, payment or map issuance is asserted by these checks.
"""
import argparse
from dataclasses import dataclass,replace
from pathlib import Path
import subprocess,unittest
BASE='706d0e6fa794c80622da9f707d2ec948a47028cfb4829dbbd3a63f85e8f3aed3'
REL='src/main/java/dev/riftstrata/world/crafts/ChartMaintenance.java'
DIR='src/main/java/dev/riftstrata/world/wayfinding/WayfindingDirectory.java'
def git(repo,ref,path):return subprocess.check_output(['git','show',ref+':'+path],cwd=repo,text=True)
def between(s,start,end):return s.split(start,1)[1].split(end,1)[0]

def check_source(repo,src):
    old=git(repo,BASE,REL)
    directory=git(repo,BASE,DIR)
    assert 'putIfAbsent(oldId,replacement.copyWithCount(1))'in directory and 'getOrDefault(oldId,ItemStack.EMPTY).copy()'in directory
    assert 'private static final int MAX_EXISTING_RECHART_LINKS = 16;'in src
    trace=between(src,'private static Existing resolvedExisting(','private static boolean demolished(')
    assert 'originalProof==null||originalProof.contains("kind")||oldId<0||original.locked'in trace
    assert 'level.dimension().equals(original.dimension)'in trace
    assert 'seenIds.add(oldId)'in trace and 'seenAnchors.add(old.asLong())'in trace
    assert 'step<MAX_EXISTING_RECHART_LINKS' in trace and 'step+1>=MAX_EXISTING_RECHART_LINKS' in trace
    assert 'map.isEmpty()||!map.is(Items.FILLED_MAP)||!target.equals(VillageWayfinding.mapTarget(map))' in trace
    assert 'proof.contains("kind")||!proof.contains("anchor",Tag.TAG_LONG)'in trace
    assert 'map.getTag()==null||map.getTag().contains(PENDING)'in trace
    assert 'level.dimension().location().toString().equals(proof.getString("dimension"))'in trace
    assert 'id==null||id<0||!seenIds.add(id)||state==null||state.locked'in trace
    assert 'level.dimension().equals(state.dimension)'in trace
    assert 'seenAnchors.add(position.asLong())||level.isOutsideBuildHeight(position)'in trace
    assert 'getWorldBorder().isWithinBounds(position)'in trace
    assert trace.index('Wayfinding.saleEntrance(level,target,position)')<trace.index('Wayfinding.isDemolished(level,target,position)')<trace.index('map=Wayfinding.rechartedMap(level,id)')
    assert not any(x in trace for x in ('requestMerchant','issueObserved','rememberRechart','otherEntrance','newMerchantRow'))
    assert trace.count('Wayfinding.rechartedMap(')==1
    # Preserve exact existing normal old-map (no mapped replacement) search
    # and pay/issue semantics. The only added pending field disambiguates
    # the specific already issued terminal from the old unbound preview.
    preview=between(src,'public static boolean preview(','private record Existing(')
    assert 'resolvedExisting(server,target,id,previous,state,old,settled)' in preview
    assert 'if(chain!=null)pending.putInt(SETTLED_ID,chain.id());'in preview and 'else pending.remove(SETTLED_ID);'in preview
    assert preview.count('Wayfinding.requestMerchant(')==1 and 'else if (settled.isEmpty()) Wayfinding.requestMerchant(server,origin,target);'in preview
    unmapped='? Wayfinding.otherEntrance(server,origin,target,previous,0).map(Wayfinding.Result::position).orElse(null)'
    assert unmapped in preview and unmapped in old
    verify=between(src,'private static Take verify(','public static boolean mayPickup(')
    assert 'pending.contains(SETTLED_ID,Tag.TAG_INT)'in verify and 'resolvedExisting(level,target,id,old,state,out,map)'in verify
    assert 'chain.id()==pending.getInt(SETTLED_ID)&&expected.equals(chain.position())'in verify
    assert 'new Take(id,chain.item(),target,null)'in verify and 'if (pending.contains(SETTLED_ID)||!Wayfinding.canRememberRechart(level)) return null;'in verify
    assert verify.index('if (!map.isEmpty())')<verify.index('Wayfinding.otherEntrance(')
    assert between(src,'var result=Wayfinding.otherEntrance(level,BlockPos.of(pending.getLong("origin"))','public static boolean mayPickup(')==between(old,'var result=Wayfinding.otherEntrance(level,BlockPos.of(pending.getLong("origin"))','public static boolean mayPickup(')
    assert src.split('public static boolean mayPickup(',1)[1]==old.split('public static boolean mayPickup(',1)[1]
    assert between(src,'private static boolean demolished(','private record Take(')==between(old,'private static boolean demolished(','private record Take(')
    print('EXACT STATIC SOURCE GATES PASS: retained normal/quick payment+craft, old new-issue flow; no existing-edge issue/overwrite/search in new resolver.')

@dataclass(frozen=True)
class Link:
    id:int
    anchor:int
    status:str='current'
    same_target:bool=True
    proof:bool=True
    kind:bool=False
    same_dimension:bool=True
    saved:bool=True
    saved_dimension:bool=True
    locked:bool=False
    border:bool=True
    native_map:bool=True
    pending_preview:bool=False

# Independent finite model of the bounded Java checks. It consumes a
# read-only dictionary of already-paid mappings. No generation/issuance.
def trace(maps,start_id=0,start_anchor=100,original_valid=True):
    if not original_valid or start_id<0:return None,0
    seen={start_id};anchors={start_anchor};m=maps.get(start_id);reads=1
    for step in range(16):
        if m is None or not(m.native_map and not m.pending_preview and m.same_target and m.proof and not m.kind and m.same_dimension
                and m.id>=0 and m.id not in seen and m.saved and not m.locked and m.saved_dimension
                and m.anchor not in anchors and m.border):return None,reads
        seen.add(m.id);anchors.add(m.anchor)
        if m.status=='current':return (m.id,m.anchor),reads
        if m.status!='demolished' or step+1>=16:return None,reads
        m=maps.get(m.id);reads+=1
    return None,reads
def take(maps,preview):
    again,_=trace(maps)
    return again if again==preview and preview is not None else None
class Controls(unittest.TestCase):
    def setUp(self):
        self.b=Link(1,200,'demolished');self.c=Link(2,300)
        self.maps={0:self.b,1:self.c}
    def test_current_first_exact_no_next_read(self):
        self.assertEqual(trace({0:replace(self.b,status='current'),1:self.c}),((1,200),1))
    def test_demolished_A_B_chain_reuse_C(self):
        original=dict(self.maps);self.assertEqual(trace(self.maps),((2,300),2));self.assertEqual(self.maps,original)
    def test_three_existing_edges(self):
        a={0:self.b,1:replace(self.c,status='demolished'),2:Link(3,400)}
        self.assertEqual(trace(a),((3,400),3))
    def test_unknown_intermediate_never_skip(self):
        self.assertEqual(trace({0:replace(self.b,status='unknown'),1:self.c}),(None,1))
    def test_unknown_unloaded_without_positive_demolition(self):
        self.assertEqual(trace({0:replace(self.b,status='unloaded'),1:self.c}),(None,1))
    def test_demolished_missing_existing_tail(self):self.assertEqual(trace({0:self.b}),(None,2))
    def test_locked_intermediate(self):self.assertEqual(trace({0:replace(self.b,locked=True),1:self.c}),(None,1))
    def test_locked_terminal(self):self.assertEqual(trace({0:self.b,1:replace(self.c,locked=True)}),(None,2))
    def test_wrong_target(self):self.assertEqual(trace({0:replace(self.b,same_target=False),1:self.c}),(None,1))
    def test_wrong_dimension(self):self.assertEqual(trace({0:replace(self.b,same_dimension=False),1:self.c}),(None,1))
    def test_wrong_native_saved_dimension(self):self.assertEqual(trace({0:replace(self.b,saved_dimension=False),1:self.c}),(None,1))
    def test_no_native_saved_map(self):self.assertEqual(trace({0:replace(self.b,saved=False),1:self.c}),(None,1))
    def test_unknown_kind_or_survey(self):self.assertEqual(trace({0:replace(self.b,kind=True),1:self.c}),(None,1))
    def test_missing_proof(self):self.assertEqual(trace({0:replace(self.b,proof=False),1:self.c}),(None,1))
    def test_unfinished_preview_is_not_paid(self):self.assertEqual(trace({0:replace(self.b,pending_preview=True),1:self.c}),(None,1))
    def test_not_a_filled_map(self):self.assertEqual(trace({0:replace(self.b,native_map=False),1:self.c}),(None,1))
    def test_outside_world(self):self.assertEqual(trace({0:replace(self.b,border=False),1:self.c}),(None,1))
    def test_negative_map_id(self):self.assertEqual(trace({0:replace(self.b,id=-7),1:self.c}),(None,1))
    def test_self_map_id_cycle(self):self.assertEqual(trace({0:replace(self.b,id=0),1:self.c}),(None,1))
    def test_two_edge_id_cycle(self):self.assertEqual(trace({0:self.b,1:replace(self.c,id=1)}),(None,2))
    def test_two_edge_anchor_cycle(self):self.assertEqual(trace({0:self.b,1:replace(self.c,anchor=100)}),(None,2))
    def test_repeat_intermediate_anchor(self):self.assertEqual(trace({0:self.b,1:replace(self.c,anchor=200)}),(None,2))
    def test_original_not_compatible(self):self.assertEqual(trace(self.maps,original_valid=False),(None,0))
    def test_exact_16_existing_paid_edges(self):
        a={i:Link(i+1,200+i,'demolished'if i<15 else'current')for i in range(16)}
        self.assertEqual(trace(a),((16,215),16))
    def test_no_17th_lookup(self):
        a={i:Link(i+1,200+i,'demolished'if i<16 else'current')for i in range(17)}
        self.assertEqual(trace(a),(None,16))
    def test_preview_take_exact_terminal(self):self.assertEqual(take(self.maps,(2,300)),(2,300))
    def test_take_changed_terminal_id_no_transfer(self):self.assertIsNone(take({0:self.b,1:replace(self.c,id=3)},(2,300)))
    def test_take_changed_terminal_anchor_no_transfer(self):self.assertIsNone(take({0:self.b,1:replace(self.c,anchor=301)},(2,300)))
    def test_take_terminal_demolished_no_transfer(self):self.assertIsNone(take({0:self.b,1:replace(self.c,status='demolished')},(2,300)))
    def test_take_no_existing_preview_no_transfer(self):self.assertIsNone(take(self.maps,None))
if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('--repo',type=Path,required=True)
    g=p.add_mutually_exclusive_group(required=True);g.add_argument('--source-file',type=Path);g.add_argument('--git-ref')
    v=p.parse_args();repo=v.repo.resolve(strict=True)
    s=v.source_file.read_text()if v.source_file else git(repo,v.git_ref,REL)
    check_source(repo,s)
    result=unittest.TextTestRunner(verbosity=2).run(unittest.defaultTestLoader.loadTestsFromTestCase(Controls))
    raise SystemExit(not result.wasSuccessful())
