"""Read authentic detached prior saves; never runs game, modifies chunks or writes a copy."""
from pathlib import Path
import json,sys
D=Path(__file__).resolve().parent;R=D.parent
sys.path[:0]=[str(R/'qa-landform61-guard-worker'),str(R/'qa-repo/tools/world')]
import batch
from probe_abyss_v013 import Regions
M=R/'qa-abyss33-revisit/conduit33-r2/Conduit33Synthetic'
UUID='33000000-0000-4000-8000-000000000001'
ACTOR='9051d5d1b41974beb8f44bed64dea844f5aa52694e88b72562a79f1b03f03163'
WINDOW=(367,29,-535)
SOURCE=(366,29,-535)
CROSS=(368,29,-535)
NEG=(367,29,-534)
LOWER=(367,28,-535)
RETREAT=(365,35,-535)
def scan():
 p=M/'playerdata'/f'{UUID}.dat'
 assert batch.sha(p)==ACTOR and batch.seed(M)==12001 and not batch.force(M)
 actor=batch.nbt(p);conduit=[v for v in actor.get('ActiveEffects',[]) if v.get('forge:id')=='minecraft:conduit_power']
 assert actor['Pos']==[349.5,63,-535.5] and len(conduit)==1 and conduit[0]['Duration']==174
 reg=M/'region'
 def typed(x,y,z):
    return batch.state(batch.Terrain(batch.read_chunk(reg,x>>4,z>>4)),x,y,z)
 expected={SOURCE:{'Name':'minecraft:water','Properties':{'level':'0'}},
   WINDOW:{'Name':'minecraft:glass'},CROSS:{'Name':'minecraft:air'},LOWER:{'Name':'minecraft:glass'},
   NEG:{'Name':'minecraft:prismarine_bricks'},RETREAT:{'Name':'minecraft:air'},
   (365,36,-535):{'Name':'minecraft:air'}}
 assert all(typed(*p)==s for p,s in expected.items())
 assert (WINDOW[0]>>4,CROSS[0]>>4)==(22,23)
 # This is a true pre-features continuation, not a fictional FULL-to-unallocated
 # boundary: the existing vanilla halo has separate partial generation statuses.
 north={f'22,{z}':batch.read_chunk(reg,22,z)['Status'] for z in range(-40,-45,-1)}
 south={f'22,{z}':batch.read_chunk(reg,22,z)['Status'] for z in range(-28,-23)}
 assert north['22,-40']=='minecraft:full' and north['22,-42']=='minecraft:carvers'
 assert south['22,-28']=='minecraft:full' and south['22,-26']=='minecraft:carvers'
 o=Regions(reg)
 assert o.biome(360,55,-640)=='minecraft:deep_cold_ocean' and o.block(360,55,-640)=='minecraft:water'
 assert o.biome(360,55,-433)=='minecraft:deep_cold_ocean' and o.block(360,55,-433)=='minecraft:water'
 return dict(actor_sha=ACTOR,source_world=str(M),saved_conduit_ticks=174,marks={str(p):v for p,v in expected.items()},
   cross_two_already_existing_full_chunks=[[22,-34],[23,-34]],
   boundary_forward={'x_chunk':22,'z_target':-42,'chain':north,'old_shore_sample':[360,55,-640]},
   boundary_matched_control={'x_chunk':22,'z_target':-26,'chain':south,'old_shore_sample':[360,55,-433]},
   caveat='positive/negative matching sites only; no new FULL writes and no natural fluid replication verified')
if __name__=='__main__':print(json.dumps(scan(),indent=2))
