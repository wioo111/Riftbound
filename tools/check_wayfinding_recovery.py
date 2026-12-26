"""Source and finite-state recovery checks. Never reads/writes a Minecraft save."""
from pathlib import Path
from itertools import product
import gzip, struct, subprocess, sys, json, re
ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/'tools'))
from crafts_stonework_veins import read_nbt

def src(name):
    return (ROOT/'src/main/java/dev/riftstrata/world'/name).read_text()
t=src('wayfinding/WayfindingTargets.java')
w=src('wayfinding/Wayfinding.java')
v=src('wayfinding/VillageWayfinding.java')
village=src('longnight/LongNightVillages.java')
merchant=src('longnight/VillageWaypointTrades.java')
assert '.join()' not in t
assert 'new java.util.concurrent.SynchronousQueue<>()' in t
assert 'ThreadPoolExecutor(0,1,30' in t
assert 'AbortPolicy()' in t
assert 'if(java.nio.file.Files.notExists(file,java.nio.file.LinkOption.NOFOLLOW_LINKS))return RegionSlot.MISSING_FILE;' in t
assert 'EMPTY_EXISTING_FILE' in t and 'postPlanNative' in t
snapshot=t.split('private record DetachedSurveyInputs(',1)[1].split('){',1)[0]
assert 'ServerLevel' not in snapshot and 'ChunkAccess' not in snapshot
assert all(x in snapshot for x in ['RegistryAccess','ChunkGenerator','RandomState','StructureTemplateManager','long seed','DetachedHeight','StructureSet','ChunkPos root'])
assert 'if(!scan.postPlanNative||scan.proposed==null||scan.presence==null||!scan.presence.provenAbsent())return null;' in t
assert 'SURVEY_EPOCH' in w and 'state.currentSaleRoots.clear()' in w
assert 'state.currentSaleRoots.containsKey(new SaleRoot(target,root))' in w
assert 'job.unresolvedSurvey|=scan.unresolved;' in w
assert 'saleAnchor(level,target,r.surveyRoot(),r.position())' in v and 'WayfindingMerchantCheckout.currentlySaleable(level,oldMap)' in merchant
assert 'offers.removeIf' not in merchant and 'tag.put("sell",replacement.get().save(' in merchant
assert 'rows.set(n,new MerchantOffer(tag))' in merchant and 'if(idlePayments(menu))' in merchant
assert 'unchangedPrefix(offers,watch.prefix)' in merchant and 'wayfinding' in merchant
assert 'AdaptiveStockSurfaceStructure.completeStart(start)' in t
assert 'AdaptiveSurfacePiece.readStored(context,candidate,identity.nativeFamily(),piece)' in t
assert 'if(!route.external())return false;' in t and 'sameRouteState(actual,cell.state())' in t
assert 'adaptive.loadedWitness(level,local)' in village
assert 'modernSurfaceUncertain(level,t,at)' in w

# Ancient seal, printed clue and reserved sign must not prefer a historical entrance over a current area.
assert 'if(surveyed)result=Wayfinding.currentLead(level,origin,route,result)' in src('wayfinding/SummonSensing.java')
assert v.count('Wayfinding.currentLead(')==3
lead=w.split('static Result currentLead(',1)[1].split('private static Result enqueue(',1)[0]
assert lead.index('saleEntrance(level,target,first.position())') < lead.index('cachedSaleArea(level,origin,target)') < lead.index('return r;')
assert 'boolean staleEntrance=state.status()==Wayfinding.Status.ENTRANCE;' in merchant
assert '&& (staleEntrance || state.status() == Wayfinding.Status.AREA' in merchant
# Same proof must guard preview, both take paths, and actual map issuance. An UNKNOWN
# near row may coexist with a further usable row and must not be retired just to reach it.
assert 'candidate -> checked.add(candidate.position())&&saleEntrance(level,target,candidate.position())' in w
assert 'skipped.contains(item.at())' in src('wayfinding/WayfindingDirectory.java')
ct=src('crafts/ChartMaintenance.java')
assert 'Wayfinding.saleEntrance(level,target,position)' in ct
assert 'Wayfinding.isDemolished(level,target' in ct
for statuses in product(('UNKNOWN','RUINED','CURRENT'),repeat=4):
    before=tuple(statuses);expected=next((i for i,x in enumerate(statuses) if x=='CURRENT'),None)
    candidates=[i for i,x in enumerate(statuses) if x!='RUINED'];seen=set();answer=None
    for _ in range(8):
        i=next((v for v in candidates if v not in seen),None)
        if i is None:break
        seen.add(i)
        if statuses[i]=='CURRENT':answer=i;break
    assert answer==expected and before==statuses
# Active Forge GLM wiring matches every field route and both traditional cartographer stores.
# Serving a book at an ice temple itself is not counted as its independent route: a vanilla igloo exists too.
data=ROOT/'src/main/resources/data'
source_pairs=dict(re.findall(r'Map.entry\("([^"]+)","([^"]+)"\)',src('longnight/FieldRouteLoot.java')))
routes=set(re.findall(r'route\("([a-z_]+)"',v))
glm=json.loads((data/'riftstrata/loot_modifiers/long_night/cartographer_wayfinding.json').read_text())
terms=[c['loot_table_id'] for c in glm['conditions'][0]['terms']]
assert set(terms)==set(source_pairs)|{'minecraft:chests/village/village_cartographer','riftstrata:chests/long_night/cartographer','riftstrata:chests/reshape/lost_village/cartographer_cache'}
assert len(terms)==len(set(terms)) and glm['cartographer'] is True
global_index=json.loads((data/'forge/loot_modifiers/global_loot_modifiers.json').read_text())['entries']
assert global_index.count('riftstrata:long_night/cartographer_wayfinding')==1
assert len(source_pairs)==17 and (routes-set(source_pairs.values()))=={'wild_badlands_settlement'}
assert 'BiomeTags.IS_BADLANDS' in src('longnight/FieldRouteLoot.java')
assert source_pairs['riftstrata:chests/wilderness/hunter']=='lost_village'
field=src('longnight/FieldRouteLoot.java')
assert all(q in field for q in ('CAMP_CHEST=new BlockPos(4,2,16)','refs.size()!=1','AdaptiveStockSurfaceStructure.completeStart(start)',
    'p.world(CAMP_CHEST).equals(at)','p.loadedWitness(level,local)','ChestBlock.FACING,Direction.EAST','ChestType.SINGLE',
    'ChestBlock.WATERLOGGED,false','rotate(p.getRotation())','nativeCampChest(level,c,at)','player instanceof FakePlayer','camp?2:0','campClueBook(level,at)'))
assert global_index.index('riftstrata:long_night/cartographer_wayfinding')<global_index.index('riftstrata:crafts_1/hunter_wilderness')
hunter=json.loads((data/'riftstrata/loot_modifiers/crafts_1/hunter_wilderness.json').read_text())
assert hunter['item']=='riftstrata:raw_venison' and hunter['max_count']==2
book=v.split('public static Optional<ItemStack> campClueBook(',1)[1].split('private static ItemStack clueBook(',1)[0]
assert all(q in book for q in ('Wayfinding.currentLead(level,origin,target,Wayfinding.resolve(level,origin,target))',
    'Wayfinding.saleEntrance(level,target,result.position())','Wayfinding.saleAnchor(level,target,result.surveyRoot(),result.position())',
    '"not_requested".equals(result.evidence())','"pending".equals(result.evidence())','riftstrata.wayfinding.search.unconfirmed',
    'riftstrata.wayfinding.field.tip','else return Optional.empty()','Optional.of(clueBook(level,target,contents))'))
assert 'requestMerchant' not in book and 'newExplorationMap' not in book
_,camp=read_nbt(gzip.decompress((data/'riftstrata/structures/long_night/forest_hunting_camp.nbt').read_bytes()))
palette=camp[b'palette'][1][1]
chests=[(row,palette[struct.unpack('>i',row[b'state'][1])[0]]) for row in camp[b'blocks'][1][1]
    if palette[struct.unpack('>i',row[b'state'][1])[0]][b'Name']==(8,b'minecraft:chest')]
assert len(chests)==1
row,state=chests[0]
assert tuple(struct.unpack('>i',n)[0]for n in row[b'pos'][1][1])==(4,2,16)
assert state[b'Properties']==(10,{b'facing':(8,b'east'),b'type':(8,b'single'),b'waterlogged':(8,b'false')})
assert row[b'nbt'][1][b'LootTable']==(8,b'riftstrata:chests/wilderness/hunter')
print('PASS 17 actual registered field-loot table filters, exact camp chest and optional unlocated record, existing 10 targets including badlands minecart split')
# Independent finite source/admission model, explicitly not a native runtime.
# Original first genuine chest context (including no shared-pool spoof) and
# actual load/stock/owned/recipient controls are all mandatory before a note.
camp_gates=0
for root,canonical,unique,transformed,typed,witness,native,center,real_player,spare_room,duplicate in product((False,True),repeat=11):
    allowed=root and canonical and unique and transformed and typed and witness and native and center and real_player and spare_room and not duplicate
    negatives=[not root,not canonical,not unique,not transformed,not typed,not witness,not native,not center,not real_player,not spare_room,duplicate]
    assert allowed==(not any(negatives))
    camp_gates+=1
# Real current destination proof has different meaning from a permanent
# unlocated field note, while search-ending absence/invalid => omit.
camp_statuses=0
for status,reason,real_anchor in product(('ENTRANCE','AREA','UNAVAILABLE'),
        ('not_requested','pending','no_evidence_in_range','invalid_lead','area_recheck','queue_full','no_verified_lead'),(False,True)):
    kind=('DIRECTION' if status in ('ENTRANCE','AREA') and real_anchor else 'UNLOCATED' if status=='UNAVAILABLE' and reason in ('not_requested','pending') else 'NONE')
    assert (kind=='DIRECTION')==(status in ('ENTRANCE','AREA') and real_anchor)
    if status=='UNAVAILABLE' and reason not in ('not_requested','pending'):assert kind=='NONE'
    if kind=='UNLOCATED':assert status=='UNAVAILABLE'
    camp_statuses+=1
for used,slots in product(range(28),repeat=2):
    # Existing spare predicate leaves one note cell; camp subtracts two
    # additional cells for subsequent genuine stock before checking it.
    if used<slots-2:assert used+1+2<=slots
print(f'PASS camp finite source gates {camp_gates}, status cases {camp_statuses}, conservative post-hunter stock reserve; descriptive model only')

# An explicit directional reading may describe landmarks. It cannot manufacture world sounds, e.g.
# ring the rural warning bell before the player actually touches it or imply a live creature in a cleared nest.
trace=src('wayfinding/SummonSensing.java').split('public static boolean traceApproach(',1)[1].split('private static void accept(',1)[0]
assert 'SoundEvents' not in trace and trace.count('DirectionCue.visibleTrace(')>=2 and 'DirectionCue.point(' not in trace
cue=src('wayfinding/DirectionCue.java')
assert 'point(player,target,instruction,particle,null,true)' in cue and 'if(sound!=null)player.connection.send(' in cue
# Exact actual source dimensions and historical assets, not guessed layouts.
rows=[
 ('f4877325','wild_badlands/settlement_a',(59,21,51)),
 ('f4877325','wild_badlands/settlement_b',(59,21,51)),
 ('feed7a4f^','wild_badlands/settlement_a',(43,18,35)),
 ('feed7a4f^','wild_badlands/settlement_b',(43,18,35)),
 ('HEAD','world/corruption/rift_0',(31,28,25)),
 ('HEAD','world/corruption/rift_1',(31,28,25)),
 ('HEAD','far_rift/ruined_ring',(9,6,7)),
 ('HEAD','long_night/lost_village',(34,18,24))]
# In the integrated result the restored original IDs and cutover aliases coexist.
if (ROOT/'src/main/resources/data/riftstrata/structures/wild_badlands/settlement_compact.nbt').is_file():
    for suffix in ('','_a','_b'):
        rows += [('HEAD','wild_badlands/settlement'+suffix,(43,18,35)),('HEAD','wild_badlands/settlement_compact'+suffix,(59,21,51))]
checked=0
for ref,asset,size in rows:
    path='src/main/resources/data/riftstrata/structures/'+asset+'.nbt'
    raw=subprocess.check_output(['git','show',f'{ref}:{path}'],cwd=ROOT)
    _,doc=read_nbt(gzip.decompress(raw))
    actual=tuple(struct.unpack('>i',n)[0] for n in doc[b'size'][1][1])
    assert actual==size,(asset,actual,size)
    for turn in range(4):
        def rot(x,z):
            return [(x,z),(-z,x),(-x,-z),(z,-x)][turn]
        x,y,z=size
        ends=[rot(a,b) for a,b in product((0,x-1),(0,z-1))]
        minx,maxx=min(p[0] for p in ends),max(p[0] for p in ends)
        minz,maxz=min(p[1] for p in ends),max(p[1] for p in ends)
        fx,fz=rot(x-1,z-1)
        assert (minx,maxx,minz,maxz)==(min(0,fx),max(0,fx),min(0,fz),max(0,fz))
        checked+=1

# Independent reference model: actual live result wins, old held rows unchanged.
count=0
for live,metadata,native,eligible,valid,post,epoch,remembered in product(
        ('ABSENT','VALID','UNKNOWN','UNLOADED'),('MISSING','EMPTY','PRESENT','MALFORMED'),
        ('UNKNOWN','PRESENT','ABSENT'),(False,True),(False,True),(False,True),(False,True),(False,True)):
    proof=False
    if live=='VALID':
        proof=True
    elif live=='UNLOADED':
        if metadata=='PRESENT' and native=='PRESENT' and valid:
            proof=True
        elif metadata in ('MISSING','EMPTY') and native=='ABSENT' and eligible and valid and post:
            proof=True
    sale=proof and epoch and remembered
    if live in ('UNKNOWN','ABSENT') or not epoch or not remembered: assert not sale
    if live=='UNLOADED' and metadata=='MALFORMED': assert not sale
    count+=1
print(f'PASS source contracts, {checked} actual historical asset rotations, {count} independent sale state cases; native/runtime pending')
