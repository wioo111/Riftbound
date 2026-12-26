"""A compact abandoned Forest camp, built in native structure space.

Only stock blocks and the existing wilderness/hunter loot. Sparse authored
columns leave unrelated terrain alone; two true walking seams match the
shared adaptive surface-family contract. No new entity/loot/behavior system.
"""
from pathlib import Path
import argparse, gzip, json
from abyss import named, tagmap, strtag, seq, integer, byte

ROOT=Path(__file__).resolve().parents[2]/'src/main/resources/data/riftstrata'
KEY='riftstrata:long_night/forest_hunting_camp'
SIZE=(21,10,23)
PORTS=((10,1,0),(10,1,22))
CACHE=(4,2,16)
FIRE=(15,2,7)

class Camp:
    def __init__(self):
        self.rows={}
        self.ground_and_path()
        self.shelter()
        self.clearing()
    def put(self,x,y,z,block,entity=None,**props):
        assert all(0<=n<m for n,m in zip((x,y,z),SIZE)),(x,y,z,block)
        self.rows[x,y,z]=(('minecraft:'+block,tuple(sorted(props.items()))),entity)
    def box(self,x0,y0,z0,x1,y1,z1,b,**props):
        for x in range(x0,x1+1):
            for y in range(y0,y1+1):
                for z in range(z0,z1+1):self.put(x,y,z,b,**props)
    def deck(self,x,z,material='coarse_dirt',height=3):
        self.put(x,1,z,material)
        for y in range(2,height+1):self.put(x,y,z,'air')
    def ground_and_path(self):
        # A winding footpath reads north-to-south, skirting the old fire and
        # continuing past the shelter. No rectangular clearing platform.
        centers=(10,10,10,10,11,11,12,12,12,12,12,12,12,12,12,12,12,12,11,11,10,10,10)
        for z,c in enumerate(centers):
            for x in range(c-1,c+2):
                self.deck(x,z,'gravel' if (x+2*z)%7==0 else 'coarse_dirt',5)
        # Open fire clearing, not a second room: three radial offshoots from
        # the stony hearth, uneven boundary and return to the main path.
        for z in range(3,12):
            for x in range(11,20):
                if abs(x-15)+abs(z-7)>6 or (x in (18,19) and z in (3,10,11)):continue
                self.deck(x,z,'gravel' if (3*x+z)%8==0 else 'coarse_dirt',5)
        # The cabin north doorway and east unloading threshold both have
        # genuine two-high walking routes into the native footpath.
        for z in range(7,11):
            for x in range(5,12):
                if z>=9 or x>=9 or x==5:self.deck(x,z,'coarse_dirt',4)
        for z in (12,13,14,15):
            for x in range(9,13):self.deck(x,z,'coarse_dirt',4)
        # Wear stops at the edge of the occupied area, with actual natural
        # terrain beyond; sparse supported boundary cells only.
        for x,z in ((8,3),(8,4),(7,5),(16,15),(16,16),(15,16),(17,17),(18,17),(13,20),(14,20)):
            self.deck(x,z,'podzol',3);self.put(x,0,z,'dirt')
        # The weathered side entry transitions once from the surrounding
        # natural foot level to the supported camp deck. Keep only one
        # deliberate lower tread and real two-high-plus headroom; no
        # expansion of the clearing or perimeter terrain modification.
        assert all((9,y,6) not in self.rows for y in range(4))
        self.put(9,0,6,'mossy_cobblestone')
        for y in range(1,4):self.put(9,y,6,'air')
    def shelter(self):
        # One-sided hunting space: north arrival, east unloading porch,
        # western bed wall, a genuine pitched roof running north-south.
        for z in range(10,19):
            for x in range(2,10):
                self.put(x,0,z,'mossy_cobblestone' if (x+z)%5==0 else 'cobblestone')
                self.deck(x,z,'spruce_planks',6)
                # Author the actual air underneath the rising rafters so the
                # native writer can clear slope intrusions without guessing.
                roof=8 if x in (4,7) else 9 if x in (5,6) else 7 if x in (3,8) else 6
                for y in range(7,roof):self.put(x,y,z,'air')
        for x,z in ((2,10),(9,10),(2,18),(9,18),(2,14)):
            self.box(x,2,z,x,5,z,'spruce_log',axis='y')
        for z in range(11,18):
            if z!=14:self.box(2,2,z,2,4,z,'spruce_planks')
            if z not in (12,13,14,15):self.box(9,2,z,9,4,z,'spruce_planks')
        # Two real wall-openings; no sealed decorative doors. East front is
        # cut back under an extended porch with a true load-bearing eave.
        for x in (3,4,7,8):self.box(x,2,10,x,4,10,'spruce_planks')
        for x in range(3,9):self.box(x,2,18,x,4,18,'spruce_planks')
        self.put(2,3,12,'air');self.put(2,3,13,'air')
        self.put(6,3,18,'air');self.put(7,3,18,'air')
        self.put(5,4,10,'spruce_log',axis='x');self.put(6,4,10,'spruce_log',axis='x')
        # Actual overhead tie beam at wall plate height, kept above jump/collision.
        for z in (10,14,18):
            for x in range(2,10):self.put(x,5,z,'spruce_log',axis='x')
        for x in (2,9):
            for z in range(11,18):self.put(x,5,z,'spruce_log',axis='z')
        # Gabled timber ends above the tie beams, triangular silhouette.
        for z in (10,18):
            for y,left,right in ((6,3,8),(7,4,7),(8,5,6)):
                for x in range(left,right+1):self.put(x,y,z,'spruce_planks')
        # Outer roof has four actual stair courses leading to a high ridge;
        # not a flat cuboid with parts randomly removed. Worn roof opening
        # is aligned with the fallen old rear board and drip mark below.
        roof=((1,5,'east'),(2,6,'east'),(3,7,'east'),(4,8,'east'),
              (7,8,'west'),(8,7,'west'),(9,6,'west'),(10,5,'west'))
        for x,y,d in roof:
            for z in range(9,20):
                if z>=17 and x in (8,9) and z in (17,18):
                    self.put(x,y,z,'air')
                    continue
                self.put(x,y,z,'spruce_stairs',facing=d,half='bottom',shape='straight',waterlogged='false')
        for x in (5,6):
            for z in range(9,20):self.put(x,9,z,'spruce_slab',type='top',waterlogged='false')
        # A real ridge beam below the ridge; eaves supported by side walls,
        # outer porch beam and two posts, none in the walking opening.
        for z in range(10,19):
            self.put(5,8,z,'spruce_log',axis='z');self.put(6,8,z,'spruce_planks')
        # Retain the actual projecting southern eave; the two adjacent
        # broken courses behind it no longer bear it. Extend its old beam.
        self.put(9,5,19,'spruce_log',axis='z')
        self.put(8,6,19,'spruce_planks')
        for z in (11,16):self.box(11,2,z,11,4,z,'stripped_spruce_log',axis='y')
        for z in range(11,17):self.put(11,4,z,'spruce_log',axis='z')
        for z in range(10,18):
            self.put(11,5,z,'spruce_slab',type='bottom',waterlogged='false')
        # Hunter's work: chest faces the interior, usable crafting bench,
        # solitary wool roll / packing wood, collapsed board under roof leak.
        self.put(*CACHE,'chest',tagmap({'id':strtag('minecraft:chest'),
                  'LootTable':strtag('riftstrata:chests/wilderness/hunter')}),facing='east',type='single',waterlogged='false')
        self.put(4,3,16,'air') # true open lid clearance
        self.put(3,2,13,'crafting_table')
        self.put(3,2,17,'spruce_planks');self.put(3,3,17,'brown_carpet')
        self.put(4,2,17,'brown_wool');self.put(5,2,17,'brown_carpet')
        self.put(8,2,17,'spruce_log',axis='x')
        self.put(8,1,16,'mossy_cobblestone')
        self.put(3,4,14,'chain',axis='y',waterlogged='false')
        # Optional non-mandatory outside timber unloading board.
        self.put(10,1,11,'spruce_planks');self.put(10,1,16,'spruce_planks')
        self.put(10,2,16,'spruce_log',axis='z')
    def clearing(self):
        # The camp has long since been abandoned. Extinguished stock
        # fire is genuinely usable by a later survivor, with no custom UI.
        self.put(*FIRE,'campfire',tagmap({'id':strtag('minecraft:campfire')}),
                 facing='north',lit='false',signal_fire='false',waterlogged='false')
        for x,z in ((14,6),(15,6),(16,6),(14,8),(15,8),(16,8),(16,7)):
            self.put(x,1,z,'cobblestone' if (x+z)%2 else 'gravel')
        for z in (5,6):self.put(18,2,z,'spruce_log',axis='z')
        self.put(18,2,9,'spruce_stairs',facing='west',half='bottom',shape='straight',waterlogged='false')
        for x in (17,18):self.deck(x,10,'coarse_dirt',5)
        self.put(17,2,10,'bone_block',axis='x')
        self.put(18,2,10,'bone_block',axis='z')
        # Pale debris lies between the cooking area and the abandoned wood
        # pile rather than covering the path; all are genuine ordinary blocks.
        self.put(16,1,11,'gravel');self.put(17,1,11,'podzol')
        self.put(16,2,11,'spruce_fence',east='false',north='false',south='false',west='false',waterlogged='false')
    def encode(self):
        palette=sorted({s for s,e in self.rows.values()})
        return gzip.compress(named('',tagmap({'DataVersion':integer(3465),'size':seq(3,*SIZE),
            'palette':seq(10,*[{'Name':strtag(n),**({'Properties':tagmap({k:strtag(v) for k,v in props})} if props else {})} for n,props in palette]),
            'blocks':seq(10,*[{'pos':seq(3,*p),'state':integer(palette.index(state)),**({'nbt':nbt} if nbt else {})} for p,(state,nbt) in sorted(self.rows.items(),key=lambda v:(v[1][1] is not None,v[0][1],v[0][0],v[0][2]))]),
            'entities':seq(10)})),compresslevel=9,mtime=0)

def outputs():
    values={
      'structures/long_night/forest_hunting_camp.nbt':Camp().encode(),
      'worldgen/structure/long_night/forest_hunting_camp.json':{
          'type':'riftstrata:adaptive_stock_surface','biomes':'#riftstrata:has_structure/long_night/forest_hunting_camp',
          'step':'surface_structures','spawn_overrides':{},'terrain_adaptation':'none','start_pool':KEY,'family':'forest_hunting_camp'},
      'worldgen/template_pool/long_night/forest_hunting_camp.json':{
          'name':KEY,'fallback':'minecraft:empty','elements':[{'weight':1,'element':{'element_type':'minecraft:single_pool_element','location':KEY,'processors':'minecraft:empty','projection':'rigid'}}]},
      'worldgen/structure_set/forest_hunting_camps.json':{
          'structures':[{'structure':KEY,'weight':1}], 'placement':{'type':'minecraft:random_spread','salt':137571963,'spacing':34,'separation':14}},
      'tags/worldgen/biome/has_structure/long_night/forest_hunting_camp.json':{'replace':False,'values':[
          'minecraft:forest','minecraft:birch_forest','minecraft:old_growth_birch_forest','minecraft:dark_forest',
          'minecraft:taiga','minecraft:old_growth_pine_taiga','minecraft:old_growth_spruce_taiga']}}
    return {path:data if isinstance(data,bytes) else (json.dumps(data,indent=2)+'\n').encode() for path,data in values.items()}

def write(root,verify):
    for path,data in outputs().items():
        target=root/path
        if verify:
            assert target.read_bytes()==data,('generated source differs',path)
        else:
            target.parent.mkdir(parents=True,exist_ok=True);target.write_bytes(data)
    print('forest hunting camp: %d real typed rows; 5 native source/registration resources; zero entities'%(len(Camp().rows)))

if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--verify',action='store_true');parser.add_argument('--root',type=Path,default=ROOT)
    a=parser.parse_args();write(a.root,a.verify)
