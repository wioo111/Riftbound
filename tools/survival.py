"""Item sprites, translations and 1.20.1 data pack resources."""
from PIL import Image, ImageDraw
from rig import ASSETS,save
import json
from locale_source import read_locales, apply_contextual_copy

locales = read_locales(ASSETS)

def data(path, obj):
    p=ASSETS.parents[1]/'data/riftstrata'/(path+'.json')
    p.parent.mkdir(exist_ok=True,parents=True)
    p.write_text(json.dumps(obj,indent=2,ensure_ascii=False)+'\n',encoding='utf8')

def sprite(name, shapes):
    img=Image.new('RGBA',(32,32))
    d=ImageDraw.Draw(img)
    for color,points in shapes:
        d.polygon(points,fill='#'+color)
    p=ASSETS/'textures/item'/(name+'.png')
    p.parent.mkdir(exist_ok=True,parents=True)
    img.save(p)
    parent='handheld' if name=='rimeblade' else 'generated'
    save('models/item/'+name+'.json',dict(parent='minecraft:item/'+parent,textures=dict(layer0='riftstrata:item/'+name)))

gem=[('19243c',[(16,3),(26,12),(23,21),(16,29),(8,22),(5,12)]),
     ('41659d',[(16,5),(24,12),(21,20),(16,27),(10,21),(7,12)]),
     ('75eeff',[(16,5),(24,12),(16,15),(7,12)]),
     ('3683c1',[(7,12),(16,15),(16,27)]),
     ('cafaff',[(16,8),(20,14),(16,22),(12,14)]),
     ('ffffff',[(16,8),(16,16),(12,14)])]
sprite('glacier_heart',gem)
sprite('frost_sigil',[('172b45',[(16,0),(31,15),(16,31),(0,15)]),
    ('d4a259',[(16,2),(29,15),(16,29),(2,15)]),
    ('273755',[(16,5),(26,15),(16,26),(5,15)])]+gem[2:])
sprite('rimeblade',[('15243c',[(1,27),(10,18),(6,12),(13,15),(25,3),(31,1),(29,8),(17,20),(20,26),(14,22),(5,31),(1,31)]),
    ('835739',[(3,28),(12,18),(15,20),(4,30)]),
    ('348dcc',[(12,17),(25,4),(30,2),(28,7),(15,20)]),
    ('97f4ff',[(12,17),(25,4),(30,2),(14,18)]),
    ('ffffff',[(16,14),(25,4),(30,2)]),
    ('dcb268',[(7,14),(15,17),(18,24),(13,20)]),
    ('65eafd',[(11,18),(13,16),(15,18),(13,20)]),
    ('83e4ff',[(2,28),(4,27),(5,29),(2,30)])])
for lang,strings in {
    'zh_cn':['霜岩守卫','霜岩守卫刷怪蛋','霜岩印记','冰川之心','凛冬裂刃','破冰者','首次击败霜岩守卫','需要开阔地面，且附近没有其他守卫'],
    'en_us':['Froststone Guardian','Froststone Guardian Spawn Egg','Frost Sigil','Glacier Heart','Rimeblade','Icebreaker','Defeat a Froststone Guardian','Clear the area and move away from other guardians']
}.items():
    keys=['entity.riftstrata.froststone_guardian','item.riftstrata.froststone_guardian_spawn_egg',
          'item.riftstrata.frost_sigil','item.riftstrata.glacier_heart','item.riftstrata.rimeblade',
          'riftstrata.kill.title','riftstrata.kill.description','riftstrata.blocked']
    rituals={
        'riftstrata.wild.slime': ('月光下，沼泽的凝胶开始聚拢……20 秒内离开沼泽或躲到屋檐下。', 'Slimes gather in the moonlight. Leave the swamp or take cover within 20 seconds.'),
        'riftstrata.wild.ray': ('山风里传来一声长鸣……20 秒内离开高地或找掩体。', 'A cry crosses the peaks. Descend or take cover within 20 seconds.'),
        'riftstrata.wild.eye': ('夜空中有什么在注视你……20 秒内躲到屋檐下可以避开它。', 'Something watches from above. Take cover within 20 seconds to escape.'),
        'item.riftstrata.abyssal_conch.hint': ('潜入主世界深海，脚下所在格到上方连续 16 格均需有水。', 'Dive into a deep Overworld ocean with 16 continuous water blocks from your feet upward.'),
        'item.riftstrata.bloody_spine.hint': ('主世界猩红之地，Y≤35 的干燥宽敞地下厅。', 'Find a dry, spacious underground Crimson chamber in the Overworld at Y 35 or below.'),
        'item.riftstrata.mechanical_worm.hint': ('主世界夜间，站在露天且通电的红石灯上使用。', 'Stand on a powered redstone lamp under the open Overworld night sky.'),
        'riftstrata.ritual.cold': ('印记毫无反应，去主世界能降雪的寒冷地带。', 'The sigil needs a snowy climate in the Overworld.'),
    }
    rituals.update({
        'riftstrata.deer.open_sky': ('走到露天处再发射信号弹。', 'Move under open sky before firing the flare.'),
        'riftstrata.deer.cold': ('到寒冷、能下雪的区域再发射信号弹。', 'Take the flare to a cold area where snow can fall.'),
        'riftstrata.deer.wait_night': ('等到夜晚再发射信号弹。', 'Wait until night before firing the flare.'),
        'riftstrata.deer.unavailable': ('暂时无法召唤独眼巨鹿。信号弹还在；等一等，或换一块开阔地再试。', 'The Deerclops could not be summoned here right now. Your flare was kept; wait or try another open spot.'),
        'riftstrata.ritual.wait_for_chunks': ('前方区块尚未加载。等一等，或朝已加载处再试。', 'Wait for the area ahead to load, or face a loaded area and try again.'),
        'riftstrata.moon.altar_unloaded': ('祭坛旁的区块尚未加载。等区块加载后再试。', 'Wait for the chunks beside the altar to load before trying again.'),
        'riftstrata.ritual.overworld': ('回到主世界再使用。', 'Return to the Overworld before using this.'),
        'riftstrata.ritual.non_peaceful': ('把难度调为非和平后再试。', 'Switch to a non-Peaceful difficulty and try again.'),
        'riftstrata.ritual.stand': ('先站稳再使用。', 'Stand on solid ground before using this.'),
        'riftstrata.destroyer.wait_night': ('等到晚上再使用。', 'Wait until night before using this.'),
        'riftstrata.destroyer.near': ('先离开附近的毁灭者再召唤。', 'Move away from the nearby Destroyer before summoning another.'),
        'riftstrata.destroyer.open_sky': ('把红石灯放到露天处。', 'Move the redstone lamp under open sky.'),
        'riftstrata.destroyer.stand_lamp': ('站到红石灯上。', 'Stand on a redstone lamp.'),
        'riftstrata.destroyer.power_lamp': ('给脚下的红石灯通电。', 'Power the redstone lamp beneath you.'),
        'riftstrata.destroyer.spawn_space': ('换到远离边界和世界底部的位置再搭灯。', 'Move your lamp away from the world border and bottom.'),
        'riftstrata.destroyer.retry': ('这次没有召出毁灭者，道具还在。可以再试。', 'The Destroyer did not appear. Your item was kept; try again.'),
        'riftstrata.moon.go_end': ('前往末地再使用天界符文。', 'Take the Celestial Sigil to the End.'),
        'riftstrata.moon.non_peaceful': ('把难度调为非和平后再试。', 'Switch to a non-Peaceful difficulty and try again.'),
        'riftstrata.moon.stand_obsidian': ('站稳在祭坛中央的黑曜石上。', 'Stand on the central obsidian block.'),
        'riftstrata.moon.add_purpur': ('在中央黑曜石的同层四边各紧贴一个紫珀块。', 'Place a purpur block against each horizontal side of the central obsidian.'),
    })
    texts={k: pair[0 if lang=="zh_cn" else 1] for k,pair in rituals.items()}
    texts.update(zip(keys,strings))
    texts.update({k:v[lang=='en_us'] for k,v in {
        'entity.riftstrata.king_slime':('史莱姆王', 'King Slime'),
        'entity.riftstrata.crown_slime':('王冠小史莱姆', 'Crown Slime'),
        'item.riftstrata.king_slime_spawn_egg':('史莱姆王刷怪蛋', 'King Slime Spawn Egg'),
        'item.riftstrata.slime_crown':('史莱姆皇冠', 'Slime Crown'),
        'item.riftstrata.gel_hopper':('凝胶弹跳鞍', 'Gel Hopper'),
        'riftstrata.king_slime.blocked':('在非和平难度寻找宽敞的干燥平地，远离其他史莱姆王。', 'Find dry, clear ground on non-Peaceful difficulty, away from other kings.'),
        'riftstrata.king_slime.kill':('王冠着地', 'The Crown Falls'),
        'riftstrata.king_slime.desc':('引开史莱姆王的重压，再击败它。', "Evade King Slime's body slam and defeat it."),
        'riftstrata.king_slime.crown_hint':('主世界夜间，对沼泽或红树林沼泽的干燥平地使用。', 'Use on dry level ground in an Overworld swamp or mangrove swamp at night.'),
        'riftstrata.king_slime.hopper_hint':('在地面使用，朝面向弹跳；短时间内减轻一次落地伤害。', 'Use from the ground to bounce forward and soften one landing shortly after.'),
    }.items()})
    texts['riftstrata.sigil.hint']='在主世界寒冷地带，点击紧邻冰或雪的天然岩石顶面。' if lang=='zh_cn' else 'Use atop natural rock touching snow or ice in a cold Overworld climate.'
    texts['riftstrata.blade.hint']='右键释放近距霜风，减速 3 秒 · 0 魔力' if lang=='zh_cn' else 'Use: short frostwind slows enemies for 3s · 0 MP'
    texts.update({k:v[lang=='en_us'] for k,v in {
        'entity.riftstrata.servant_of_cthulhu':('克苏鲁之仆','Servant of Cthulhu'),
        'entity.riftstrata.eye_of_cthulhu':('克苏鲁之眼','Eye of Cthulhu'),
        'item.riftstrata.eye_of_cthulhu_spawn_egg':('克苏鲁之眼刷怪蛋','Eye of Cthulhu Spawn Egg'),
        'item.riftstrata.suspicious_lens':('可疑晶状体','Suspicious Lens'),
        'item.riftstrata.night_iris':('夜视虹膜','Night Iris'),
        'riftstrata.eye.night':('请在非和平难度的露天夜晚使用','Use outside at night on non-Peaceful difficulty'),
        'riftstrata.eye.near':('附近已有克苏鲁之眼','An Eye of Cthulhu is already nearby'),
        'riftstrata.eye.space':('前方需要开阔的空域','Clear the airspace ahead'),
        'riftstrata.eye.kill':('凝视终结','End of the Gaze'),
        'riftstrata.eye.desc':('首次击败克苏鲁之眼','Defeat the Eye of Cthulhu'),
        'riftstrata.bearing.back':('后方俯冲','Dive behind'),
        'riftstrata.bearing.left':('左侧俯冲','Dive left'),
        'riftstrata.bearing.right':('右侧俯冲','Dive right'),
        'riftstrata.bearing.above':('上方俯冲','Dive above'),
        'item.riftstrata.sky_lure':('引空哨','Sky Lure'),
        'item.riftstrata.rift_fin':('流光鳐翅','Prismatic Fin'),
        'entity.riftstrata.ray_pup':('幼鳐','Ray Pup'),
        'riftstrata.lure.peaceful':('和平难度下无法召唤裂隙鳐','Cannot summon in Peaceful'),
        'riftstrata.lure.sky':('需要露天场地和足够的起飞空间','Find a clear launch area under open sky'),
        'riftstrata.lure.near':('附近已有裂隙鳐','A Rift Ray is already nearby'),
        'riftstrata.ray.title':('折翼长空','Break the Dive'),
        'riftstrata.ray.desc':('首次击败裂隙鳐','Defeat a Rift Ray'),
        'riftstrata.ray_lock':('裂隙鳐锁定俯冲','Ray locks on'),
        'riftstrata.ray_call':('裂隙鳐鸣叫','Ray calls'),
        'riftstrata.ray_rush':('裂隙鳐破空','Ray dives'),
        'riftstrata.ray_molt':('裂隙鳐蜕变','Ray molts')}.items()})
    texts['entity.riftstrata.rift_ray']='裂隙鳐' if lang=='zh_cn' else 'Rift Ray'
    texts['item.riftstrata.rift_ray_spawn_egg']='裂隙鳐刷怪蛋' if lang=='zh_cn' else 'Rift Ray Spawn Egg'
    for key,zh,en in [
        ('entity.riftstrata.deerclops','独眼巨鹿','Deerclops'),
        ('item.riftstrata.deerclops_spawn_egg','独眼巨鹿刷怪蛋','Deerclops Spawn Egg'),
        ('item.riftstrata.hostile_flare','敌对信号弹','Hostile Flare'),
        ('item.riftstrata.deerclops_eyeball','独眼巨鹿眼球','Deerclops Eyeball'),
        ('item.riftstrata.eyebrella','眼球伞','Eyebrella'),
        ('riftstrata.deer.warning','远处传来低吼……快把它引离营地！','Distant moaning… lead it away from camp!'),
        ('riftstrata.deer.fail','需要主世界寒冷夜晚、露天平地、空旷周边，且无其他入侵。','Requires a cold Overworld night, open ground, space nearby and no other invasion.'),
        ('riftstrata.deer.kill','熬过长冬','Outlast the Winter'),
        ('riftstrata.deer.desc','击败独眼巨鹿，制作眼球伞抵御严寒','Defeat Deerclops and craft an Eyebrella against the cold'),
      ('entity.riftstrata.eater_of_worlds','世界吞噬怪','Eater of Worlds'),
      ('entity.riftstrata.eater_segment','吞噬怪体节','Eater Segment'),
      ('entity.riftstrata.vile_spit','魔唾液','Vile Spit'),
      ('item.riftstrata.eater_of_worlds_spawn_egg','世界吞噬怪刷怪蛋','Eater of Worlds Spawn Egg'),
      ('item.riftstrata.worm_food','蠕虫诱饵','Worm Food'),
      ('item.riftstrata.shadow_scale','暗影鳞片','Shadow Scale'),
      ('riftstrata.worm.blocked','请在非和平难度站稳，附近不能有其他世界吞噬怪','Stand on solid ground away from other Eaters in non-Peaceful difficulty'),
      ('riftstrata.eater.kill','斩尽千节','Last Link'),
      ('riftstrata.eater.desc','消灭世界吞噬怪的所有分裂体','Defeat every fragment of the Eater of Worlds')]:
        texts[key]=zh if lang=='zh_cn' else en
    texts.update({
        'biome.riftstrata.corruption': '腐化之地' if lang == 'zh_cn' else 'Corruption',
        'biome.riftstrata.crimson': '猩红之地' if lang == 'zh_cn' else 'Crimson',
        'block.riftstrata.corruption_seal': '裂谷封印' if lang == 'zh_cn' else 'Rift Seal',
        'riftstrata.corruption.warning': '裂谷响起低鸣。五秒后封印破开，请后退到宽阔处。' if lang == 'zh_cn' else 'A low rumble fills the rift. The seal opens in five seconds; step out into open ground.',
        'riftstrata.corruption.busy': '封印暂不能开启：找宽敞干燥处、避开已有吞噬怪，并确认非和平难度。' if lang == 'zh_cn' else 'The seal will not open: use non-Peaceful difficulty, keep the space above it dry and clear, and wait for any nearby Eater to leave.',
        'riftstrata.corruption.spent': '这处封印已经碎裂。蠕虫诱饵仍可再次挑战。' if lang == 'zh_cn' else 'This seal has already broken. Worm Food can still summon another fight.',
        'riftstrata.corruption.interrupted': '裂谷重归沉寂。封印仍在，可再试。' if lang == 'zh_cn' else 'The rift falls quiet. The unbroken seal can be tried again.',
    })
    for key,zh,en in [
        ('entity.riftstrata.deerclops','独眼巨鹿','Deerclops'),
        ('item.riftstrata.deerclops_spawn_egg','独眼巨鹿刷怪蛋','Deerclops Spawn Egg'),
        ('item.riftstrata.hostile_flare','敌对信号弹','Hostile Flare'),
        ('item.riftstrata.deerclops_eyeball','独眼巨鹿眼球','Deerclops Eyeball'),
        ('item.riftstrata.eyebrella','眼球伞','Eyebrella'),
        ('riftstrata.deer.fissure','冰裂直冲，横移躲开！','Ice fissure! Sidestep!'),
        ('riftstrata.deer.rake','巨鹿低头扫角，退到圈外！','Antler sweep! Get outside the ring!'),
        ('riftstrata.deer.move','脚下冰层隆起，快离开圆圈！','Ice rising! Move out of the circle!'),
        ('riftstrata.deer.revive','用紫水晶碎片唤醒晶体独眼巨鹿','Use an amethyst shard to awaken Crystal Deerclops'),
        ('riftstrata.deer.warning','远处传来低吼……快把它引离营地！','Distant moaning… lead it away from camp!'),
        ('riftstrata.deer.fail','需要主世界寒冷夜晚、露天平地、空旷周边，且无其他入侵。','Requires a cold Overworld night, open ground, space nearby and no other invasion.'),
        ('riftstrata.deer.kill','熬过长冬','Outlast the Winter'),
        ('riftstrata.deer.desc','击败独眼巨鹿，制作眼球伞抵御严寒','Defeat Deerclops and craft an Eyebrella against the cold')]:
        texts[key]=zh if lang=='zh_cn' else en
    for key,zh,en in [
        ('entity.riftstrata.brain_of_cthulhu','克苏鲁之脑','Brain of Cthulhu'),
        ('entity.riftstrata.brain_guard','血瞳守卫','Crimson Watcher'),
        ('item.riftstrata.brain_of_cthulhu_spawn_egg','克苏鲁之脑刷怪蛋','Brain of Cthulhu Spawn Egg'),
        ('item.riftstrata.bloody_spine','血腥脊骨','Bloody Spine'),
        ('item.riftstrata.neural_tissue','血红脑组织','Neural Tissue'),
        ('entity.riftstrata.moon_lord','月亮领主','Moon Lord'),
        ('entity.riftstrata.moon_true_eye','克苏鲁真眼','True Eye of Cthulhu'),
        ('item.riftstrata.moon_lord_spawn_egg','月亮领主刷怪蛋','Moon Lord Spawn Egg'),
        ('item.riftstrata.celestial_sigil','天界符文','Celestial Sigil'),
        ('item.riftstrata.luminite_shard','夜明碎片','Luminite Shard'),
        ('item.riftstrata.lunar_ward','月华护符','Lunar Ward'),
        ('riftstrata.moon.end_only','在非和平难度下前往末地','Use in the End on non-Peaceful difficulty'),
        ('riftstrata.moon.near','附近已有月亮领主','A Moon Lord is already nearby'),
        ('riftstrata.moon.space','前方空间不足。找一片干燥空地，留出两侧和头顶的位置','Find a dry clearing with room above and to both sides'),
        ('riftstrata.moon.protected','抗性仍在生效，未消耗魔力','Resistance is already active; no mana spent'),
        ('riftstrata.moon.sigil_hint','末地祭坛中央站稳使用。中心黑曜石，四面紧贴同层紫珀块。','Stand on obsidian in the End with a purpur block touching each horizontal side.'),
        ('riftstrata.moon.ward_hint','使用消耗 12 魔力，获得 4 秒抗性；冷却 9 秒','Use: 12 mana for 4 seconds of Resistance; 9 seconds cooldown'),
        ('riftstrata.moon.kill','月光熄灭','Break the Moon'),
        ('riftstrata.moon.desc','击破三眼与核心，击败月亮领主','Defeat the Moon Lord by breaking its three eyes and exposed core'),
        ('item.riftstrata.misdirection_focus','错位法器','Misdirection Focus'),
        ('riftstrata.brain.depth','主世界猩红之地，Y≤35 的干燥宽敞地下厅。','Find a dry, spacious underground Crimson chamber in the Overworld at Y 35 or below.'),
        ('riftstrata.brain.space','地下空间太小，找一处干燥开阔的洞窟','Find a larger, dry chamber with room for the guards'),
        ('riftstrata.brain.near','附近已有克苏鲁之脑','A Brain of Cthulhu is already nearby'),
        ('riftstrata.brain.blink','路径或落点不安全，未消耗魔力','Unsafe path or destination; no mana spent'),
        ('riftstrata.brain.kill','看破幻象','See Through'),
        ('riftstrata.brain.desc','击败克苏鲁之脑','Defeat the Brain of Cthulhu')]:
        texts[key]=zh if lang=='zh_cn' else en
    for key,zh,en in [
        ('entity.riftstrata.the_destroyer', '毁灭者', 'The Destroyer'),
        ('entity.riftstrata.destroyer_segment', '毁灭者体节', 'Destroyer Segment'),
        ('entity.riftstrata.destroyer_probe', '毁灭者探测怪', 'Destroyer Probe'),
        ('item.riftstrata.the_destroyer_spawn_egg', '毁灭者刷怪蛋', 'Destroyer Spawn Egg'),
        ('item.riftstrata.mechanical_worm', '机械蠕虫', 'Mechanical Worm'),
        ('item.riftstrata.destroyer_prism', '机械棱镜', 'Mechanical Prism'),
        ('item.riftstrata.prism_lance', '棱镜激光枪', 'Prism Lance'),
        ('item.riftstrata.prism_lance.hint', '发射红色光束，方块可阻挡', 'Fire a red beam that stops at blocks'),
        ('riftstrata.destroyer.arrived', '地下响起了机械轰鸣', 'Mechanical rumbling rises from underground'),
        ('riftstrata.destroyer.night', '只能在主世界夜间启动机械蠕虫', 'Activate the Mechanical Worm at night in the Overworld'),
        ('riftstrata.destroyer.blocked', '请在非和平难度站稳，远离已有毁灭者', 'Stand on solid ground in non-Peaceful away from any Destroyer'),
        ('riftstrata.destroyer.title', '熄灭红光', 'Lights Out'),
        ('riftstrata.destroyer.desc', '击败毁灭者，制作棱镜激光枪', 'Defeat the Destroyer and craft a Prism Lance'),
    ]:
        texts[key]=zh if lang=='zh_cn' else en
    for key,zh,en in [
        ("entity.riftstrata.eidolon_wyrm","成年幻海妖龙","Adult Eidolon Wyrm"),
        ("entity.riftstrata.eidolon_young","幼年幻海妖龙","Young Eidolon Wyrm"),
        ("item.riftstrata.eidolon_wyrm_spawn_egg","成年幻海妖龙刷怪蛋","Adult Eidolon Wyrm Spawn Egg"),
        ("item.riftstrata.abyssal_conch","深渊螺号","Abyssal Conch"),
        ("item.riftstrata.eidolon_scale","幻海鳞","Eidolon Scale"),
        ("item.riftstrata.abyssal_focus","幻海法器","Abyssal Focus"),
        ("riftstrata.wyrm.call.peaceful","和平难度下无法召唤幻海妖龙","Eidolon Wyrms cannot be summoned in Peaceful"),
        ("riftstrata.wyrm.call.depth","潜入主世界深海，脚下所在格到上方连续 16 格均需有水。","Dive into a deep Overworld ocean with 16 continuous water blocks from your feet upward."),
        ("riftstrata.wyrm.call.near","附近已经有一只成年幻海妖龙","An Adult Eidolon Wyrm is already nearby"),
        ("riftstrata.wyrm.call.water","周围没有可供妖龙出现的开阔深水","No open deep water nearby for the wyrm"),
        ("riftstrata.wyrm.focus.water","需离开载具，面朝畅通的水下通道","Dismount and face a clear underwater passage"),
        ("riftstrata.wyrm.kill","沉寂深渊","Silence of the Abyss"),
        ("riftstrata.wyrm.desc","在深海击败成年幻海妖龙","Defeat an Adult Eidolon Wyrm in the deep ocean")]:
        texts[key]=zh if lang=='zh_cn' else en
    # Keep manually authored/unowned keys in tracked order; owned values win.
    locale = locales[lang]
    locale.update(texts)
    apply_contextual_copy(locale, lang)
    save('lang/'+lang+'.json',locale)

def recipe(name,pattern,items):
    data('recipes/'+name,dict(type='minecraft:crafting_shaped',pattern=pattern,
        key={k:dict(item=v) for k,v in items.items()}, result=dict(item='riftstrata:'+name)))

recipe('frost_sigil',[' S ','IAI',' S '],{'I':'minecraft:iron_ingot','S':'minecraft:snow_block','A':'minecraft:amethyst_shard'})
recipe('rimeblade',['  H',' D ','S  '],{'H':'riftstrata:glacier_heart','D':'minecraft:diamond','S':'minecraft:stick'})
data('loot_tables/entities/froststone_guardian',dict(type='minecraft:entity',pools=[
    dict(rolls=1,conditions=[dict(condition='minecraft:killed_by_player')],
         entries=[dict(type='minecraft:item',name='riftstrata:glacier_heart')])]))
data('advancements/icebreaker',dict(parent='minecraft:adventure/root',display=dict(
    icon=dict(item='riftstrata:glacier_heart'),title=dict(translate='riftstrata.kill.title'),
    description=dict(translate='riftstrata.kill.description'),frame='challenge',show_toast=True,announce_to_chat=True,hidden=True),
    criteria=dict(kill=dict(trigger='minecraft:player_killed_entity',conditions=dict(entity=dict(type='riftstrata:froststone_guardian')))),
    rewards=dict(recipes=['riftstrata:rimeblade'])))
data('advancements/sigil_recipe',dict(criteria=dict(find=dict(trigger='minecraft:inventory_changed',
    conditions=dict(items=[dict(items=['minecraft:amethyst_shard'])]))),rewards=dict(recipes=['riftstrata:frost_sigil'])))

recipe('sky_lure',['FCF',' A ','FCF'],{'F':'minecraft:feather','C':'minecraft:copper_ingot','A':'minecraft:amethyst_shard'})
data('advancements/lure_recipe',dict(criteria=dict(find=dict(trigger='minecraft:inventory_changed',
    conditions=dict(items=[dict(items=['minecraft:feather'])]))),rewards=dict(recipes=['riftstrata:sky_lure'])))
data('loot_tables/entities/rift_ray',dict(type='minecraft:entity',pools=[
    dict(rolls=1,conditions=[dict(condition='minecraft:killed_by_player')],
         entries=[dict(type='minecraft:item',name='riftstrata:rift_fin')])]))
data('loot_tables/entities/ray_pup',dict(type='minecraft:entity',pools=[]))
data('advancements/break_dive',dict(parent='minecraft:adventure/root',display=dict(
    icon=dict(item='riftstrata:rift_fin'),title=dict(translate='riftstrata.ray.title'),
    description=dict(translate='riftstrata.ray.desc'),frame='challenge',show_toast=True,announce_to_chat=True,hidden=True),
    criteria=dict(kill=dict(trigger='minecraft:player_killed_entity',conditions=dict(entity=dict(type='riftstrata:rift_ray'))))))
sprite('sky_lure',[('181831',[(4,4),(17,10),(28,3),(25,13),(17,24),(8,28),(3,23),(12,14)]),
    ('bc6444',[(6,6),(16,12),(26,6),(22,14),(16,22),(8,26),(5,23),(14,14)]),
    ('ffc873',[(7,7),(16,12),(26,6),(20,14),(14,16)]),
    ('422c52',[(12,13),(16,10),(20,14),(15,19)]),
    ('70fbff',[(14,13),(16,11),(18,14),(15,17)]),
    ('ffe7b8',[(6,22),(12,19),(14,21),(8,25)])])
sprite('rift_fin',[('14213d',[(1,27),(8,13),(29,2),(28,12),(22,23),(10,26)]),
    ('35799d',[(4,25),(10,14),(27,5),(25,13),(19,21)]),
    ('68f7ea',[(5,23),(11,14),(26,6),(13,17)]),
    ('ffad53',[(7,24),(20,16),(27,7),(19,21)])])

recipe('suspicious_lens',[' G ','EAE',' G '],{'G':'minecraft:gold_ingot','E':'minecraft:spider_eye','A':'minecraft:amethyst_shard'})
data('advancements/eye_recipe',dict(criteria=dict(find=dict(trigger='minecraft:inventory_changed',
    conditions=dict(items=[dict(items=['minecraft:spider_eye'])]))),rewards=dict(recipes=['riftstrata:suspicious_lens'])))
data('loot_tables/entities/eye_of_cthulhu',dict(type='minecraft:entity',pools=[
    dict(rolls=1,conditions=[dict(condition='minecraft:killed_by_player')],
         entries=[dict(type='minecraft:item',name='riftstrata:night_iris')])]))
data('advancements/end_gaze',dict(parent='minecraft:adventure/root',display=dict(
    icon=dict(item='riftstrata:night_iris'),title=dict(translate='riftstrata.eye.kill'),
    description=dict(translate='riftstrata.eye.desc'),frame='challenge',show_toast=True,announce_to_chat=True,hidden=True),
    criteria=dict(kill=dict(trigger='minecraft:player_killed_entity',conditions=dict(entity=dict(type='riftstrata:eye_of_cthulhu'))))))
save('models/item/eye_of_cthulhu_spawn_egg.json',dict(parent='minecraft:item/template_spawn_egg'))
for item,rim,inner in [('suspicious_lens','ab4f35','f3a060'),('night_iris','452691','6fffe9')]:
    sprite(item,[('27142e',[(1,15),(8,7),(16,3),(24,7),(30,15),(23,24),(16,28),(8,24)]),
        (rim,[(3,15),(10,7),(21,7),(28,15),(21,24),(10,24)]),
        ('f7dfc4',[(5,15),(11,9),(20,9),(26,15),(20,21),(11,21)]),
        (inner,[(9,15),(13,8),(19,8),(22,15),(18,22),(13,22)]),
        ('221239',[(13,15),(16,10),(19,15),(16,20)]),
        ('ffffff',[(11,11),(14,11),(14,14),(11,14)])])

data("loot_tables/entities/servant_of_cthulhu",dict(type="minecraft:entity",pools=[]))

save('models/item/deerclops_spawn_egg.json',dict(parent='minecraft:item/template_spawn_egg'))
for item,pattern,key,unlock in [
    ('hostile_flare',[' S ','PGP',' R '],dict(S='snow_block',P='paper',G='gunpowder',R='redstone'),'minecraft:snow_block'),
    ('eyebrella',['MEM',' S ',' S '],dict(M='phantom_membrane',E='riftstrata:deerclops_eyeball',S='stick'),'riftstrata:deerclops_eyeball')]:
    data('recipes/'+item,dict(type='minecraft:crafting_shaped',pattern=pattern,
        key={k:dict(item=v if ':' in v else 'minecraft:'+v) for k,v in key.items()},result=dict(item='riftstrata:'+item)))
    data('advancements/'+item+'_recipe',dict(criteria=dict(find=dict(trigger='minecraft:inventory_changed',
        conditions=dict(items=[dict(items=[unlock])]))),rewards=dict(recipes=['riftstrata:'+item])))
data('loot_tables/entities/deerclops',dict(type='minecraft:entity',pools=[
    dict(rolls=1,entries=[dict(type='minecraft:item',name=n,functions=[dict(function='minecraft:set_count',count=c)])])
    for n,c in [('riftstrata:deerclops_eyeball',1),('minecraft:beef',8)]]))
data('advancements/long_winter',dict(parent='minecraft:adventure/root',display=dict(
    icon=dict(item='riftstrata:deerclops_eyeball'),title=dict(translate='riftstrata.deer.kill'),
    description=dict(translate='riftstrata.deer.desc'),frame='challenge',show_toast=True,announce_to_chat=True,hidden=True),
    criteria=dict(kill=dict(trigger='minecraft:player_killed_entity',conditions=dict(entity=dict(type='riftstrata:deerclops'))))))
sprite('hostile_flare',[('332339',[(1,26),(20,7),(26,13),(7,31)]),('cc4042',[(5,24),(19,10),(23,14),(9,28)]),
    ('ffad47',[(17,8),(25,6),(30,0),(29,13),(23,15)]),('fff4ad',[(21,9),(27,6),(24,12)])])
eye=[('432938',[(2,14),(7,5),(18,2),(27,7),(30,18),(22,28),(9,27),(3,22)]),
     ('f6e9cd',[(4,14),(8,7),(18,4),(25,9),(28,18),(21,25),(10,24),(5,21)]),
     ('dd9548',[(11,10),(19,7),(24,14),(21,22),(13,22),(9,16)]),
     ('231d2d',[(14,11),(20,11),(20,19),(14,19)]),('ffffff',[(13,10),(16,10),(16,13),(13,13)])]
sprite('deerclops_eyeball',eye)
sprite('eyebrella',[('422e43',[(14,12),(18,12),(18,29),(11,31),(8,26),(13,27),(14,26)]),
    ('693644',[(0,18),(5,8),(15,2),(25,7),(31,18),(22,15),(16,18),(9,15)]),
    ('c26060',[(2,16),(7,9),(15,4),(24,9),(28,15),(17,12)])]+
    [(c,[(x//2+8,y//2+1) for x,y in pts]) for c,pts in eye]),
recipe('worm_food',[' F ','RSR',' F '],{'F':'minecraft:rotten_flesh','S':'minecraft:slime_ball','R':'minecraft:red_mushroom'})
data('advancements/worm_recipe',dict(criteria=dict(find=dict(trigger='minecraft:inventory_changed',
    conditions=dict(items=[dict(items=['minecraft:slime_ball'])]))),rewards=dict(recipes=['riftstrata:worm_food'])))
data('recipes/scale_diamond',dict(type='minecraft:crafting_shaped',pattern=['SSS','SSS','SSS'],
    key={'S':dict(item='riftstrata:shadow_scale')},result=dict(item='minecraft:diamond')))
data('advancements/scale_recipe',dict(criteria=dict(find=dict(trigger='minecraft:inventory_changed',
    conditions=dict(items=[dict(items=['riftstrata:shadow_scale'])]))),rewards=dict(recipes=['riftstrata:scale_diamond'])))
for name in ('eater_segment','vile_spit'):data('loot_tables/entities/'+name,dict(type='minecraft:entity',pools=[]))
data('loot_tables/entities/eater_of_worlds',dict(type='minecraft:entity',pools=[
    dict(rolls=1,conditions=[dict(condition='minecraft:killed_by_player')],
         entries=[dict(type='minecraft:item',name='riftstrata:shadow_scale',functions=[
             dict(function='minecraft:set_count',count=9)])])]))
data('advancements/last_link',dict(parent='minecraft:adventure/root',display=dict(
    icon=dict(item='riftstrata:shadow_scale'),title=dict(translate='riftstrata.eater.kill'),
    description=dict(translate='riftstrata.eater.desc'),frame='challenge',show_toast=True,announce_to_chat=True,hidden=True),
    criteria=dict(kill=dict(trigger='minecraft:player_killed_entity',conditions=dict(entity=dict(type='riftstrata:eater_of_worlds'))))))
save('models/item/eater_of_worlds_spawn_egg.json',dict(parent='minecraft:item/template_spawn_egg'))
sprite('worm_food',[('241830',[(2,13),(15,4),(30,10),(26,22),(12,28),(3,23)]),
    ('995783',[(4,14),(15,6),(28,12),(24,21),(12,26),(5,22)]),
    ('482547',[(7,14),(16,9),(24,13),(21,19),(14,22),(9,20)]),
    ('c2ed58',[(12,14),(17,12),(20,16),(15,19)])])
sprite('shadow_scale',[('281939',[(2,6),(16,2),(30,6),(26,19),(16,30),(5,19)]),
    ('9859bd',[(5,7),(16,4),(27,7),(24,18),(16,27),(7,18)]),
    ('523474',[(6,10),(16,7),(26,10),(22,17),(16,24),(10,17)]),
    ('d6f987',[(14,10),(18,10),(16,20)])])

save('models/item/deerclops_spawn_egg.json',dict(parent='minecraft:item/template_spawn_egg'))
for item,pattern,key,unlock in [
    ('hostile_flare',[' S ','PGP',' R '],dict(S='snow_block',P='paper',G='gunpowder',R='redstone'),'minecraft:snow_block'),
    ('eyebrella',['MEM',' S ',' S '],dict(M='phantom_membrane',E='riftstrata:deerclops_eyeball',S='stick'),'riftstrata:deerclops_eyeball')]:
    data('recipes/'+item,dict(type='minecraft:crafting_shaped',pattern=pattern,
        key={k:dict(item=v if ':' in v else 'minecraft:'+v) for k,v in key.items()},result=dict(item='riftstrata:'+item)))
    data('advancements/'+item+'_recipe',dict(criteria=dict(find=dict(trigger='minecraft:inventory_changed',
        conditions=dict(items=[dict(items=[unlock])]))),rewards=dict(recipes=['riftstrata:'+item])))
data('loot_tables/entities/deerclops',dict(type='minecraft:entity',pools=[
    dict(rolls=1,entries=[dict(type='minecraft:item',name=n,functions=[dict(function='minecraft:set_count',count=c)])])
    for n,c in [('riftstrata:deerclops_eyeball',1),('minecraft:beef',8)]]))
data('advancements/long_winter',dict(parent='minecraft:adventure/root',display=dict(
    icon=dict(item='riftstrata:deerclops_eyeball'),title=dict(translate='riftstrata.deer.kill'),
    description=dict(translate='riftstrata.deer.desc'),frame='challenge',show_toast=True,announce_to_chat=True,hidden=True),
    criteria=dict(kill=dict(trigger='minecraft:player_killed_entity',conditions=dict(entity=dict(type='riftstrata:deerclops'))))))
sprite('hostile_flare',[('332339',[(1,26),(20,7),(26,13),(7,31)]),('cc4042',[(5,24),(19,10),(23,14),(9,28)]),
    ('ffad47',[(17,8),(25,6),(30,0),(29,13),(23,15)]),('fff4ad',[(21,9),(27,6),(24,12)])])
eye=[('432938',[(2,14),(7,5),(18,2),(27,7),(30,18),(22,28),(9,27),(3,22)]),
     ('f6e9cd',[(4,14),(8,7),(18,4),(25,9),(28,18),(21,25),(10,24),(5,21)]),
     ('dd9548',[(11,10),(19,7),(24,14),(21,22),(13,22),(9,16)]),
     ('231d2d',[(14,11),(20,11),(20,19),(14,19)]),('ffffff',[(13,10),(16,10),(16,13),(13,13)])]
sprite('deerclops_eyeball',eye)
sprite('eyebrella',[('422e43',[(14,12),(18,12),(18,29),(11,31),(8,26),(13,27),(14,26)]),
    ('693644',[(0,18),(5,8),(15,2),(25,7),(31,18),(22,15),(16,18),(9,15)]),
    ('c26060',[(2,16),(7,9),(15,4),(24,9),(28,15),(17,12)])]+
    [(c,[(x//2+8,y//2+1) for x,y in pts]) for c,pts in eye])
