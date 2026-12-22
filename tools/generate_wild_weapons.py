"""Issue #258: regenerate original vanilla-scale item art and projectile resources."""
import argparse
import json
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/riftstrata"
DATA = ROOT / "src/main/resources/data"
ART = ROOT / "art/wild_weapons"

# Deliberate per-item palettes. K is a midnight outline, # is the body, + is a light edge,
# X is a contrasting landmark, and o is the muted handle/string/glass.
MODELS = {
 "nightwatch_crossbow": ("252233 494053 978083 e2bf7b 695561", [
   ".............KK.", "..........KK.K+K", ".....KKKKK#++K#K", "...KK#++X#####K.", "..K+##K##oooK...", "..K##K#oK.oK....", "...KK#oK.oK.....", "....K+K.oK......", "...K##oK........", "..K#oXK.........", ".K#ooK..........", "K#ooK...........", "KooK............", ".KK............."]),
 "gravedigger_shovel": ("2c252b 655a62 c8b6ae 9bcbc0 6a4947", [
   "..........KKKK..", ".........K+++KK.", "........K++##+#K", ".......K++###++K", ".......K+##X#++K", "........K####+K.", ".........KKK+K..", "........KoKKK...", ".......KooK.....", "......KooK......", ".....KooK.......", "....KooK........", "...KooK.........", "..KooK..........", ".KooK...........", "..KK............"]),
 "funeral_bell_axe": ("292128 6e5261 b48697 d5b284 625044", [
   "..........KKK...", ".........K+++K..", "........K++##+K.", "......KK##X###K.", ".....K+###X##K..", "....K####+##K...", "....KKKKK+KK....", ".......KXK......", "......KooK......", ".....KooK.......", "....KooK........", "...KooK.........", "..KooK..........", ".KooK...........", "..KK............"]),
 "pale_hunter_bow": ("222333 544b72 c9c8ed 9bbad9 756c8e", [
   "..........KKK...", ".........K++oK..", "........K+X##oK.", ".......K+#K..oK.", "......K+#K...oK.", ".....K+#K...oK..", "....K+#K....oK..", "...K+XK....oK...", "..K+#K....oK....", ".K+#K....oK.....", ".K##K...oK......", "K##K...oK.......", "K#XK..oK........", ".K+K.oK.........", "..KKoK..........", "...KK..........."]),
 "nameless_dagger": ("242232 51445e a6a0b0 90c5ba 5d484a", [
   "...........K....", "..........K+K...", ".........K++K...", "........K++#K...", ".......K++#K....", "......K++#K.....", ".....K++#K......", "....K++#K.......", "...KXXXXK.......", "....KoKK........", "...KooK.........", "..KooK..........", ".KooK...........", "..KK............"]),
 "deep_well_staff": ("262232 4b3e63 a99dd8 8cdae0 676089", [
   "..........KKKK..", ".........K+XX+K.", "........K+X##X+K", "........KX#..#XK", ".......K+X##XXK.", "......KKK+XXKK..", "......KoKKKK....", ".....KooK.......", "....Ko+K........", "...KooK.........", "..Ko+K..........", "..KoK...........", ".KoK............", ".KK............."]),
 "ash_oath_sword": ("301e2a 693d48 a86765 f5ad77 7b544c", [
   "..............K.", ".............K+K", "............K++K", "...........K+X#K", "..........K+X#K.", ".........K+##K..", "........K+X#K...", ".......K+##K....", "......K+##K.....", ".....K+##K......", "...KK#XXK.......", "...KX#K.........", "....KooK........", "...KooK.........", "..KooK..........", "...KK..........."]),
 "silverlight_arrow": ("2b2637 706581 d5c7df ceeff0 695353", [
   "............KKK.", "...........K++K.", "..........K+XK..", ".........KXXK...", "........KoKK....", ".......KoK......", "......KoK.......", ".....KoK........", "....KoK.........", "...KoK..........", "..K+#K..........", ".K+##K..........", ".K#+K...........", "K++K............", ".KK............."]),
 "armor_piercing_arrow": ("28222a 66545a bbad9f b57755 5f4445", [
   "............KKKK", "...........K+#K.", "..........K+XK..", ".........K+##K..", "........K++KK...", ".......KoKK.....", "......KoK.......", ".....KoK........", "....KoK.........", "...KoK..........", "..KX#K..........", ".KX##K..........", ".K##K...........", "K##K............", ".KK............."]),
 "ringing_arrow": ("2c2332 865d52 ca9881 f8dc91 6a4956", [
   "...........KKK..", "..........K+X+K.", ".........K+X#X+K", ".........K###XK.", "........KoKKKK..", ".......KoK......", "......KoK.......", ".....KoK........", "....KoK.........", "...KoK..........", "..K+XK..........", ".K+X#K..........", ".K#+K...........", "K++K............", ".KK............."]),
 "holy_salt_bottle": ("272736 695e88 b1a8be ece3d1 7b5863", [
   ".......KKK......", "......KooK......", "......KooK......", "......K+oK......", ".....K+..KK.....", "....K+.....K....", "...K+...+...K...", "...K+...#..#K...", "...K#X#X####K...", "...KXXXX#X##K...", "...KXXX#####K...", "....K######K....", ".....KKKKKK....."]),
 "corrosion_bottle": ("29242a 546047 a7b975 c4db89 725453", [
   "........KKKK....", ".......KoooK....", ".......KoooK....", "......K+oK......", "......K+oK......", ".....K+.++K.....", "....K+..#++K....", "...K+.....##K...", "...K+.#..#X#K...", "...K#X##X###K...", "...K#X#X##K.....", "....K##KKK......", ".....KK........."]),
}
COPY = {
 "nightwatch_crossbow": ("守夜人", "Nightwatch", "伏击尚未警觉的敌人。", "Ambush an unaware foe.", "首击最多额外造成3点伤害。多重射击共用一次伏击，冷却3秒。", "An opener adds up to 3 damage. Multishot shares one opener; 3 s cooldown."),
 "gravedigger_shovel": ("掘墓者", "Gravedigger", "重击亡灵，将它们掀退。", "Strike harder and knock back the undead.", "对亡灵最多额外造成2点伤害；仍可挖掘和铺路。", "Up to 2 extra damage to undead. Still digs and makes paths."),
 "funeral_bell_axe": ("送葬钟", "Funeral Bell", "蓄满再斩，震开近处敌人。", "Land a fully charged strike to knock back nearby foes.", "钟声会惊动附近敌人。震荡范围2.7格，冷却3.5秒。", "The bell alerts nearby foes. Pulse radius: 2.7 blocks. Cooldown: 3.5 s."),
 "pale_hunter_bow": ("苍白猎弓", "Pale Hunter", "射中弱点，留下短暂轮廓。", "Hit a weak point to outline the target.", "命中普通敌人的上身会显形3.25秒。大型首领不共用此判定。", "Upper-body hits outline ordinary foes for 3.25 s. Major bosses are exempt."),
 "nameless_dagger": ("无名者", "Nameless", "绕到背后下手，伤害更高。", "Strike from behind for bonus damage.", "背击最多额外造成2点伤害。盾牌仍可招架。", "Backstabs add up to 2 damage. Shields can still block."),
 "deep_well_staff": ("深井", "Deep Well", "右键牵引前方的小型敌人。", "Use to draw small foes toward you.", "牵引前方7格内至多4名敌人。冷却4秒，不穿墙。", "Pulls up to four small foes ahead within 7 blocks, never through walls. Cooldown: 4 s."),
 "ash_oath_sword": ("灰烬之誓", "Ash Oath", "生命垂危时，剑刃更锋利。", "The blade bites deeper at low health.", "生命不高于上限的30%时，最多额外造成2点伤害。", "At 30% health or less, strikes add up to 2 damage."),
 "silverlight_arrow": ("银辉箭", "Silverlight Arrow", "箭尖的银辉会灼伤灵体。", "Silver light sears spirits.", "对灵体最多额外造成3点伤害。不受无限附魔影响。", "Adds up to 3 damage to spirits. Infinity does not preserve these arrows."),
 "armor_piercing_arrow": ("穿甲箭", "Armor-Piercing Arrow", "在护甲上撕开一道缺口。", "Recovers part of the damage armor would stop.", "抵消部分护甲减伤，上限受箭伤限制。不额外穿盾。", "Recovers up to a quarter of armor mitigation, capped by shot damage. No extra shield bypass."),
 "ringing_arrow": ("鸣响箭", "Ringing Arrow", "落处响铃，引开附近敌人。", "A bell rings on impact, drawing nearby foes.", "每支箭只在首次击中时响铃，声源在落点。", "Rings once per shot. The impact point is the sound source."),
 "holy_salt_bottle": ("圣盐瓶", "Holy Salt Bottle", "投向灵体，将它们震散。", "Throw to scatter nearby spirits.", "影响2.5格内未被方块遮住的敌对灵体，并使其减速。", "Pushes and slows hostile spirits within 2.5 blocks. Solid cover blocks the splash."),
 "corrosion_bottle": ("腐蚀瓶", "Corrosion Bottle", "投碎后，暂时削弱敌甲。", "Throw to weaken enemy armor briefly.", "影响2.5格内的敌人，护甲降低20%，持续5秒。不叠加。", "Reduces enemy armor by 20% for 5 s within 2.5 blocks. Does not stack."),
}

def emit(path, body):
    if isinstance(body, dict):
        body = (json.dumps(body, indent=2, ensure_ascii=False) + "\n").encode()
    if path.exists() and path.read_bytes() == body:
        return
    if CHECK:
        raise ValueError(f"Outdated or missing: {path.relative_to(ROOT)}")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(body)

def pixels(palette, rows, size=16, y_offset=0):
    rgba = {k: bytes.fromhex(c + "ff") for k, c in zip("K#+Xo", palette.split())}
    rgba["."] = bytes(4)
    img = bytearray(size * size * 4)
    for y, row in enumerate(rows):
        assert len(row) <= size
        for x, token in enumerate(row):
            i = (size * (y + y_offset) + x) * 4
            img[i:i+4] = rgba[token]
    return img

def png(size, img):
    def chunk(name, body):
        payload = name + body
        return struct.pack(">I", len(body)) + payload + struct.pack(">I", zlib.crc32(payload))
    scan = b"".join(b"\0" + img[y*size*4:(y+1)*size*4] for y in range(size))
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", size, size, 8, 6, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(scan, 9)) + chunk(b"IEND", b""))

def model(item, texture, parent, overrides=()):
    body = {"parent": parent, "textures": {"layer0": f"riftstrata:item/{texture}"}}
    if overrides:
        body["overrides"] = [{"predicate": cond, "model": f"riftstrata:item/{target}"} for cond, target in overrides]
    if item == "nightwatch_crossbow" or item.startswith("nightwatch_crossbow_"):
        body["display"] = {
            "thirdperson_righthand": {"rotation": [-90, 0, -60], "translation": [2, .1, -3], "scale": [.9, .9, .9]},
            "thirdperson_lefthand": {"rotation": [-90, 0, 30], "translation": [2, .1, -3], "scale": [.9, .9, .9]},
            "firstperson_righthand": {"rotation": [-90, 0, -55], "translation": [1.13, 3.2, 1.13], "scale": [.72, .72, .72]},
            "firstperson_lefthand": {"rotation": [-90, 0, 35], "translation": [1.13, 3.2, 1.13], "scale": [.72, .72, .72]},
        }
    if item == "pale_hunter_bow" or item.startswith("pale_hunter_bow_"):
        body["display"] = {
            "thirdperson_righthand": {"rotation": [-80, 260, -40], "translation": [-1, -2, 2.5], "scale": [.9, .9, .9]},
            "thirdperson_lefthand": {"rotation": [-80, -280, 40], "translation": [-1, -2, 2.5], "scale": [.9, .9, .9]},
            "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13], "scale": [.68, .68, .68]},
            "firstperson_lefthand": {"rotation": [0, 90, -25], "translation": [1.13, 3.2, 1.13], "scale": [.68, .68, .68]},
        }
    emit(ASSETS / "models/item" / (item + ".json"), body)

def update():
    drawer = {
        "nightwatch_crossbow": [({"pulling": 1}, "_pull_0"), ({"pulling": 1, "pull": .58}, "_pull_1"),
            ({"pulling": 1, "pull": 1.0}, "_pull_2"), ({"charged": 1}, "_loaded"), ({"charged": 1, "firework": 1}, "_rocket")],
        "pale_hunter_bow": [({"pulling": 1}, "_pull_0"), ({"pulling": 1, "pull": .65}, "_pull_1"), ({"pulling": 1, "pull": .9}, "_pull_2")],
    }
    for item, (palette, rows) in MODELS.items():
        parent = "item/generated" if item.endswith(("_arrow", "_bottle")) or item in drawer else "item/handheld"
        changes = [(cond, item + suffix) for cond, suffix in drawer.get(item, [])]
        emit(ASSETS / "textures/item" / (item + ".png"), png(16, pixels(palette, rows)))
        model(item, item, parent, changes)
        for number, (_, variant) in enumerate(changes):
            picture = pixels(palette, rows)
            # Draw string/bolt state over the base sprite, with their shared pivot and changing stock attachment.
            if item == "nightwatch_crossbow":
                coords = [(12,4),(11,5),(10,6),(9,7),(8,8),(7,9)]
                coords += [(10-number//2,1),(9-number//2,2),(8-number//2,3)]
            else:
                coords = [(11,2),(11-number,3),(10-number,4),(9-number,5),(8-number,6),
                          (7-number,7),(6-number,8),(5-number,9),(4,10),(4,11),(4,12),(4,13)]
            for x, y in coords:
                i = (16*y+x) * 4
                picture[i:i+4] = bytes.fromhex(palette.split()[1 if number < 2 else 2] + "ff")
            if number >= 2 or item == "pale_hunter_bow":
                for x in range(5, 14):
                    y = 15 - x
                    i = (16*y+x)*4
                    colored = "dd855d" if variant.endswith("_rocket") else palette.split()[3]
                    picture[i:i+4] = bytes.fromhex(colored + "ff")
            emit(ASSETS / "textures/item" / (variant + ".png"), png(16, picture))
            model(variant, variant, parent)
        if item.endswith("_arrow"):
            # Vanilla ArrowRenderer UV: four shaft faces share the top strip; the end cap uses v=5..10.
            flight = ["KKKK........KKK..","K++ooooooo+XX#K..","K++ooooooo+XX#K..",
                      "KKKK........KKK..",".................",".....KKK.........",".....K+K.........",
                      ".....K+K.........",".....KKK........."]
            emit(ASSETS / "textures/entity/wildweapons" / (item + ".png"), png(32, pixels(palette, flight, 32)))
    for lang, n in (("zh_cn", 0), ("en_us", 1)):
        out = {}
        for item, words in COPY.items():
            key = "item.riftstrata." + item
            out.update({key: words[n], key + ".hint": words[n+2], key + ".detail": words[n+4]})
        out["item.riftstrata.deep_well_staff.limit"] = ("消耗魔力：%s" if n == 0 else "Mana: %s")
        out["effect.riftstrata.armor_corrosion"] = ("蚀甲" if n == 0 else "Corroded Armor")
        out["entity.riftstrata.wild_arrow"] = ("荒野箭矢" if n == 0 else "Wild Arrow")
        out["entity.riftstrata.wild_bottle"] = ("荒野投瓶" if n == 0 else "Wild Bottle")
        emit(ART / f"{lang}.json", out)
    arrows = [f"riftstrata:{item}" for item in MODELS if item.endswith("_arrow")]
    emit(DATA / "minecraft/tags/items/arrows.json", {"replace": False, "values": arrows})
    emit(DATA / "riftstrata/tags/entity_types/wild_spirits.json", {"replace": False, "values": [
        "minecraft:vex", "minecraft:phantom", {"id": "riftstrata:red_clad_ghost", "required": False}
    ]})
    awareness = ("silent_miner", "bell_keeper", "iron_mask_prisoner", "ash_feather_hunter", "acid_beetle",
                 "stele_bearer", "lampless_watchman", "bone_stitcher", "red_clad_ghost", "corpse_dog")
    emit(DATA / "riftstrata/tags/entity_types/wild_weapon_awareness.json", {"replace": False, "values": [
        {"id": f"riftstrata:{mob}", "required": False} for mob in awareness
    ]})
    bosses = ("froststone_guardian", "rift_ray", "eye_of_cthulhu", "deerclops", "king_slime", "eater_of_worlds",
              "eater_segment", "brain_of_cthulhu", "the_destroyer", "destroyer_segment", "eidolon_wyrm", "moon_lord", "moon_true_eye",
              "sky_whale", "crystal_matriarch", "court_lord", "wall_of_flesh")
    emit(DATA / "riftstrata/tags/entity_types/wild_weapon_no_perks.json", {"replace": False, "values": [
        {"id": f"riftstrata:{boss}", "required": False} for boss in bosses
    ]})
    for item, parts, count in (
        ("silverlight_arrow", ("arrow", "glowstone_dust"), 1),
        ("armor_piercing_arrow", ("arrow", "iron_nugget"), 1),
        ("ringing_arrow", ("arrow", "copper_ingot"), 1),
        ("holy_salt_bottle", ("glass_bottle", "amethyst_shard", "sugar"), 1),
        ("corrosion_bottle", ("glass_bottle", "spider_eye", "fermented_spider_eye"), 1),
    ):
        emit(DATA / "riftstrata/recipes" / (item + ".json"), {
            "type": "minecraft:crafting_shapeless", "category": "equipment",
            "ingredients": [{"item": f"minecraft:{part}"} for part in parts],
            "result": {"item": f"riftstrata:{item}", "count": count},
        })
        key = f"riftstrata:{item}"
        ingredient_id = "minecraft:" + parts[-1]
        emit(DATA / "riftstrata/advancements/recipes/combat" / (item + ".json"), {
            "parent": "minecraft:recipes/root",
            "criteria": {"has_ingredient": {"trigger": "minecraft:inventory_changed",
                "conditions": {"items": [{"items": [ingredient_id]}]}},
                "has_the_recipe": {"trigger": "minecraft:recipe_unlocked", "conditions": {"recipe": key}}},
            "requirements": [["has_ingredient", "has_the_recipe"]],
            "rewards": {"recipes": [key]},
        })

if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--check", action="store_true")
    CHECK = parser.parse_args().check
    update()
    print(f"Wild weapons: {len(MODELS)} item models, {len(COPY)} bilingual copy entries; assets {'verified' if CHECK else 'generated'}.")
