"""Author one optional giant mine switchyard room; never touch legacy dungeon files."""
from argparse import ArgumentParser
import gzip
import io
import generate_ancient as n

ID='structures/ancient/expansion_mine_switchyard_0.nbt'
SIZE=(15,9,23)
ENTRY=10
DIVIDER=10
GATE=(10,1,DIVIDER)

def build():
    a=n.Build(SIZE)
    a.room((0,0,0),(14,8,22))
    a.box((ENTRY-1,1,0),(ENTRY+1,3,0),'air')
    # The support wall parks the direct ore aisle behind a vanilla iron grate.
    # A deliberately wide, fully supported west walk is open in both directions.
    a.box((3,1,DIVIDER),(13,7,DIVIDER),'polished_deepslate')
    for y,half in ((1,'lower'),(2,'upper')):
        a.put(10,y,DIVIDER,'iron_door',{'facing':'north','half':half,
             'hinge':'left','open':'false','powered':'false'})
    for z in (DIVIDER-1,DIVIDER+1):
        a.put(10,1,z,'lever',{'face':'floor','facing':'north' if z<DIVIDER else 'south','powered':'false'})
    # Elevate ceiling and install ribs over the two work areas, never in the dry foot path.
    for z in (3,7,14,18,21):
        for x in (3,12):
            a.box((x,1,z),(x,6,z),'stripped_dark_oak_log')
        a.box((3,6,z),(12,6,z),'dark_oak_planks')
    # Use immediately legible
    # vanilla walking markers, low lights and no special key.
    for z in range(0,22):
        a.put(10,0,z,'yellow_wool')
        a.put(2,0,z,'white_wool')
    for x in range(2,11):
        a.put(x,0,5,'white_wool')
        a.put(x,0,15,'white_wool')
    for z in (2,5,9,11,15,19):
        a.put(1,3,z,'wall_torch',{'facing':'east'})
        a.put(13,3,z,'wall_torch',{'facing':'west'})
    for x,z in ((8,1),(11,8),(8,12),(11,19),(1,6),(1,14)):
        a.put(x,2,z,'lantern',{'hanging':'true','waterlogged':'false'})
        a.put(x,3,z,'deepslate_bricks')
    a.sign(8,1,2,['Mine / 矿井','Yellow: gate','White: footpath','白色步道'], "0")
    a.sign(9,1,8,['Lever / 拉杆','Open ore gate','White: free path','白色可绕行'], "0")
    a.sign(9,1,12,['Lever / 拉杆','Use if closed','White: return','白色可返回'], "8")
    a.sign(2,1,7,['Walk / 步道','Always open','Follow white','沿白色，始终可走'], "0")
    a.sign(2,1,13,['Return / 返回','Follow white','To cave mouth','白色通往洞口'], "8")
    a.put(10,1,21,'barrel',{'facing':'up','open':'false'},
          {'id':n.T('minecraft:barrel'),'LootTable':n.T('minecraft:chests/abandoned_mineshaft')})
    return a

def main():
    p=ArgumentParser(description=__doc__);p.add_argument('--write',action='store_true');o=p.parse_args()
    data=io.BytesIO()
    with gzip.GzipFile(fileobj=data,mode='wb',mtime=0) as f:
        f.write(b'\x0a\x00\x00'+n.value(10,build().to_data()))
    q=n.ROOT/ID; expected=data.getvalue()
    if not q.is_file() or q.read_bytes()!=expected:
        if not o.write:p.error('regenerate '+ID)
        n.write(ID,expected)
    print('mine switchyard owned=1')
if __name__=='__main__': main()
