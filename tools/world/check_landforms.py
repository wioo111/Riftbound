"""Validate the shipped #61 resource chains; these checks do not generate Minecraft chunks."""
from argparse import ArgumentParser
import json
from pathlib import Path
import shutil
import subprocess
import tempfile

# id: active stage, stock rarity, exact native placement sequence
R='minecraft:rarity_filter'
I='minecraft:in_square'
H='minecraft:heightmap'
Y='minecraft:height_range'
B='minecraft:biome'
CHAINS={
 'ancient_grove':('strongholds',20,(R,I,H,B)),
 'cave_cascade':('top_layer_modification',4,(R,)),
 'crystal_cavern':('underground_decoration',4,(R,Y,B)),
 'floating_rocks':('surface_structures',32,(R,I,H,B)),
 'fluorescent_forest':('vegetal_decoration',14,(R,I,H,B)),
 'glacier_cave':('underground_decoration',9,(R,I,Y,B)),
 'glacier_grotto':('top_layer_modification',9,(R,'riftstrata:glacier_inset',Y,B)),
 'hydrothermal_vents':('raw_generation',12,(R,I,H,B)),
 'obsidian_rift':('surface_structures',16,(R,I,H,B)),
 'underground_lake':('underground_decoration',6,(R,Y,B)),
}
Y_BANDS={'crystal_cavern':(-45,17),'glacier_cave':(-42,34),'glacier_grotto':(-42,34),'underground_lake':(-40,12)}

def verify(root):
 def get(kind,name):
    p=root/kind/(name+'.json')
    return json.loads(p.read_text(encoding='utf8'))
 for name,(stage,rarity,steps) in CHAINS.items():
    key='riftstrata:'+name
    cfg=get('worldgen/configured_feature',name)
    placed=get('worldgen/placed_feature',name)
    modifier=get('forge/biome_modifier',name)
    assert cfg=={'type':key,'config':{}},(name,cfg)
    assert placed['feature']==key,(name,placed)
    assert tuple(p['type'] for p in placed['placement'])==steps,(name,placed)
    assert placed['placement'][0]=={'type':R,'chance':rarity},(name,placed)
    if name=='cave_cascade':
        # The production biome modifier deliberately appends late with its own
        # pinned holder handoff; do not infer placement from Forge add_features.
        assert modifier=={'type':'riftstrata:cave_cascade_late','feature':key,'badlands_feature':'riftstrata:badlands_production_late','lost_village_feature':'riftstrata:lost_village_production_late'},modifier
    else:
        assert (modifier['type'],modifier['step'],modifier['features'])==('forge:add_features',stage,key),(name,modifier)
        assert isinstance(modifier['biomes'],(list,str)) and modifier['biomes'],(name,modifier)
    if name in Y_BANDS:
        h=next(p['height'] for p in placed['placement'] if p['type']==Y)
        assert (h['min_inclusive']['absolute'],h['max_inclusive']['absolute'])==Y_BANDS[name],(name,h)
    print(f'PASS {name}: {stage}, rarity 1/{rarity}, exact placement chain')
 print('PASS: 10 current data chains, including the two Glacier paths and late Cascade. No natural generation or lake geometry asserted.')

def geometry(repo, javac):
    executable=shutil.which(javac)
    if executable is None:raise RuntimeError(f'No Java 17 compiler found: {javac}')
    java=str(Path(executable).resolve().with_name('java'))
    folder=repo/'src/main/java/dev/riftstrata/world/landforms'
    sources=(folder/'UndergroundLakeMask.java',folder/'CrystalRoomShape.java',
             repo/'tools/tests/UndergroundLakeCheck.java',repo/'tools/world/CrystalRoomShapeTest.java')
    # These fixtures compile only the production masks and pure Java tests:
    # no Forge runtime, game process, save, or command placement.
    with tempfile.TemporaryDirectory(prefix='riftstrata-landforms-geometry-') as build:
        subprocess.run([executable,'-J-XX:-UsePerfData','-J-XX:ActiveProcessorCount=1','-J-Xmx160m',
                        '--release','17','-d',build,*(str(s) for s in sources)],check=True)
        for cls in ('UndergroundLakeCheck','CrystalRoomShapeTest'):
            subprocess.run([java,'-XX:-UsePerfData','-XX:ActiveProcessorCount=1','-Xmx160m','-cp',build,
                            'dev.riftstrata.world.landforms.'+cls],check=True)

if __name__=='__main__':
    p=ArgumentParser(description=__doc__)
    p.add_argument('--repo-root',type=Path,default=Path(__file__).resolve().parents[2])
    p.add_argument('--data-root',type=Path)
    p.add_argument('--geometry',action='store_true',help='also run the actual Java masks and geometry fixtures')
    p.add_argument('--javac',default='javac')
    args=p.parse_args()
    verify(args.data_root or args.repo_root/'src/main/resources/data/riftstrata')
    if args.geometry:geometry(args.repo_root,args.javac)
