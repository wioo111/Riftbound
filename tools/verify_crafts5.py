"""Read-only regression audit of the #285 generated resource closure."""
import hashlib
import json
import pathlib
import runpy
import struct
import zlib

ROOT=pathlib.Path(__file__).absolute().parents[1]
R=ROOT/"src/main/resources"
A=R/"assets/riftstrata"
D=R/"data/riftstrata"
expected={"blood_moon_sensor":(6,1),"anomaly_detector":(7,1),"starlight_lamp":(5,2),
          "spirit_bell":(4,1),"rift_sensor":(6,1),"miner_beacon_lamp":(6,4)}
get=lambda p:json.loads(p.read_text(encoding="utf-8"))
lang=[get(ROOT/"art/crafts5"/p) for p in ("en_us.json","zh_cn.json")]
assert set(lang[0])==set(lang[1]) and len(lang[0])==12
assert all(all(v.strip() for v in l.values()) for l in lang)
for k,(slots,count) in expected.items():
    recipe=get(D/"recipes"/(k+".json"))
    assert recipe["type"]=="minecraft:crafting_shapeless"
    assert len(recipe["ingredients"])==slots and recipe["result"]=={"item":"riftstrata:"+k,"count":count}
    assert get(D/"advancements/crafts5"/(k+".json"))["rewards"]["recipes"]==["riftstrata:"+k]
    assert get(D/"loot_tables/blocks"/(k+".json"))["pools"][0]["entries"][0]["name"]=="riftstrata:"+k
    assert (A/"models/item"/(k+".json")).is_file()
    for row in get(A/"blockstates"/(k+".json"))["variants"].values():
        model=get(A/"models"/(row["model"].split(":")[1]+".json"))
        for name in set(model["textures"].values()):
            raw=(A/"textures"/(name.split(":")[1]+".png")).read_bytes()
            assert raw.startswith(b"\x89PNG\r\n\x1a\n")
            assert struct.unpack(">2I",raw[16:24])==(16,16)
            i=8
            while i<len(raw):
                n=int.from_bytes(raw[i:i+4],"big")
                assert zlib.crc32(raw[i+4:i+8+n])==int.from_bytes(raw[i+8+n:i+12+n],"big")
                i+=12+n
    for l in lang: assert "block.riftstrata."+k in l and "tooltip.riftstrata."+k in l
assert len(get(A/"blockstates/starlight_lamp.json")["variants"])==16
assert sorted(get(A/"blockstates/miner_beacon_lamp.json")["variants"])==["hanging=false","hanging=true"]
print("CRAFTS5_STATIC_PASS 6 recipes, exact slot counts/outputs, unlocked drops, all PNGs/models, 16 levels, 12 bilingual keys")
