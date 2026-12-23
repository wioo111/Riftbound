"""Rebuild #286 recipes, native recipe discovery, and Integration-owned locale fragments."""
import json
from pathlib import Path

ROOT=Path(__file__).resolve().parents[1]
DATA=ROOT/"src/main/resources/data/riftstrata"
FRAG=ROOT/"tools/crafts_6"
ROWS=[
 (76,"glacier_heart","diamond_chestplate","minecraft:packed_ice","froststone_guardian","霜岩胸甲","Rime Coat","近战受击时，有25%概率令敌人缓慢I两秒；冷却八秒。","Melee hits have a 25% chance to slow the attacker for 2s. Cooldown: 8s.","冰川之心＋钻石胸甲＋浮冰","Glacier Heart + Diamond Chestplate + Packed Ice","蓝冰","Blue Ice"),
 (77,"glacier_heart","diamond_pickaxe","minecraft:blue_ice","froststone_guardian","冰川镐","Glacial Pickaxe","冰雪与冻岩开采快50%，不附带精准采集。","Mine ice, snow, and froststone 50% faster. Does not grant Silk Touch.","冰川之心＋钻石镐＋蓝冰","Glacier Heart + Diamond Pickaxe + Blue Ice","蓝冰","Blue Ice"),
 (78,"night_iris","bow","minecraft:glow_ink_sac","eye_of_cthulhu","凝视长弓","Gazing Longbow","满弓命中使目标发光五秒。","A fully drawn shot makes the target glow for 5s.","夜视虹膜＋弓＋荧光墨囊","Night Iris + Bow + Glow Ink Sac","紫水晶碎片","Amethyst Shard"),
 (79,"rift_fin","diamond_boots","minecraft:phantom_membrane","rift_ray","流风靴","Windstep Boots","常规腾空转向增强15%，摔伤减25%。","Turn 15% more sharply in ordinary jumps; take 25% less fall damage.","裂隙鳐鳍＋钻石靴＋幻翼膜","Prismatic Fin + Diamond Boots + Phantom Membrane","紫水晶碎片","Amethyst Shard"),
 (80,"deerclops_eyeball","diamond_helmet","minecraft:glass","deerclops","独眼猎盔","One-Eyed Hunter's Helm","防冻结；露天降雪时减去细雪拖滞，仍会下陷。","Prevents freezing. Removes powder-snow drag in open snowfall; you still sink.","独眼巨鹿眼球＋钻石头盔＋玻璃","Deerclops Eyeball + Diamond Helmet + Glass","紫水晶碎片","Amethyst Shard"),
 (81,"shadow_scale","diamond_leggings","minecraft:obsidian","eater_of_worlds","暗影鳞甲","Shadow-Scale Leggings","生命低于40%时，受到的击退减35%。","Take 35% less knockback below 40% health.","暗影鳞片＋钻石护腿＋黑曜石","Shadow Scale + Diamond Leggings + Obsidian","圣盐瓶","Holy Salt Bottle"),
 (82,"shadow_scale","diamond_sword","riftstrata:corrosion_bottle","eater_of_worlds","腐化之刃","Corroding Blade","满蓄力命中有甲目标时蚀甲三秒；冷却六秒。","Full-strength hits corrode armored targets for 3s. Cooldown: 6s.","暗影鳞片＋钻石剑＋腐蚀瓶","Shadow Scale + Diamond Sword + Corrosion Bottle","圣盐瓶","Holy Salt Bottle"),
 (83,"neural_tissue","shield","minecraft:ender_pearl","brain_of_cthulhu","错觉之盾","Mirage Shield","成功格挡令六格内普通敌人丢失目标两秒；冷却十二秒。","A successful block disorients ordinary foes within 6 blocks for 2s. Cooldown: 12s.","血红脑组织＋盾牌＋末影珍珠","Neural Tissue + Shield + Ender Pearl","紫水晶碎片","Amethyst Shard"),
 (84,"destroyer_prism","crossbow","minecraft:redstone_block","the_destroyer","棱镜重弩","Prism Heavy Crossbow","每次装填的首枚主箭，首个目标有甲时增伤20%。","Only the primary bolt of each load: its first impact gains 20% damage if armored.","机械棱镜＋弩＋红石块","Mechanical Prism + Crossbow + Redstone Block","紫水晶碎片","Amethyst Shard"),
 (85,"eidolon_scale","trident","minecraft:prismarine_crystals","eidolon_wyrm","幻海三叉戟","Eidolon Trident","水中命中额外造成两点伤害；保留忠诚返还。","Water hits deal 2 extra damage; Loyalty returns the same trident.","幻海鳞＋三叉戟＋海晶砂粒","Eidolon Scale + Trident + Prismarine Crystals","海晶砂粒","Prismarine Crystals"),
 (86,"eidolon_scale","diamond_chestplate","minecraft:sponge","eidolon_wyrm","深潜胸甲","Deep-Diver Chestplate","水下氧耗减半；与水下呼吸附魔叠加时至多八倍潜水时间。","Halves air use. With Respiration, air lasts up to eight times as long.","幻海鳞＋钻石胸甲＋海绵","Eidolon Scale + Diamond Chestplate + Sponge","海晶砂粒","Prismarine Crystals"),
 (87,"luminite_shard","netherite_sword","minecraft:end_crystal","moon_lord","夜明之剑","Luminite Blade","八秒内三次满蓄力有效命中触发三格光击，额外两点；不伤友军。","Three full-strength hits in 8s release a 3-block flash for 2 extra damage, sparing allies.","夜明碎片＋下界合金剑＋末地水晶","Luminite Shard + Netherite Sword + End Crystal","紫水晶碎片","Amethyst Shard"),
]
def dump(path,data):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(json.dumps(data,ensure_ascii=False,indent=2)+"\n",encoding="utf8")
def generate():
    zh={"riftstrata.crafts.smithing.catalyst":"锻造材料 · Shift 查看配方",
        "riftstrata.crafts.smithing.remove":"砂轮拆除：%s",
        "riftstrata.crafts.smithing.formula":"锻造台：%s"}
    en={"riftstrata.crafts.smithing.catalyst":"Smithing material · Hold Shift for recipes",
        "riftstrata.crafts.smithing.remove":"Remove at a grindstone: %s",
        "riftstrata.crafts.smithing.formula":"Smithing table: %s"}
    ledger=[]
    for i,token,base,extra,boss,nz,ne,dz,de,fz,fe,sz,se in ROWS:
        item="riftstrata:"+token
        base="minecraft:"+base
        rid="riftstrata:crafts/"+str(i)
        dump(DATA/f"recipes/crafts/{i}.json",{"type":"riftstrata:crafts_imbue","number":i,
             "template":{"item":item},"base":{"item":base},"addition":{"item":extra}})
        dump(DATA/f"advancements/crafts/smithing/{i}.json",{"rewards":{"recipes":[rid]},
             "criteria":{"boss_material":{"trigger":"minecraft:inventory_changed",
                                           "conditions":{"items":[{"items":[item]}]}}}})
        basekey=f"riftstrata.crafts.smithing.{i}"
        for table,name,desc,formula,strip in [(zh,nz,dz,fz,sz),(en,ne,de,fe,se)]:
            table[basekey]=name;table[basekey+".detail"]=desc;table[basekey+".recipe"]=formula;table[basekey+".solvent"]=strip
        ledger.append({"number":i,"recipe":rid,"nativeFacility":"smithing_table","template":item,
                       "source":"riftstrata:"+boss,"base":base,"addition":extra,"output":base,
                       "marker":i,"durationNotes":de,"removalSolvent":se})
    dump(DATA/"tags/blocks/crafts/frost_mineable.json",{"replace":False,"values":[
        "minecraft:snow","minecraft:snow_block","minecraft:powder_snow","minecraft:ice",
        "minecraft:packed_ice","minecraft:blue_ice","minecraft:frosted_ice",
        *({"id":"riftstrata:"+name,"required":False} for name in (
             "frost_rock","polished_frost_rock","frost_rock_bricks","frost_rock_brick_stairs",
             "frost_rock_brick_slab","frost_rock_brick_wall","chiseled_frost_rock")),
    ]})
    dump(FRAG/"en_us.json",en);dump(FRAG/"zh_cn.json",zh);dump(FRAG/"ledger.json",ledger)
if __name__=="__main__":generate()
