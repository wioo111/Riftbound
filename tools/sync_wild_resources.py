from pathlib import Path
import json

from locale_source import LANGUAGES, read_locales, write_locale

ROOT = Path(__file__).resolve().parents[1]
TOOLS = ROOT / "tools"
ASSETS = ROOT / "src/main/resources/assets/riftstrata"

HERMITS = {
    "wood": ("木壳咔哒", "Wooden shell clacks"),
    "copper": ("铜壳轻响", "Copper shell rings"),
    "coral": ("珊瑚壳轻碰", "Coral shell clicks"),
    "claw": ("蟹钳碰响", "Crab claws snap"),
    "feet": ("蟹足沙响", "Crab feet scrape"),
    "hurt": ("寄居蟹受伤", "Hermit crab hurts"),
    "death": ("寄居蟹倒下", "Hermit crab falls"),
}
def hermit_fragment(filename):
    prefix="wreck_hermit_"
    if filename=="sounds.json":
        return {prefix+key:{"subtitle":"subtitles.riftstrata."+prefix+key,
            "sounds":[{"name":"riftstrata:entity/"+prefix+key,"attenuation_distance":12}]}
            for key in HERMITS}
    return {"subtitles.riftstrata."+prefix+key:copy[0 if filename=="zh_cn.json" else 1]
            for key,copy in HERMITS.items()}

def load(path):
    def unique(pairs):
        result = {}
        for key, value in pairs:
            if key in result:
                raise ValueError(f"{path}: duplicate key {key}")
            result[key] = value
        return result
    return json.loads(path.read_text(encoding="utf-8"), object_pairs_hook=unique)

def append(dst, source, ownership, reserved=()):
    for key, value in source.items():
        if key in ownership or key in reserved:
            raise ValueError(f"conflicting wilderness source key: {key}")
        ownership.add(key)
        dst[key] = value

def overlay_species(base, fragment, *, prefix):
    # Overrides must belong to just the authoring species; shared translations
    # and other sources remain subject to strict duplicate/protected-key checks.
    for key,value in fragment.items():
        if not key.startswith(prefix):
            raise ValueError(f"out-of-scope immersion asset: {key}")
        base[key]=value
    return base

def wild_fragment(filename):
    prefix = "wild.red_clad_ghost." if filename == "sounds.json" else "subtitles.riftstrata.wild.red_clad_ghost."
    result=overlay_species(load(TOOLS/"wildlife"/filename), load(TOOLS/"immersion_red_ghost"/filename), prefix=prefix)
    prefix="wild.silent_miner." if filename=="sounds.json" else "subtitles.riftstrata.wild.silent_miner."
    overlay_species(result,load(TOOLS/"immersion_silent_miner_fragments"/filename),prefix=prefix)
    prefix="wild.lampless_watchman." if filename=="sounds.json" else "subtitles.riftstrata.wild.lampless_watchman."
    overlay_species(result,load(TOOLS/"immersion_watchman"/filename),prefix=prefix)
    prefix="wild.iron_mask_prisoner." if filename=="sounds.json" else "subtitles.riftstrata.wild.iron_mask_prisoner."
    overlay_species(result,load(TOOLS/"immersion_iron_prisoner_fragments"/filename),prefix=prefix)
    prefix="wild.bone_stitcher." if filename=="sounds.json" else "subtitles.riftstrata.wild.bone_stitcher."
    overlay_species(result,load(TOOLS/"immersion_bone_stitcher_fragments"/filename),prefix=prefix)
    for cue,pair in {"slither":("Wet writhing","沉湿蠕动"),"vent":("Sacs vent","腐囊泄压")}.items():
        sound=f"wild.acid_beetle.{cue}";key=f"subtitles.riftstrata.{sound}"
        if filename=="sounds.json":result[sound]={"subtitle":key,"sounds":[{"name":f"riftstrata:wild/acid_beetle/{cue}","attenuation_distance":16}]}
        else:result[key]=pair[0 if filename=="en_us.json" else 1]
    prefix="wild.corpse_dog." if filename=="sounds.json" else "subtitles.riftstrata.wild.corpse_dog."
    overlay_species(result,load(ROOT/"art/immersion/corpse_dog"/filename),prefix=prefix)
    prefix="wild.ash_feather_hunter." if filename=="sounds.json" else "subtitles.riftstrata.wild.ash_feather_hunter."
    overlay_species(result,load(ROOT/"art/immersion/ash_feather_hunter"/filename),prefix=prefix)
    for cue,pair in {"drag":("Stone scrapes the ground","石碑拖地"),"chain":("A chain strains","锁链绷紧"),"fall":("A heavy stele falls","巨碑砸地")}.items():
        sound=f"wild.stele_bearer.{cue}";key=f"subtitles.riftstrata.{sound}"
        if filename=="sounds.json":result[sound]={"subtitle":key,"sounds":[f"riftstrata:wild/stele_bearer/{cue}"]}
        else:result[key]=pair[0 if filename=="en_us.json" else 1]
    return result

def night_fragment(filename):
    result=load(TOOLS/"long_night_creatures"/filename)
    for species, folder in (("mimic","living_mimic"),("drowner","immersion_drowner"),("night_hag","immersion_night_hag"),("shriek_wraith","immersion_shrieker")):
        prefix = f"night.{species}." if filename == "sounds.json" else f"subtitles.riftstrata.night.{species}."
        overlay_species(result,load(TOOLS/folder/filename),prefix=prefix)
    for cue,pair in {"howl":("A distant howl","远处狼嗥"),"growl":("Werewolf snarls","狼人低吼"),"scrape":("Claws scrape the ground","狼爪刨土")}.items():
        sound=f"night.werewolf.{cue}"; key=f"subtitles.riftstrata.{sound}"
        if filename=="sounds.json":
            source=f"riftstrata:wild/werewolf/{cue}"
            result[sound]={"subtitle":key,"sounds":[{"name":source,"attenuation_distance":28} if cue=="howl" else source]}
        else:result[key]=pair[0 if filename=="en_us.json" else 1]
    for cue,pair in {"knock":("Coffin knocks from within","棺内闷响"),"creak":("Wooden hinge creaks","木轴吱响"),"splinter":("Wood splinters","棺木崩裂")}.items():
        sound=f"night.coffin_revenant.{cue}";key=f"subtitles.riftstrata.{sound}"
        if filename=="sounds.json":result[sound]={"subtitle":key,"sounds":[f"riftstrata:wild/coffin_revenant/{cue}"]}
        else:result[key]=pair[0 if filename=="en_us.json" else 1]
    for cue,pair in {"drift":("A faint spectral hum","幽风低鸣"),"manifest":("A wraith takes shape","虚灵现形")}.items():
        sound=f"night.wraith.{cue}";key=f"subtitles.riftstrata.{sound}"
        if filename=="sounds.json":result[sound]={"subtitle":key,"sounds":[f"riftstrata:wild/wraith/{cue}"]}
        else:result[key]=pair[0 if filename=="en_us.json" else 1]
    cues={"branch":("A branch snaps","枯枝折裂"),"breath":("Wendigo pants","温迪戈粗喘"),"impact":("Heavy impact","沉重撞响")}
    for cue, pair in cues.items():
        sound=f"night.wendigo.{cue}"
        key=f"subtitles.riftstrata.{sound}"
        if filename=="sounds.json": result[sound]={"subtitle":key,"sounds":[f"riftstrata:wild/wendigo/{cue}"]}
        else: result[key]=pair[0 if filename=="en_us.json" else 1]
    return result

def whale_fragment(filename):
    result={}
    for cue,pair in {"call":("Floating whale calls","浮空鲸长鸣"),"hurt":("Floating whale hurts","浮空鲸受伤"),"death":("Floating whale fades","浮空鲸哀鸣")}.items():
        sound=f"floating_whale_{cue}"; key=f"subtitles.riftstrata.{sound}"
        if filename=="sounds.json":result[sound]={"subtitle":key,"sounds":[f"riftstrata:entity/{sound}"]}
        else:result[key]=pair[0 if filename=="en_us.json" else 1]
    return result

def butterfly_fragment(filename):
    result={}
    for cue,pair in {"wings":("Crystal wings flutter","蝶翼轻振"),"perch":("Crystal wings chime","晶翼轻碰"),"hurt":("Crystal butterfly hurts","晶翼蝶受伤"),"death":("Crystal butterfly fades","晶翼蝶衰落")}.items():
        sound=f"crystal_butterfly_{cue}"; key=f"subtitles.riftstrata.{sound}"
        if filename=="sounds.json":result[sound]={"subtitle":key,"sounds":[f"riftstrata:entity/{sound}"]}
        else:result[key]=pair[0 if filename=="en_us.json" else 1]
    return result

def rock_shell_fragment(filename):
    result={}
    for cue,pair in {"scrape":("Stone plates scrape","岩甲摩擦"),"pebbles":("Pebbles tumble","碎砾滚落"),"hurt":("Rock shell hurts","岩壳兽受伤"),"death":("Carapace settles","岩甲沉落")}.items():
        sound=f"rock_shell_{cue}";key=f"subtitles.riftstrata.{sound}"
        if filename=="sounds.json":result[sound]={"subtitle":key,"sounds":[f"riftstrata:entity/{sound}"]}
        else:result[key]=pair[0 if filename=="en_us.json" else 1]
    return result

def crag_fragment(filename):
    result={}
    for cue,pair in {"dig":("Earth scrapes","噬土闷响"),"emerge":("Rock breaks through","碎岩破土"),"warn":("Crag burrower readies","裂岩潜虫蓄势"),"hurt":("Crag burrower hurts","裂岩潜虫受伤"),"death":("Crag burrower falls","裂岩潜虫倒下")}.items():
        sound=f"crag_burrower_{cue}";key=f"subtitles.riftstrata.{sound}"
        if filename=="sounds.json":result[sound]={"subtitle":key,"sounds":[f"riftstrata:entity/{sound}"]}
        else:result[key]=pair[0 if filename=="en_us.json" else 1]
    return result

def corrosion_wing_fragment(filename):
    result={}
    for cue,pair in {"membrane":("Torn membranes flap","破翼拍响"),"drip":("An acid drop hisses","酸滴嘶响")}.items():
        sound=f"wild.corrosion_wing.{cue}";key=f"subtitles.riftstrata.{sound}"
        if filename=="sounds.json":result[sound]={"subtitle":key,"sounds":[f"riftstrata:wild/corrosion_wing/{cue}"]}
        else:result[key]=pair[0 if filename=="en_us.json" else 1]
    return result

def blood_sac_fragment(filename):
    result={}
    for cue,pair in {"pulse":("Sac pulses","囊体搏动"),"feet":("Small feet scrape","细足擦地"),"tense":("Sac contracts","血囊紧缩"),"forage":("Crawler forages","爬虫觅食"),"hurt":("Blood sac crawler hurts","血囊爬虫受伤"),"death":("Blood sac collapses","血囊破落")}.items():
        sound=f"blood_sac_crawler_{cue}";key=f"subtitles.riftstrata.{sound}"
        if filename=="sounds.json":result[sound]={"subtitle":key,"sounds":[f"riftstrata:entity/{sound}"]}
        else:result[key]=pair[0 if filename=="en_us.json" else 1]
    return result

def main():
    locales = read_locales(ASSETS)
    protected = load(TOOLS / "contextual_copy.json")
    relic = load(TOOLS / "wild_relics_locales.json")
    sounds_path = ASSETS / "sounds.json"
    sounds = load(sounds_path)
    wildlife = TOOLS / "wildlife"
    story_path = TOOLS / "wild_story_sound_fragment.json"
    story = load(story_path) if story_path.is_file() else {}
    ambience = load(TOOLS / "long_night_h_ambience.json")
    magic = ROOT / "art/magic_cast_presentation"
    all_keys = []
    for language in LANGUAGES:
        keys = set()
        fragments = [
            wild_fragment(language + ".json"),
            night_fragment(language + ".json"),
            whale_fragment(language + ".json"),
            butterfly_fragment(language + ".json"),
            rock_shell_fragment(language + ".json"),
            crag_fragment(language + ".json"),
            corrosion_wing_fragment(language + ".json"),
            blood_sac_fragment(language + ".json"),
            hermit_fragment(language + ".json"),
            load(TOOLS/"immersion_crimson_hunter"/(language + ".json")),
            load(ROOT/"art/immersion/lantern_jelly"/(language + ".json")),
            load(TOOLS/"immersion_abyss_stalker"/(language + ".json")),
            load(ROOT/"art/immersion/copper_sentinel"/(language + ".json")),
            load(ROOT/"art/immersion/ruin_scavenger"/(language + ".json")),
            load(ROOT / "art/immersion/lost_sentinel" / (language + ".json")),
            load(TOOLS / "immersion_star_deer_fragments" / (language + ".json")),
            load(TOOLS / "immersion_rift_hound_fragments" / (language + ".json")),
            load(TOOLS / "immersion_void_eel_fragments" / (language + ".json")),
            load(ROOT / "art/immersion/court_guard" / (language + ".json")),
            load(TOOLS / "long_night_trail_translations.json")[language],
            load(TOOLS / "long_night_e_locales.json")[language],
            load(TOOLS / "long_night_f_locales.json")[language],
            load(ROOT / "art/wayfinding" / (language + ".json")),
            relic[language],
            load(ROOT / "art/wild_weapons" / (language + ".json")),
            story.get(language, {}),
            ambience[language],
        ]
        if (magic / (language + ".json")).is_file():
            fragments.append(load(magic / (language + ".json")))
        for fragment in fragments:
            if any(not isinstance(value, str) or not value.strip() for value in fragment.values()):
                raise ValueError(f"invalid {language} wilderness copy")
            append(locales[language], fragment, keys, protected)
        all_keys.append(keys)
    if all_keys[0] != all_keys[1]:
        raise ValueError("Chinese and English wilderness keys differ")
    soundkeys = set()
    append(sounds, wild_fragment("sounds.json"), soundkeys)
    append(sounds, night_fragment("sounds.json"), soundkeys)
    append(sounds, whale_fragment("sounds.json"), soundkeys)
    append(sounds, butterfly_fragment("sounds.json"), soundkeys)
    append(sounds, rock_shell_fragment("sounds.json"), soundkeys)
    append(sounds, crag_fragment("sounds.json"), soundkeys)
    append(sounds, corrosion_wing_fragment("sounds.json"), soundkeys)
    append(sounds, blood_sac_fragment("sounds.json"), soundkeys)
    append(sounds, hermit_fragment("sounds.json"), soundkeys)
    append(sounds,load(TOOLS/"immersion_crimson_hunter"/"sounds.json"),soundkeys)
    append(sounds,load(ROOT/"art/immersion/lantern_jelly"/"sounds.json"),soundkeys)
    append(sounds,load(TOOLS/"immersion_abyss_stalker"/"sounds.json"),soundkeys)
    append(sounds, load(ROOT/"art/immersion/copper_sentinel"/"sounds.json"), soundkeys)
    append(sounds, load(ROOT/"art/immersion/ruin_scavenger"/"sounds.json"), soundkeys)
    append(sounds, load(ROOT/"art/immersion/lost_sentinel"/"sounds.json"), soundkeys)
    append(sounds, load(TOOLS/"immersion_star_deer_fragments"/"sounds.json"), soundkeys)
    append(sounds, load(TOOLS/"immersion_rift_hound_fragments"/"sounds.json"), soundkeys)
    append(sounds, load(TOOLS/"immersion_void_eel_fragments"/"sounds.json"), soundkeys)
    append(sounds, load(ROOT/"art/immersion/court_guard"/"sounds.json"), soundkeys)
    append(sounds, load(TOOLS / "long_night_e_sounds.json"), soundkeys)
    append(sounds, story.get("sounds", {}), soundkeys)
    append(sounds, ambience["sounds"], soundkeys)
    missing = {sounds[key].get("subtitle") for key in soundkeys} - all_keys[0]
    if missing:
        raise ValueError(f"untranslated wilderness sound subtitles: {sorted(missing)}")
    for language in LANGUAGES:
        write_locale(ASSETS, language, locales[language])
    sounds_path.write_text(json.dumps(sounds, ensure_ascii=False, indent=2) + "\n",
                           encoding="utf-8", newline="\n")
    print(f"Wilderness: {len(all_keys[0])} bilingual keys, {len(soundkeys)} sound definitions")

if __name__ == "__main__":
    main()

