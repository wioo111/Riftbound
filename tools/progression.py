"""Authoring source for the progression pixel art, block geometry, and data pack."""
from pathlib import Path
import json
from locale_source import read_locales
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources"
ASSETS = ROOT / "assets/riftstrata"
DATA = ROOT / "data/riftstrata"


def write(root, name, content):
    path = root / (name + ".json")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(content, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def png(name, image):
    path = ASSETS / "textures" / (name + ".png")
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path)


def draw_sprite(name, polygons, size=(16, 16)):
    image = Image.new("RGBA", size)
    draw = ImageDraw.Draw(image)
    for color, points in polygons:
        draw.polygon(points, fill=color)
    png(name, image)


RED = [
    ("#381725", [(2, 4), (5, 2), (8, 4), (11, 2), (14, 5), (14, 8), (8, 14), (2, 9)]),
    ("#7d273c", [(3, 5), (5, 3), (8, 5), (11, 3), (13, 5), (13, 8), (8, 12), (3, 8)]),
    ("#cf435a", [(4, 5), (5, 4), (8, 6), (8, 11), (4, 8)]),
    ("#9e304e", [(8, 6), (11, 4), (12, 5), (12, 8), (8, 11)]),
    ("#f48686", [(4, 5), (5, 4), (6, 5), (4, 7)]),
    ("#ffe1c8", [(5, 5), (5, 6), (4, 6)]),
]
BLUE = [
    ("#252445", [(8, 1), (12, 4), (14, 8), (11, 13), (7, 14), (3, 11), (2, 7), (4, 4)]),
    ("#4850af", [(8, 2), (11, 4), (12, 8), (10, 12), (7, 13), (4, 10), (3, 7), (5, 4)]),
    ("#849aef", [(8, 3), (9, 6), (7, 11), (4, 9), (4, 6)]),
    ("#7774cc", [(9, 6), (11, 5), (12, 8), (10, 11), (7, 12)]),
    ("#cfedff", [(7, 4), (8, 4), (7, 7), (5, 8), (5, 6)]),
]
STAR = [
    ("#243655", [(7, 0), (9, 5), (14, 6), (11, 9), (12, 13), (8, 11), (4, 14), (4, 10), (1, 7), (5, 5)]),
    ("#4b8ccd", [(7, 2), (9, 6), (12, 7), (10, 9), (11, 12), (8, 10), (5, 12), (5, 9), (3, 7), (6, 6)]),
    ("#8ed9fc", [(7, 3), (8, 7), (11, 7), (8, 8), (9, 10), (7, 9), (5, 10), (6, 8), (4, 7), (7, 7)]),
    ("#e4f6ff", [(7, 6), (8, 7), (7, 8), (6, 7)]),
]
AMETHYST = [
    ("#302437", [(1, 13), (10, 4), (12, 4), (13, 6), (3, 15), (1, 15)]),
    ("#8b6557", [(2, 13), (10, 5), (11, 5), (11, 6), (3, 14), (2, 14)]),
    ("#5b4785", [(7, 6), (8, 3), (12, 0), (15, 2), (14, 6), (11, 9), (9, 8)]),
    ("#a773cb", [(9, 4), (12, 1), (14, 2), (13, 5), (11, 7), (9, 7)]),
    ("#e4baf2", [(10, 4), (12, 2), (13, 2), (11, 5), (10, 6)]),
    ("#527db6", [(7, 8), (8, 7), (10, 9), (9, 10)]),
]
STARLIGHT = [
    ("#382f38", [(1, 13), (11, 3), (13, 4), (12, 7), (3, 15), (1, 15)]),
    ("#ac7943", [(2, 13), (10, 5), (11, 6), (3, 14), (2, 14)]),
    ("#e6b668", [(7, 1), (9, 2), (8, 5), (10, 7), (13, 6), (14, 4), (15, 5), (14, 8), (11, 10), (8, 9), (6, 6)]),
    ("#365189", [(11, 0), (12, 3), (15, 3), (13, 5), (13, 7), (11, 6), (9, 7), (9, 5), (7, 3), (10, 3)]),
    ("#b7eeff", [(11, 1), (12, 4), (14, 4), (12, 5), (12, 6), (11, 5), (10, 6), (10, 4), (9, 4)]),
]
WING = [
    ("#213445", [(1, 12), (2, 8), (6, 3), (10, 1), (14, 2), (15, 4), (12, 6), (10, 9), (8, 9), (5, 13)]),
    ("#2b7083", [(2, 11), (4, 6), (8, 3), (11, 2), (14, 3), (11, 5), (9, 8), (6, 9), (4, 12)]),
    ("#4eaab0", [(4, 8), (7, 4), (11, 3), (12, 3), (9, 6), (7, 7), (6, 9)]),
    ("#aadcef", [(3, 10), (7, 6), (12, 3), (9, 6), (5, 10)]),
    ("#66567b", [(6, 10), (8, 8), (9, 9), (6, 12), (5, 12)]),
]
IRIS = [
    ("#292038", [(1, 12), (6, 8), (6, 4), (9, 1), (13, 2), (15, 5), (14, 9), (11, 11), (8, 10), (3, 15), (1, 15)]),
    ("#997296", [(7, 5), (9, 2), (12, 2), (14, 5), (13, 9), (10, 10), (7, 8)]),
    ("#d8bea5", [(8, 6), (10, 4), (12, 4), (13, 6), (11, 8), (9, 8)]),
    ("#69409a", [(10, 5), (12, 5), (12, 7), (10, 8)]),
    ("#d9deff", [(11, 5), (11, 6), (10, 6)]),
    ("#aa7d59", [(2, 13), (6, 9), (7, 10), (3, 14), (2, 14)]),
]


def art():
    sprites = {"life_crystal": RED, "mana_crystal": BLUE, "fallen_star": STAR,
               "amethyst_staff": AMETHYST, "starlight_staff": STARLIGHT,
               "rift_wing": WING, "iris_focus": IRIS,
               "amethyst_bolt": BLUE, "starlight_bolt": STAR}
    for name, silhouette in sprites.items():
        draw_sprite("item/" + name, silhouette)
        parent = "handheld" if name.endswith("staff") or name in {"iris_focus", "rift_wing"} else "generated"
        write(ASSETS, "models/item/" + name,
              {"parent": "minecraft:item/" + parent, "textures": {"layer0": "riftstrata:item/" + name}})

    mask = [(3, 0), (4, 0), (5, 2), (7, 3), (7, 4), (5, 5), (5, 7),
            (3, 6), (1, 7), (1, 5), (0, 4), (0, 3), (2, 2)]
    inner = [(3, 1), (4, 1), (4, 3), (6, 3), (5, 4), (4, 4),
             (4, 6), (3, 5), (2, 6), (2, 4), (1, 4), (2, 3)]
    draw_sprite("gui/mana_stars", [
        ("#1b2438", mask), ("#374664", inner),
        ("#172b55", [(x + 8, y) for x, y in mask]),
        ("#4688d8", [(x + 8, y) for x, y in inner]),
        ("#9fddff", [(11, 2), (12, 3), (13, 3), (12, 4), (11, 4), (10, 3)]),
    ], (24, 8))
    for name, sprite in {"mana_restoration": BLUE, "mana_regeneration": STAR, "mana_sickness": RED,
                         "mana_expansion": BLUE}.items():
        draw_sprite("mob_effect/" + name, [(color, [(x + 1, y + 1) for x, y in points])
                    for color, points in sprite], (18, 18))

    stone = Image.new("RGBA", (16, 16), "#3f3943")
    pixels = stone.load()
    palette = ["#514954", "#61575f", "#68606a", "#49404a", "#585057"]
    for y in range(16):
        for x in range(16):
            pixels[x, y] = tuple(bytes.fromhex(palette[((x // 3) * 3 + (y // 2) * 7 + x * y) % 5][1:])) + (255,)
    png("block/life_crystal_base", stone)
    frames = Image.new("RGBA", (16, 64))
    for i, glint in enumerate(["#ed867f", "#fa9a91", "#ffc0a1", "#fa9a91"]):
        frame = Image.new("RGBA", (16, 16), "#a22a46")
        draw = ImageDraw.Draw(frame)
        draw.polygon([(0, 0), (9, 0), (6, 6), (5, 11), (0, 15)], fill="#ca4860")
        draw.polygon([(9, 0), (15, 1), (15, 15), (6, 15), (9, 9)], fill="#762039")
        draw.polygon([(0, 0), (5, 0), (4, 4), (2, 12), (0, 13)], fill=glint)
        draw.line([(7, 1), (8, 4), (6, 8)], fill="#e06774", width=1)
        frames.paste(frame, (0, 16 * i))
    png("block/life_crystal_facet", frames)
    write(ASSETS, "textures/block/life_crystal_facet.png", {"animation": {"frametime": 9, "interpolate": True}})
    path = ASSETS / "textures/block/life_crystal_facet.png.json"
    path.replace(path.with_suffix(".mcmeta"))

    elements = []
    # Tapered heart cross-sections. Each step occupies a separate height band, so
    # neighboring crystal faces do not fight for the same depth in the block renderer.
    for low, high, texture, tilt in [
        ([1, 0, 3], [15, 2, 13], "rock", 0), ([3, 2, 4], [13, 3, 12], "rock", 0),
        ([7, 3, 7], [9, 4.5, 9], "gem", 0),
        ([6, 4.5, 6.4], [10, 6, 9.6], "gem", 0),
        ([4.7, 6, 5.8], [11.3, 7.5, 10.2], "gem", 0),
        ([3.4, 7.5, 5.2], [12.6, 9, 10.8], "gem", 0),
        ([2.5, 9, 4.7], [13.5, 10.5, 11.3], "gem", 0),
        ([2.5, 10.5, 4.8], [7.5, 12, 11.2], "gem", 0),
        ([8.5, 10.5, 4.9], [13.5, 12, 11.1], "gem", 0),
        ([3.3, 11.5, 5.2], [7.0, 13.2, 10.6], "gem", -22.5),
        ([9, 11.5, 5.1], [12.7, 13.2, 10.7], "gem", 22.5),
    ]:
        x0, y0, z0 = low
        x1, y1, z1 = high
        uv = {"north": [16 - x1, 16 - y1, 16 - x0, 16 - y0], "south": [x0, 16 - y1, x1, 16 - y0],
              "up": [x0, z0, x1, z1], "down": [x0, 16 - z1, x1, 16 - z0],
              "west": [z0, 16 - y1, z1, 16 - y0], "east": [16 - z1, 16 - y1, 16 - z0, 16 - y0]}
        element = {"from": low, "to": high, "faces": {face: {"texture": "#" + texture, "uv": coords}
                                                    for face, coords in uv.items()}}
        if tilt:
            element["rotation"] = {"origin": [(x0 + x1) / 2, y0, (z0 + z1) / 2], "axis": "z", "angle": tilt, "rescale": False}
        elements.append(element)
    block = "riftstrata:block/life_crystal_block"
    write(ASSETS, "models/block/life_crystal_block", {"parent": "minecraft:block/block",
        "textures": {"particle": "riftstrata:block/life_crystal_facet", "rock": "riftstrata:block/life_crystal_base",
                     "gem": "riftstrata:block/life_crystal_facet"}, "elements": elements})
    write(ASSETS, "models/item/life_crystal_block", {"parent": block})
    write(ASSETS, "blockstates/life_crystal_block", {"variants": {"": {"model": block}}})


def resource_id(name):
    return name if ":" in name else "riftstrata:" + name


def recipes():
    recipes = {
        "mana_crystal": ["fallen_star"] * 3 + ["minecraft:amethyst_shard", "minecraft:lapis_lazuli"],
        "amethyst_staff": ([" AL", " SA", "S  "], {"A": "minecraft:amethyst_shard",
                              "L": "minecraft:lapis_lazuli", "S": "minecraft:stick"}),
        "starlight_staff": ["fallen_star"] * 2 + ["minecraft:gold_ingot", "minecraft:amethyst_shard", "amethyst_staff"],
        "rift_wing": ["rift_fin", "minecraft:phantom_membrane", "minecraft:amethyst_shard", "minecraft:copper_ingot"],
        "iris_focus": ["night_iris", "minecraft:amethyst_shard", "minecraft:glow_ink_sac", "minecraft:copper_ingot"],
    }
    for item, recipe in recipes.items():
        result = {"item": resource_id(item)}
        if isinstance(recipe, tuple):
            pattern, keys = recipe
            data = {"type": "minecraft:crafting_shaped", "pattern": pattern,
                    "key": {k: {"item": v} for k, v in keys.items()}, "result": result}
            unlock = keys["A"]
        else:
            data = {"type": "minecraft:crafting_shapeless",
                    "ingredients": [{"item": resource_id(part)} for part in recipe], "result": result}
            unlock = resource_id(recipe[0])
        write(DATA, "recipes/" + item, data)
        def obtained(material):
            return {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": [material]}]}}
        criteria = {"material": obtained(unlock),
            "known": {"trigger": "minecraft:recipe_unlocked", "conditions": {"recipe": resource_id(item)}}}
        if item == "starlight_staff":
            # Taking a starter staff from crafting or a chest should teach its later upgrade.
            criteria["starter_staff"] = obtained(resource_id("amethyst_staff"))
        write(DATA, "advancements/recipes/" + item, {"parent": "minecraft:recipes/root", "criteria": criteria,
            "requirements": [list(criteria)], "rewards": {"recipes": [resource_id(item)]}})
    for item in ("life_crystal", "mana_crystal"):
        write(DATA, "advancements/" + item + "_used", {
            "display": {"icon": {"item": resource_id(item)},
                        "title": {"translate": "advancement.riftstrata." + item},
                        "description": {"translate": "advancement.riftstrata." + item + ".desc"},
                        "background": "minecraft:textures/block/deepslate.png", "frame": "task",
                        "show_toast": True, "announce_to_chat": True, "hidden": True},
            "criteria": {"used": {"trigger": "minecraft:impossible"}}})


def worldgen():
    name = "life_crystal_block"
    for tag in ("mineable/pickaxe", "needs_iron_tool"):
        write(ROOT / "data/minecraft/tags/blocks", tag, {"replace": False, "values": [resource_id(name)]})
    silk = {"condition": "minecraft:match_tool", "predicate": {
        "enchantments": [{"enchantment": "minecraft:silk_touch", "levels": {"min": 1}}]}}
    write(DATA, "loot_tables/blocks/" + name, {"type": "minecraft:block", "pools": [
        {"rolls": 1, "conditions": [{"condition": "minecraft:match_tool", "predicate": {}}],
         "entries": [{"type": "minecraft:alternatives", "children": [
            {"type": "minecraft:item", "name": resource_id(name), "conditions": [silk]},
            {"type": "minecraft:item", "name": resource_id("life_crystal"),
             "conditions": [{"condition": "minecraft:survives_explosion"}]}]}]}]})
    write(DATA, "worldgen/configured_feature/life_crystal", {"type": "riftstrata:life_crystal", "config": {}})
    for key, count, low, high, biomes in [
        ("life_crystal", 3, -54, 32, "#minecraft:is_overworld"),
        ("deep_life_crystal", 3, -54, -16, "#minecraft:is_overworld"),
        ("lush_life_crystal", 4, -52, 24, "minecraft:lush_caves"),
    ]:
        write(DATA, "worldgen/placed_feature/" + key, {
            "feature": "riftstrata:life_crystal", "placement": [{"type": "minecraft:count", "count": count},
            {"type": "minecraft:in_square"}, {"type": "minecraft:height_range", "height": {
            "type": "minecraft:uniform", "min_inclusive": {"absolute": low}, "max_inclusive": {"absolute": high}}},
            {"type": "minecraft:biome"}]})
        write(DATA, "forge/biome_modifier/" + key, {"type": "forge:add_features", "biomes": biomes,
              "features": resource_id(key), "step": "underground_decoration"})

    tables = {"abandoned_mineshaft": .16, "stronghold_corridor": .12, "simple_dungeon": .14}
    write(ROOT / "data/forge/loot_modifiers", "global_loot_modifiers",
          {"replace": False, "entries": ["riftstrata:life_crystal_" + chest for chest in tables]})
    for chest, chance in tables.items():
        write(DATA, "loot_modifiers/life_crystal_" + chest, {"type": "riftstrata:life_crystal", "conditions": [
            {"condition": "forge:loot_table_id", "loot_table_id": "minecraft:chests/" + chest},
            {"condition": "minecraft:random_chance", "chance": chance}]})


STRINGS = {
    "item.riftstrata.life_crystal": ("生命水晶", "Life Crystal"),
    "block.riftstrata.life_crystal_block": ("生命水晶簇", "Life Crystal Cluster"),
    "item.riftstrata.mana_crystal": ("魔力水晶", "Mana Crystal"),
    "item.riftstrata.fallen_star": ("坠星", "Fallen Star"),
    "item.riftstrata.amethyst_staff": ("紫晶法杖", "Amethyst Staff"),
    "item.riftstrata.starlight_staff": ("星辉法杖", "Starlight Staff"),
    "item.riftstrata.rift_wing": ("流风鳐翅", "Riftwind Wing"),
    "item.riftstrata.iris_focus": ("寻影虹瞳", "Watcher Iris"),
    "item.riftstrata.amethyst_bolt": ("紫晶魔弹", "Amethyst Bolt"),
    "item.riftstrata.starlight_bolt": ("星辉魔弹", "Starlight Bolt"),
    "entity.riftstrata.magic_bolt": ("魔弹", "Magic Bolt"),
    "entity.riftstrata.falling_star": ("正在坠落的星光", "Falling Starlight"),
    "item.riftstrata.amethyst_staff.hint": ("右键发射紫晶弹 · %s 魔力", "Use: fire an arcing amethyst bolt · %s MP"),
    "item.riftstrata.starlight_staff.hint": ("右键远射星光，命中后溅射 · %s 魔力", "Use: fire a long-range splash bolt · %s MP"),
    "item.riftstrata.rift_wing.hint": ("离地右键向前推进 · %s 魔力；每次离地一次", "Use while airborne: forward burst · %s MP; once per jump"),
    "item.riftstrata.iris_focus.hint": ("右键标出 22 格内的敌人 · %s 魔力", "Use: outline hostiles within 22 blocks · %s MP"),
    "riftstrata.progression.iris_night": ("潜行右键获得 60 秒夜视 · 0 魔力", "Sneak + use: night vision for 60s · 0 MP"),
    "riftstrata.progression.iris_shared_cooldown": ("两种用法共用冷却：感知 8 秒，夜视 90 秒", "Modes share a cooldown: sense 8s, night vision 90s"),
    "riftstrata.progression.iris_already_lit": ("现有夜视更久，无需重新施放", "Your existing night vision lasts longer; nothing spent."),
    "item.riftstrata.night_iris.hint": ("右键获得 60 秒夜视 · 0 魔力", "Use: night vision for 60s · 0 MP"),
    "riftstrata.progression.night_iris_upgrade": ("配方书：寻影虹瞳保留夜视；感知需 25 魔力（节流可减免）", "Recipe Book: Seeking Iris keeps night vision; sense costs 25 MP before Efficiency"),
    "item.riftstrata.glacier_heart.hint": ("配方书：制作能释放霜风的凛冬裂刃", "Recipe Book: craft a frostwind Rimeblade"),
    "item.riftstrata.rift_fin.hint": ("配方书：制作空中推进用的流风鳐翅", "Recipe Book: craft Rift Wings for air dashes"),
    "item.riftstrata.shadow_scale.hint": ("配方书：1 片配铁锭和红石可做机械蠕虫；9 片也可合成 1 颗钻石", "Recipe Book: use one scale with iron and redstone for a Mechanical Worm, or nine scales for one diamond"),
    "item.riftstrata.deerclops_eyeball.hint": ("配方书：制作减轻冻伤的眼球伞", "Recipe Book: craft an Eyebrella for frost protection"),
    "riftstrata.lure.overworld": ("这里听不到风的回应。回到主世界再吹响哨子。", "The wind doesn't answer here. Return to the Overworld to use the lure."),
    "riftstrata.lure.altitude": ("这里的风太弱了，试试更高的山峰。", "The wind is too weak here. Try a higher peak."),
    "riftstrata.lure.dusk": ("等到黄昏再吹哨，那时高空的风最活跃。", "Wait until dusk, when the wind high above is strongest."),
    "riftstrata.lure.peaceful": ("和平难度下，裂隙鳐不会现身。", "The Rift Ray won't appear in Peaceful difficulty."),
    "riftstrata.lure.near": ("附近已有裂隙鳐在回应哨声。", "A Rift Ray is already answering a call nearby."),
    "riftstrata.lure.sky": ("哨声被挡住了，去露天的地方试试。", "The call is blocked. Try under an open sky."),
    "riftstrata.lure.space": ("裂隙鳐展不开双翼，换一片开阔的干地试试。", "The Rift Ray needs room to spread its wings. Try open, dry ground."),
    "riftstrata.lure.ceiling": ("这里太高了，往下找一处开阔的山脊。", "This spot is too close to the height limit. Try a lower, open ridge."),
    "riftstrata.lure.border": ("离世界边界远一些再吹哨。", "Move farther from the world border before using the lure."),
    "riftstrata.lure.failed": ("这次没能唤来裂隙鳐，引空哨还在。稍后再试。", "The Rift Ray couldn't answer this time. You still have the lure. Try again later."),
    "item.riftstrata.sky_lure.hint": ("黄昏时，山巅的风会把哨声带向远方。按住 Shift 查看条件。", "At dusk, the wind from the peaks carries the call far away. Hold Shift for requirements."),
    "item.riftstrata.sky_lure.conditions": ("主世界黄昏（11000–13999）。点击方块上方一格，落点须为 Y≥100，且露天、干燥、有足够的起飞空间。", "Overworld, at dusk (11000–13999). The space immediately above the clicked block must be at Y 100 or higher, with open sky and clear, dry takeoff space."),
    "item.riftstrata.suspicious_lens.hint": ("主世界夜间，露天仰望至少 30° 后使用。", "At night in the Overworld, look up at least 30° under open sky."),
    "item.riftstrata.worm_food.hint": ("前往主世界腐化之地，在裂谷附近站稳后使用。", "Stand on solid ground in the Overworld Corruption biome near a rift."),
    "item.riftstrata.hostile_flare.hint": ("主世界寒冷地带，夜间在露天地面站稳使用。", "Stand outside in a cold Overworld climate at night."),
    "item.riftstrata.eyebrella.hint": ("拿在手里防冻；下雨露天时短暂加速", "Hold to prevent freezing; move faster in rain"),
    "item.riftstrata.fallen_star.hint": ("配方书：制作魔力水晶或星辉法杖；也能酿造魔力药水", "Recipe Book: craft Mana Crystals or a Starlight Staff; also used in brewing"),
    "riftstrata.progression.frost_hint": ("潜行右键释放更远、更宽的霜风 · %s 魔力", "Sneak + use: longer, wider frostwind · %s MP"),
    "riftstrata.progression.life_hint": ("右键永久增加 1 颗心，最多 10 次", "Use to permanently gain one heart, up to ten times"),
    "riftstrata.progression.mana_hint": ("右键永久增加 20 魔力，最多 9 次", "Use to permanently gain 20 MP, up to nine times"),
    "riftstrata.progression.life_full_hint": ("生命成长满阶后右键不会消耗水晶", "At the growth limit, use does not consume the crystal"),
    "riftstrata.progression.mana_full_hint": ("满阶后不会消耗；可用于酿造魔力扩容药水", "At the growth limit, use does not consume it; brew Mana Expansion instead"),
    "riftstrata.progression.life_grown": ("生命上限提高至 %s", "Maximum health increased to %s"),
    "riftstrata.progression.mana_grown": ("魔力上限提高至 %s", "Maximum mana increased to %s"),
    "riftstrata.progression.life_limit": ("已达到生命水晶使用上限", "Life Crystal limit reached"),
    "riftstrata.progression.mana_limit": ("已达到魔力水晶使用上限", "Mana Crystal limit reached"),
    "riftstrata.progression.insufficient": ("魔力不足，需要 %s 魔力", "Not enough mana. Requires %s MP."),
    "riftstrata.progression.spell_cost": ("每次施法消耗 %s 魔力", "%s MP per cast"),
    "riftstrata.progression.wing_ground": ("着地后重新起跳，才能再次借风", "Land and jump again to catch another gust"),
    "advancement.riftstrata.life_crystal": ("洞窟心跳", "Heart of the Cave"),
    "advancement.riftstrata.life_crystal.desc": ("使用第一颗生命水晶", "Use your first Life Crystal"),
    "advancement.riftstrata.mana_crystal": ("手中的星光", "Starlight in Hand"),
    "advancement.riftstrata.mana_crystal.desc": ("使用第一颗魔力水晶", "Use your first Mana Crystal"),
    **{"enchantment.riftstrata." + key: value for key, value in {
        "mana_efficiency": ("节流", "Efficiency of Mana"), "mana_echo": ("回响", "Echo"),
        "mana_power": ("聚能", "Focus"), "mana_capacity": ("魔力扩容", "Mana Capacity"),
        "mana_leech": ("汲魔", "Mana Siphon")}.items()},
    **{"effect.riftstrata." + key: value for key, value in {
        "mana_restoration": ("魔力恢复", "Mana Restoration"), "mana_sickness": ("魔力病", "Mana Sickness"),
        "mana_regeneration": ("魔力再生", "Mana Regeneration"), "mana_expansion": ("魔力扩容", "Mana Expansion")}.items()},
    "entity.riftstrata.crag_burrower": ("裂岩潜虫", "Crag Burrower"),
    "entity.riftstrata.corrosion_wing": ("腐蚀翼兽", "Corrosion Wing"),
    "entity.riftstrata.blood_sac_crawler": ("血囊爬虫", "Blood Sac Crawler"),
    "entity.riftstrata.crimson_hunter": ("猩红猎手", "Crimson Hunter"),
    "entity.riftstrata.lantern_jelly": ("灯笼水母", "Lantern Jelly"),
    "entity.riftstrata.abyss_stalker": ("深渊潜鲨", "Abyss Stalker"),
    "entity.riftstrata.wreck_hermit": ("沉船寄居蟹", "Wreck Hermit"),
    "entity.riftstrata.copper_sentinel": ("铜制巡守者", "Copper Sentinel"),
    "entity.riftstrata.ruin_scavenger": ("遗迹拾荒兽", "Ruin Scavenger"),
}


def languages():
    locales = read_locales(ASSETS)
    for lang, index in (("zh_cn", 0), ("en_us", 1)):
        strings = locales[lang]
        strings.update({key: names[index] for key, names in STRINGS.items()})
        for kind, title in (("mana", ("魔力", "Mana")), ("mana_regeneration", ("魔力再生", "Mana Regeneration")),
                            ("mana_expansion", ("魔力扩容", "Mana Expansion"))):
            for bottle, prefix in (("potion", ("", "Potion of ")), ("splash_potion", ("喷溅型", "Splash Potion of ")),
                                   ("lingering_potion", ("滞留型", "Lingering Potion of ")),
                                   ("tipped_arrow", ("", "Arrow of "))):
                suffix = ("之箭" if bottle == "tipped_arrow" else "药水") if lang == "zh_cn" else ""
                strings["item.minecraft." + bottle + ".effect." + kind] = prefix[index] + title[index] + suffix
        write(ASSETS, "lang/" + lang, strings)


if __name__ == "__main__":
    art()
    recipes()
    worldgen()
    languages()
