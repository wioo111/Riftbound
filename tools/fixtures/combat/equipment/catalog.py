"""Source audit; generates explicitly unmeasured F1/F2 rows. Native registry comparison required."""
from pathlib import Path
import argparse, csv, hashlib, json, re, subprocess
# id, source, category, raw before/after attribute or effect, attack speed, timing, cooldown, reach,
# resource, durability/maintenance, distinctive role, related vanilla comparison
ROWS='''rimeblade|Rimeblade.java|melee + cone|diamond constructor 4→5; cone 7→8; enhanced 10→12|1.5/s|full cooldown vs right click; sneak-enhanced|100/120t|7/10 cone; LOS|0/35 MP; standard melee no MP|diamond tier 1561; 2/3 cone wear; native repair|slow II cone .65/.42 aim dot|diamond/netherite sword
nameless_dagger|world/wildweapons/WildWeaponItems.java|melee|iron constructor 2→3|2.2/s|full cooldown|native|native melee|none|iron 250; native repair|behind dot<=-.65, .28 capped 2|iron/diamond sword
ash_oath_sword|world/wildweapons/WildWeaponItems.java|melee|iron constructor 3→5|1.6/s|full cooldown|native|native melee|none|iron 250; native repair|HP<=30%, .25 bonus capped 2|iron/diamond sword
funeral_bell_axe|world/wildweapons/WildWeaponItems.java|melee/tool|iron constructor 6→7|.9/s|full charge primary only|pulse70t|native melee; pulse R2.7|none|iron 250; native repair|knockback max6 and lure|iron/diamond axe
 gravedigger_shovel|world/wildweapons/WildWeaponItems.java|melee/tool|iron constructor 1.5→2.5|1/s|full cooldown|native|native melee|none|iron 250; native repair|undead .30 bonus capped2; .35 knockback|iron/diamond shovel/sword
pale_hunter_bow|world/wildweapons/WildWeaponItems.java|bow|new arrow base +.75 only once|vanilla|20t full charge|native|vanilla speed/trajectory|arrow; special never infinite|340; native bow repair|upper physical hit or exposed guard glow65t|vanilla bow
nightwatch_crossbow|world/wildweapons/WildWeaponItems.java|crossbow|new volley arrow base +.65 only once|vanilla|native25t base charge; Quick Charge|opener60t|vanilla speed and multishot spread|arrow/firework; volley native|390; native crossbow repair|unaware opener .35 capped3, shared per volley|vanilla crossbow
amethyst_staff|progression/SpellItem.java|bolt staff|4→6 base|cast cadence|instant|12t|speed1.15; life22t; gravity .018|5 MP|160; mending/native repair audit|single hit; leech optional|bow
starlight_staff|progression/SpellItem.java|bolt staff|7→11 base|cast cadence|instant|20t|speed1.6; life27t; gravity .005|12 MP|230; mending/native repair audit|splash45% max3 LOS radius1.65|bow
prism_lance|DestroyerContent.java|instant ray spell|11.5→14 base; indirectMagic|cast cadence|instant|27t|24-block loaded ray + physical occlusion|14 MP|420; charged_prism repairs84; mending audit|ranged instant line; no projectile flight|bow/crossbow
 deep_well_staff|world/wildweapons/WildWeaponItems.java|control staff|no damage, pull .72/.12 scaled resist|cast cadence|instant|80t|7 LOS; cone dot>=.62|12 MP|210; mending/native repair audit|up to4 eligible small mobs, no vehicles|fishing/control no HP equivalence
silverlight_arrow|world/wildweapons/WildWeaponItems.java|ammunition|spectral bonus .40 capped3; normal otherwise|launcher|launcher|launcher|launcher|one; Infinity explicitly denied|projectile recovery rules|spirit-specific|ordinary arrow
armor_piercing_arrow|world/wildweapons/WildWeaponItems.java|ammunition|recover up to25% armor absorption; bounded increase 40% or4|launcher|launcher|launcher|launcher|one; Infinity denied|projectile recovery rules|unexposed armor only, no armor bypass|ordinary arrow
ringing_arrow|world/wildweapons/WildWeaponItems.java|ammunition|native damage; one lure impact|launcher|launcher|one cue per projectile|launcher|one; Infinity denied|projectile recovery rules|sound/lure persists rang flag|ordinary arrow
holy_salt_bottle|world/wildweapons/WildWeaponItems.java|throwable support|no direct damage|native use|instant|no item cooldown in use|2.5 radius + LOS|one; craft/brewing remainder not on throw|one-use|spectral target reset, push .6/.22, slow45t lvl2|splash potion
corrosion_bottle|world/wildweapons/WildWeaponItems.java|throwable support|armor multiply -20%|native use|instant|no item cooldown in use|2.5 radius + LOS|one|one-use|100t armor corrosion on armor>0 eligible mobs|splash potion
frost_bottle|world/crafts/rites/CovenantItems.java|throwable support|slow60t lvl1|native use|instant|no item cooldown in use|2.5 radius; LOS|one|one-use|crowd movement; no direct HP|splash slowness
rift_wing|progression/SpellItem.java|mobility|horizontal1.15 + up .22|cast cadence|airborne only|90t|player motion|20 MP|180;1/use|one until landing/water and valid flight rules|jumping potion
iris_focus|progression/SpellItem.java|vision|glowing80t enemies; sneak night vision1200t|cast cadence|instant|160t vision pulse; sneak1800t|22 radius|25 MP pulse; sneak free|160;1/use|sneak refuses existing equal or longer effect|night vision potion
night_iris|NightIris.java|vision|night vision1200t|instant|instant|1800t native item|self|0 MP|no wear; max stack1|early night exploration|night vision potion
lunar_ward|moon/MoonContent.java|defense spell|resistance I 80t|instant|instant|180t|self|12 MP|188;1/use|rejects existing resistance|resistance potion / shield
misdirection_focus|brain/BrainContent.java|evasion|safe horizontal blink .5×8 probes|cast cadence|instant|80t|1–4 LOS/collision/free liquid and supported destination|8 MP|128;1/use|sneak reverse teleport; refusal no cost|ender pearl
abyssal_focus|wyrm/AbyssalFocus.java|evasion|velocity1.55+.04|cast cadence|underwater only|72t|6 checked steps×.45|20 MP|192;1/use|submerged clear loaded space, no collision|riptide trident
 gel_hopper|kingslime/KingSlimeContent.java|evasion|up .80; horizontal .54|instant|ground; no water/lava/passenger|65t|self impulse|none|120;1/use|one fall dmg multiplier .40 within42t same dimension|jump/feather falling
 eyebrella|DeerEncounter.java|defense item|freeze tick0; Speed I rain45t refreshed20t|equipped tick|selected or offhand|none|self|offhand slot or main|no wear|weather/frost protection|leather armor/speed
blind_eye|world/relics/RelicEvents.java|offhand relic|moving enemies sense radius10, blindness26t|every40t crouched|crouch|40t|10 LOS max6|offhand occupied|no wear|vision benefit with blindness penalty|night vision/potion
ash_pocket_watch|world/relics/RelicEvents.java|offhand relic|speed +32% first80t; attack -25% next120t|automatic|HP<=30%|1200t persisted|self|offhand|no wear|emergency retreat; shared persisted cooldown|swiftness potion
hunter_finger|world/relics/RelicEvents.java|offhand relic|upper hit projectile×1.25; melee×.85|on hit|upper 2/3 actual box|none|projectile path|offhand|no wear|precision vs melee tradeoff|power / sharpness
silent_copper_bell|world/relics/WildRelics.java|offhand relic|noise×.5; speed×.85|continuous|held|none|local native sound listeners|offhand|no wear|stealth at movement cost|sneak
 drowned_heart|world/relics/RelicEvents.java|offhand relic|every4t restore air; rest HOLD food>=7|continuous|submerged and resting|none|self|food .32 exhaustion20t rest; land .15/20t|no wear|breathing vs hunger|respiration / water breathing
rift_featherbone|world/relics/WildRelics.java|offhand relic|gravity×.65; knockback×1.25|continuous|held|none|self|offhand|no wear|fall control but knockback risk|slow falling
blood_rosary|world/relics/RelicEvents.java|offhand relic|+2 HP per valid melee kill; hunger heal×.5|on kill|credited living enemy|100t persisted|native melee|offhand|no wear|recovery tradeoff|regeneration
old_king_seal|world/relics/RelicEvents.java|offhand relic|boss ×1.20; ordinary hostile ×.85|on hit|eligible source|none|damage source|offhand|no wear|boss specialization|strength
miners_lamp|world/relics/RelicEvents.java|offhand relic|night vision260t; can attract light sensitive foe|every20t underground|no sky|none|9 enemy scan; local spark north|offhand|no wear|light drawback|torch/night vision
star_fragment|world/relics/WildRelics.java|offhand relic|mana regen×1.35; maxHP×.8|continuous|selected offhand|none|self|offhand|no wear|magic sustain / health|regen potion
iron_coffin_nail|world/relics/WildRelics.java|offhand relic|armor +3; KB resist+.20; attack speed×.82|continuous|held|none|self|offhand|no wear|armor tradeoff|shield/armor
hollow_mask|world/relics/RelicEvents.java|offhand relic|spirit aggro range×.55; other Enemy damage×1.15|automatic|held|none|target range|offhand|no wear|spirit stealth / injury|shield
ward_candle|world/crafts/rites/WardCandle.java|placed defense|spirit deterrent; not wearable|world event|lit and local|100t pulse;1200t burn/1200t rest|8-block local radius|placed item|candle behavior|spirit deterrent|torch
charged_prism|world/storm/StormItems.java|equipment maintenance|repair84 Prism Lance damage; no direct damage|instant|sneak main and damaged lance offhand|none|self|one prism|one-use|no cost on full/absent lance|Mending/repair
life_crystal|progression/CrystalItem.java|growth|native maximum HP +2 up to40|use|cap|native|self|consumed|one-use|permanent existing progression|golden apple comparison not permanent
mana_crystal|progression/CrystalItem.java|growth|base MP +20 through200|use|cap|native|self|consumed|one-use|existing mana system|no vanilla MP
star_apple|world/crafts/CraftFoods.java|combat consumable|restore12 MP if not sick; sickness100t|eating|ordinary food|sickness100t|self|one apple|consumed|mana support|apple
 gel_pudding|world/crafts/CraftFoods.java|combat consumable|jump boost400t|eating|ordinary food|none|self|one bowl|bowl returned|mobility|jump potion
abyss_fish_soup|world/crafts/CraftFoods.java|combat consumable|water breathing900t|eating|ordinary food|none|self|one bowl|bowl returned|water survival|water breathing potion
crab_chowder|world/crafts/CraftFoods.java|combat consumable|regen II100t|eating|ordinary food|none|self|one bowl|bowl returned|recovery|regen potion
honey_venison|world/crafts/CraftFoods.java|combat consumable|remove poison|eating|ordinary food|none|self|one food|consumed|antidote|honey bottle
glowberry_jam|world/crafts/CraftFoods.java|combat consumable|night vision600t|eating|ordinary food|none|self|one food|bottle returned|vision|night vision potion
baked_glow_berries|world/crafts/CraftFoods.java|combat consumable|night vision200t|eating|ordinary food|none|self|one food|consumed|brief vision|night vision potion'''
FIELDS=['01_id','02_obtain','03_phase','04_cost','05_attributes_before_after','06_server_actual_damage','07_speed','08_charge_reload','09_cooldown','10_range_trajectory','11_accuracy','12_dps10_dps30','13_kill_time','14_ammo_mana','15_wear_repair','16_ability','17_vanilla_control','18_native_before_after','source','category']
def all_rows():
    out=[]
    for row in ROWS.splitlines():
        n,source,cat,values,speed,charge,wait,range_,ammo,wear,ability,ref=row.strip().split('|');out.append((n,source,cat,values,speed,charge,wait,range_,ammo,wear,ability,ref))
    return out

BOSS_MATS={"glacier_heart":"Froststone Guardian","deerclops_eyeball":"Deerclops","destroyer_prism":"Destroyer","eidolon_scale":"Eidolon Wyrm","luminite_shard":"Moon Lord","neural_tissue":"Brain of Cthulhu","rift_fin":"Rift Ray","night_iris":"Eye of Cthulhu"}
def phase_for(name,refs):
    if name=="frost_bottle":return "Cauldron powder snow + glass bottle, or actual cold ruins chest; no boss gate"
    if name=="charged_prism":return "Destroyer defeated or verified local thunder production path; durability maintenance"
    if name=="life_crystal":return "natural cave stone/actual treasure; growth, no boss gate"
    recipes=refs['recipe'];found=sorted({boss for k,boss in BOSS_MATS.items() if 'riftstrata:'+k+'"' in json.dumps(recipes)})
    if found:return "requires materials from "+', '.join(found)+"; may also obtain via other listed routes"
    entities=[p.split('/')[-1].removesuffix('.json')for p in refs['loot']if '/entities/'in p]
    if entities:return "native entity loot "+', '.join(sorted(set(entities)))+"; alternative routes in 02"
    chest=[p for p in refs['loot']if '/chests/'in p]
    if chest and recipes:return "production or exploration; exact ingredient and loot routes in 02"
    if chest:return "exploration chest; no enforced boss milestone; actual reachability must be proven"
    if recipes:return "normal crafting/food or existing progression; no mandatory boss material found"
    return "special source trace needed; not closed"

def generate(root,dest):
    java=root/'src/main/java/dev/riftstrata';data=root/'src/main/resources/data/riftstrata';lang=json.loads((root/'src/main/resources/assets/riftstrata/lang/en_us.json').read_text());zh=json.loads((root/'src/main/resources/assets/riftstrata/lang/zh_cn.json').read_text()); rows=all_rows();ids={r[0]for r in rows};assert len(ids)==len(rows)
    refs={k:{'recipe':[],'loot':[]}for k in ids}
    for p in data.rglob('*.json'):
        if p.relative_to(data).parts[0] not in ('recipes','loot_tables'):continue
        raw=json.loads(p.read_text());rel=p.relative_to(data).as_posix()
        if rel.startswith('recipes/'):
            val=raw.get('result');val=val.get('item')if isinstance(val,dict) else val
            if isinstance(val,str) and val.startswith('riftstrata:')and val[11:]in ids:refs[val[11:]]['recipe'].append({'file':rel,'input':{k:v for k,v in raw.items()if k in ('ingredients','ingredient','key','pattern','base','template','addition')},'result':raw.get('result')})
        else:
            def scan(v):
                if isinstance(v,dict):
                    if v.get('type')=='minecraft:item'and str(v.get('name','')).startswith('riftstrata:')and v['name'][11:]in ids:refs[v['name'][11:]]['loot'].append(rel)
                    for w in v.values():scan(w)
                elif isinstance(v,list):
                    for w in v:scan(w)
            scan(raw)
    # Source rules refer to these item classes, supporting property-based native registry scan.
    src='\n'.join(p.read_text()for p in java.rglob('*.java')); assert 'new ArmorItem(' not in src and not re.search(r'extends\s+ArmorItem\b',src),'new armor detected; re-audit'
    result=[]
    for n,path,cat,val,speed,charge,cool,rr,ammo,wear,ability,bench in rows:
        assert (java/path).is_file(),path; key='item.riftstrata.'+n;assert key in lang and key in zh or 'block.riftstrata.'+n in lang,'untranslated '+n
        ob=refs[n]; obtain=json.dumps(ob,ensure_ascii=False,sort_keys=True,separators=(',',':')); stage=phase_for(n,ob)
        cost='recipe ingredients in 02; loot pool and encounter travel in 02; actual cost untimed' if ob['loot']or ob['recipe'] else 'source special interaction/conditional drop: separate trace required'
        result.append([f'riftstrata:{n}',obtain,stage,cost,val,'UNMEASURED',speed,charge,cool,rr,'UNMEASURED','UNMEASURED','UNMEASURED',ammo,wear,ability,bench,'UNMEASURED',path,cat])
    with dest.open('x',newline='')as f:w=csv.writer(f,lineterminator="\n");w.writerow(FIELDS);w.writerows(result)
    facts={'rows':len(rows),'recipesMapped':sum(bool(v['recipe'])for v in refs.values()),'lootMapped':sum(bool(v['loot'])for v in refs.values()),'unresolvedSource':sorted(k for k,v in refs.items()if not(v['recipe']or v['loot'])),'sourceCommit':subprocess.check_output(['git','rev-parse','HEAD'],cwd=root,text=True).strip(),'catalogSHA':hashlib.sha256(dest.read_bytes()).hexdigest(),'scope':'source audit, runtime registry difference and native metrics pending'}
    with dest.with_suffix('.origin.json').open('x')as f:json.dump(facts,f,ensure_ascii=False,indent=2,sort_keys=True)
    print(json.dumps(facts,ensure_ascii=False))
if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--source',type=Path,required=True);p.add_argument('--out',type=Path,required=True);a=p.parse_args();generate(a.source,a.out)
