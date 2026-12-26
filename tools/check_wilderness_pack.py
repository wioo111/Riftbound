"""Read the shipped structure data, not a regenerated template or source-only fixture."""
import argparse
import gzip
import hashlib
import json
from pathlib import Path
from zipfile import ZipFile
import wild_dungeon_loot as loot
import wild_dungeon_residents as residents
import wild_hunter_props as hunter
import generate_wild_badlands as authored

def coords(values):
    return tuple(int.from_bytes(v,"big",signed=True) for v in values)

def preview_layout(blob):
    root = loot.parse_spans(gzip.decompress(blob))
    pal = [(x["Name"][1], x.get("Properties",(0,{}))[1]) for x in root["palette"][1]]
    return root, {coords(b["pos"][1]):pal[int.from_bytes(b["state"][1],"big")] for b in root["blocks"][1]}

def check(jar):
    with ZipFile(jar) as z:
        assert z.testzip() is None
        names = set(z.namelist())
        assert not any("Observer" in name or "/privateqa/" in name for name in names)
        main = "data/riftstrata/"
        official="wild_badlands/settlement"
        published={"":"6fdb50c6f69f3b6aa627d687baf674042e7923080ef1b7ac1f53508a8e08659e",
                   "_a":"c25dd0cbc2aff69e5b3619f66e2e939bbd024d3388253ee4e882954f4d768778",
                   "_b":"23872658ddeac1eab5f93fd792451abc7d7a625308d36c56960dffe260291f15"}
        source_root=Path(__file__).resolve().parents[1]/"src/main/resources/data/riftstrata"
        for suffix,pin in published.items():
            rel="structures/"+official+suffix+".nbt"
            raw=(source_root/rel).read_bytes();assert hashlib.sha256(raw).hexdigest()==pin
            current=z.read(main+rel);assert gzip.decompress(current)==gzip.decompress(raw)
            doc,_=preview_layout(current);assert coords(doc["size"][1])==(43,18,35)
        original_pool=json.loads(z.read(main+"worldgen/template_pool/"+official+".json"))
        assert {r["element"]["location"]for r in original_pool["elements"]}=={"riftstrata:"+official+"_a","riftstrata:"+official+"_b"}
        id = "wild_badlands/settlement_compact"
        pool = json.loads(z.read(main+"worldgen/template_pool/"+id+".json"))
        assert {row["element"]["location"] for row in pool["elements"]} == {f"riftstrata:{id}_a", f"riftstrata:{id}_b"}
        assert {row["element"]["location"]:row["element"]["processors"] for row in pool["elements"]} == {
            f"riftstrata:{id}_a":hunter.PROC, f"riftstrata:{id}_b":"minecraft:empty"}
        # The pool references a processor LIST registry entry, not a processor TYPE.
        path=main+"worldgen/processor_list/"+hunter.PROC.split(":",1)[1]+".json"
        assert path in names
        assert json.loads(z.read(path))=={"processors":[{"processor_type":"riftstrata:long_night_frame_anchor"}]}
        structure=json.loads(z.read(main+"worldgen/structure/wild_badlands_settlement.json"))
        assert structure["type"]=="riftstrata:badlands_production_town" and structure["terrain_adaptation"]=="none"
        assert not any(k in structure for k in ("start_pool","size","max_distance_from_center","project_start_to_heightmap"))
        base=main+"badlands_production/"
        source=json.loads(z.read(base+"source-manifest.json"))
        source_dir=Path(__file__).resolve().parents[1]/"src/main/resources/data/riftstrata/badlands_production"
        assert len(source["partsSHA"])==source["parts"]==127 and source["sourceSolids"]==2361494 and len(source["productionOverlay"])==4
        assert z.read(base+"parts.tsv")== (source_dir/"parts.tsv").read_bytes()
        assert z.read(base+"palette.txt")== (source_dir/"palette.txt").read_bytes()
        assert z.read(base+"integration.json")== (source_dir/"integration.json").read_bytes()
        for path,pin in source["partsSHA"].items():
            b=z.read(base+path)
            assert hashlib.sha256(b).hexdigest()==pin and gzip.decompress(b)==gzip.decompress((source_dir/path).read_bytes())
        assert hashlib.sha256(gzip.decompress(z.read(base+"column-mask.bin.gz"))).hexdigest()==source["columnMaskSHA"]
        for n in ("BadlandsProductionTown","BadlandsProductionPiece","BadlandsProductionAtmosphere","BadlandsProductionLateFeature"):
            assert "dev/riftstrata/world/badlands/"+n+".class" in names
        local=structure["spawn_overrides"]["monster"]
        assert local["bounding_box"]=="piece"
        assert local["spawns"]==[{"type":id,"weight":weight,"minCount":lo,"maxCount":hi}
             for id,weight,lo,hi in authored.RESIDENT_SPAWNS]
        assert sum(r["weight"] for r in local["spawns"] if r["type"].startswith("riftstrata:"))==74
        for name in authored.TABLES:
            table=json.loads(z.read(main+f"loot_tables/chests/wild_badlands/{name}.json"))
            assert table["pools"][0]["rolls"]==1 and len(table["pools"][0]["entries"])==1
            assert table["pools"][0]["entries"][0]["type"]=="minecraft:item"
        valid = []
        for suffix, wanted in zip(("_a","_b"), residents.VILLAGES):
            path = main+"structures/"+id+suffix+".nbt"
            root, layout = preview_layout(z.read(path))
            assert coords(root["size"][1]) == authored.SIZE
            assert len(layout)>10000 and len(wanted)==11
            assert [layout[34,50-zz,zz][0] for zz in range(45,51)] == ["minecraft:red_sandstone_stairs"]*5+["minecraft:red_sandstone"]
            assert all(layout[34,50-zz+dy,zz][0] in residents.AIR for zz in range(45,51) for dy in (1,2,3))
            assert all(layout[55,yy,zz][0]=="minecraft:red_sandstone_stairs" and layout[55,yy,zz][1]["facing"][1]=="north" for zz,yy in ((15,7),(14,8),(13,9),(12,10)))
            assert all(layout[9,yy,zz][0]=="minecraft:red_sandstone_stairs" and layout[9,yy,zz][1]["facing"][1]=="north" for zz,yy in ((42,6),(43,5),(44,4),(45,3),(46,2),(47,1)))
            assert all(layout[xx,yy,45][0]=="minecraft:red_sandstone_stairs" for xx,yy in ((12,1),(13,2),(14,3),(15,4),(16,5),(17,6)))
            for x in (*range(0,6),*range(37,43)):
                y = min(x,42-x)
                for zz in range(17,20):
                    block, properties = layout[x,y,zz]
                    if y:
                        assert block == "minecraft:red_sandstone_stairs", (path,x,y,zz,block)
                        assert properties["facing"][1] == ("east" if x < 10 else "west")
                    else:
                        assert block != "minecraft:air"
                    for dy in (1,2,3):
                        assert layout.get((x,y+dy,zz),("minecraft:air",{}))[0] in residents.AIR
            for yy in (7,8):
                for zz in (9,10,11):
                    assert layout[7,yy,zz][0] in residents.AIR,(path,7,yy,zz)
            assert layout[5,7,10][0] == "minecraft:dark_oak_planks"
            for zz in range(3,16):
                assert layout[28,6,zz][0] == "minecraft:dark_oak_planks"
            for yy in (7,8):
                for zz in range(3,19):
                    assert layout[28,yy,zz][0] in residents.AIR,(path,28,yy,zz)
            assert layout[29,7,13][0] == "minecraft:lantern"
            for yy in (7,8):
                for zz in (13,14,15):
                    assert layout[6,yy,zz][0] in residents.AIR,(path,6,yy,zz)
            # Omissions are not air: high natural terrain used to fill the
            # ladder head. Require authored air in all specific bypass cells.
            for x, zpos in ((6,6),(7,8)):
                for y in (13,14):
                    assert layout[x,y,zpos][0] in residents.AIR, (path,x,y,zpos)
            for x in range(14,18):
                for y in (7,8,9):
                    assert layout[x,y,28][0] in residents.AIR, (path,x,y,28)
            for x,zpos in [(28,zpos) for zpos in range(20,32)]+[(x,31) for x in range(29,38)]:
                assert layout[x,6,zpos][0] == "minecraft:dark_oak_planks"
                assert layout[x,7,zpos][0] in residents.AIR
                assert layout[x,8,zpos][0] in residents.AIR
            hunter.split_actors(root,wanted,suffix=="_a")
            if suffix=="_a":hunter.geometry(root)
            else:
                # The new one-shot resident has a genuine 3x3 dry approach.
                for x in range(13,16):
                    for zz in range(21,24):
                        floor = layout[x,6,zz][0]
                        assert floor in {"minecraft:coarse_dirt","minecraft:red_sandstone"}, (path,x,zz,floor)
                        for yy in (7,8,9):
                            assert layout[x,yy,zz][0] in residents.AIR, (path,x,yy,zz)
            cache_tables = {b.get("LootTable",(0,""))[1] for b in loot.barrels(gzip.decompress(z.read(path)))}
            assert {f"riftstrata:chests/wilderness/{name}" for name in ("chapel","grave","hunter","tower")} <= cache_tables
            valid.append(path)
        for piece in loot.CACHES:
            assert main+f"loot_tables/chests/wilderness/{piece.key}.json" in names
        actual_sounds = json.loads(z.read("assets/riftstrata/sounds.json"))
        for s in [k for k in actual_sounds if k.startswith("wild.")]+["wild_cache_latch"]:
            row=actual_sounds[s]
            # Forge 1.20.1 accepts both string and explicit attenuation file entries.
            for entry in row["sounds"]:
                if isinstance(entry,dict):
                    assert entry.get("type","file")=="file"
                    name=entry["name"]
                else:name=entry
                assert isinstance(name,str) and name.startswith("riftstrata:")
                assert "assets/riftstrata/sounds/"+name.split(":",1)[1]+".ogg" in names
            for lang in ("zh_cn","en_us"):
                assert row["subtitle"] in json.loads(z.read(f"assets/riftstrata/lang/{lang}.json"))
        for n in ("wind","bell","chain","creak","drip","step","latch","stone"):
            assert actual_sounds["badlands."+n]["sounds"]==["riftstrata:badlands/"+n]
            source_audio=Path(__file__).resolve().parents[1]/"art/world/badlands/devresources/assets/badlands_test/sounds"/(n+".ogg")
            assert z.read("assets/riftstrata/sounds/badlands/"+n+".ogg")==source_audio.read_bytes()
        print(f"PASS package: full current 127-piece production source and {len(valid)} legacy preserved settlement variants with both ramps, exact twenty-two authored resident records and local native spawn overrides, two ordinary hunter display remnants, 12 wilderness caches, bilingual sound assets")

if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("jar",type=Path)
    check(parser.parse_args().jar)

