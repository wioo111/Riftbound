"""Issue #261: audit tracked bilingual strings and actual visible references."""
from pathlib import Path
import json
import re
import subprocess
from collections import Counter

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "src/main/java/dev/riftstrata"
ASSETS = ROOT / "src/main/resources/assets/riftstrata"
DATA = ROOT / "src/main/resources/data/riftstrata"
BASE = "ed6bf2472698832cfc18b580b308000ab779adbdd2707fdd3a1ba558fceb2c46"
PLACEHOLDER = re.compile(r"%(?:\d+\$)?[sdif]|%%")

def unique(pairs):
    d = {}
    for k, v in pairs:
        if k in d:
            raise ValueError(f"Duplicate JSON key {k}")
        d[k] = v
    return d

def load(path):
    return json.loads(path.read_text(encoding="utf8"), object_pairs_hook=unique)

def group(key):
    if ".guide." in key:
        return "journal"
    if key.startswith("subtitles."):
        return "subtitle"
    if key.startswith("item."):
        return "item hint" if ".hint" in key or key.endswith((".conditions", ".attune")) else "item name"
    if key.startswith(("block.", "entity.", "biome.", "effect.", "enchantment.", "dimension.")):
        return key.split(".", 1)[0] + " name"
    if key.startswith("advancement.") or key.endswith((".kill", ".desc", ".description")):
        return "advancement"
    if key.startswith("riftstrata.world_event."):
        return "world event"
    return "other feedback/UI"

def main():
    en, zh = (load(ASSETS / f"lang/{locale}.json") for locale in ("en_us", "zh_cn"))
    assert en.keys() == zh.keys(), (en.keys() - zh.keys(), zh.keys() - en.keys())
    # These dedicated Shift renderers split intentional newlines into separate
    # components. No other visible keys can contain control characters.
    relic = load(ROOT / "tools/wild_relics_locales.json")
    weapon = {locale: load(ROOT / f"art/wild_weapons/{locale}.json")
              for locale in ("zh_cn", "en_us")}
    split_content = {locale: {k: v for k, v in relic[locale].items()
                              if k.endswith((".detail1", ".detail2"))}
                     | {k: v for k, v in weapon[locale].items() if k.endswith(".detail")}
                     for locale in ("zh_cn", "en_us")}
    for k in en:
        assert isinstance(zh[k], str) and isinstance(en[k], str) and zh[k].strip() and en[k].strip(), k
        assert PLACEHOLDER.findall(zh[k]) == PLACEHOLDER.findall(en[k]), k
        for locale, val in (("zh_cn",zh[k]),("en_us",en[k])):
            if "\n" in val:
                assert split_content[locale].get(k) == val and all(part.strip() for part in val.split("\n")), k
                val = val.replace("\n", "")
            assert not re.search(r"[\x00-\x1F\uFFFD]", val), k
    for locale, values in (("en_us", en), ("zh_cn", zh)):
        p = f"src/main/resources/assets/riftstrata/lang/{locale}.json"
        old = json.loads(subprocess.check_output(["git", "show", f"{BASE}:{p}"], cwd=ROOT))
        journal = {k: v for k, v in values.items() if ".guide." in k}
        assert len(journal) == 27 and journal == {k: v for k, v in old.items() if ".guide." in k}
        assert not any(old_name in v for v in values.values() for old_name in
                       ("流光鳐翅", "流风鳐翅", "Rift Wings", "朝面向", "配方书："))
    for p in ("src/main/resources/assets/riftstrata/font/wayfarer_title.json",
              "src/main/java/dev/riftstrata/client/FirstJoinGuide.java"):
        # Static font/layout and server guide files are checked by check_wayfarer_journal.py.
        if (ROOT / p).is_file():
            b = subprocess.check_output(["git", "show", f"{BASE}:{p}"], cwd=ROOT)
            assert (ROOT / p).read_bytes().replace(b"\r\n", b"\n") == b.replace(b"\r\n", b"\n"), p
    sources = [(p, p.read_text(encoding="utf8")) for p in JAVA.rglob("*.java")]
    jrefs = {k for _, s in sources for k in re.findall(
        r'Component\.translatable\(\s*"((?:riftstrata|item\.riftstrata)\.[a-z0-9_.]+)"\s*(?=[,)])', s)}
    drefs = {k for p in DATA.rglob("*.json")
             for k in re.findall(r'"translate"\s*:\s*"([^"]+)"', p.read_text(encoding="utf8"))}
    srefs = {v["subtitle"] for v in load(ASSETS / "sounds.json").values() if "subtitle" in v}
    refs = {k for k in (jrefs | drefs | srefs) if "riftstrata." in k}
    assert refs <= zh.keys(), sorted(refs - zh.keys())
    for item, recipe, cls in (("destroyer_prism","prism_lance","DestroyerContent.java"),
                              ("neural_tissue","misdirection_focus","brain/BrainContent.java"),
                              ("eidolon_scale","abyssal_focus","wyrm/WyrmContent.java"),
                              ("luminite_shard","lunar_ward","moon/MoonContent.java")):
        src = (JAVA / cls).read_text(encoding="utf8")
        assert re.search(r'register\("' + item + r'",\s*\(\)\s*->\s*new HintedItem\(', src)
        assert f"item.riftstrata.{item}.hint" in zh
        assert f'"riftstrata:{item}"' in (DATA/"recipes"/f"{recipe}.json").read_text(encoding="utf8")
    for item in ("mechanical_worm", "abyssal_conch"):
        assert all(f"item.riftstrata.{item}.hint_detail_{i}" in zh for i in (2,3,4))
    # Expression matching pins argument count and the cooldown source, not just locale parity.
    spell_cost = "riftstrata.progression.spell_cost"
    actual_calls = [p for p, s in sources if f'Component.translatable("{spell_cost}"' in s]
    assert set(actual_calls) == {JAVA/"DestroyerContent.java", JAVA/"progression/SpellItem.java"}
    assert PLACEHOLDER.findall(zh[spell_cost]) == ["%s", "%s"]
    for f, cost_arg, cooldown_arg in (("DestroyerContent.java", "PlayerProgression.castCost(item, COST)", "Double.toString(COOLDOWN / 20.0)"),
                                     ("progression/SpellItem.java", "PlayerProgression.castCost(stack, spell.cost)", "seconds ==")):
        src = re.sub(r"\s+", " ", (JAVA/f).read_text(encoding="utf8"))
        assert f'Component.translatable("{spell_cost}", {cost_arg}, {cooldown_arg}' in src
    tooltips = (JAVA/"client/SkyLureTooltip.java").read_text(encoding="utf8")
    for item, key in (("rift_wing", "wing_restrictions"), ("iris_focus", "iris_shared_cooldown")):
        assert f'"item.riftstrata.{item}", "riftstrata.progression.{key}"' in tooltips
        assert f"riftstrata.progression.{key}" in zh
    assert 'ITEM_DETAILS.get(item)' in tooltips and 'detail ? itemDetail' in tooltips
    for item in ("mechanical_worm", "abyssal_conch"):
        key = f"item.riftstrata.{item}"
        route = re.search(rf'new Text\("{re.escape(key)}\.hint",\s*"{re.escape(key)}\.hint_detail",\s*List\.of\(([^)]+)\)\)', tooltips)
        assert route and re.findall(r'"([^"]+)"', route[1]) == [f"{key}.hint_detail_{n}" for n in (2, 3, 4)]
    assert 'appendDetails(tooltip, i + 1, copy, line.getStyle())' in tooltips
    assert 'appendDetails(tooltip, tooltip.size(), copy, first.getStyle())' in tooltips
    exact_cost = [p for p,s in sources if 'Component.translatable("riftstrata.progression.insufficient"' in s]
    assert exact_cost == [JAVA/"progression/PlayerProgression.java"]
    wing = (JAVA/"progression/SpellItem.java").read_text(encoding="utf8")
    body = wing[wing.index("public InteractionResultHolder<ItemStack> use("):wing.index("private static String wingRefusal(")]
    assert body.index("isOnCooldown(this)") < body.index("if (spell == Spell.WING)") < body.index("PlayerProgression.cast(")
    assert body.count("displayClientMessage(Component.translatable(refusal), true)") == 1
    assert body.count("() -> PlayerProgression.wingReady(caster)") == 1
    helper = wing[wing.index("private static String wingRefusal("):wing.index("private void launch(")]
    assert helper.index("if (grounded)") < helper.index("ready.getAsBoolean()")
    assert helper.count("ready.getAsBoolean()") == 1
    current_guide = (ROOT/"docs/PLAYER_GUIDE.zh-CN.md").read_text(encoding="utf8")
    assert "所在格上方连续十五格都是水" in current_guide and "所在方块及其正上方十五格" not in current_guide
    wing_keys = re.findall(r'return "(riftstrata\.progression\.wing_[a-z]+)"', wing)
    assert [k.split("_")[-1] for k in wing_keys] == ["mounted", "water", "flying", "ground", "spent"]
    assert set(wing_keys) <= zh.keys()
    print(f"{len(zh)} bilingual pairs; {len(refs)} literal in-mod Java, advancement/data and sound references")
    print("Census:", dict(sorted(Counter(group(k) for k in zh).items())))
    print("Java Component.literal call sites:", sum(s.count("Component.literal(") for _,s in sources))
    print("54 approved journal strings; material tooltip registration and recipe wiring; all passed")
    print("Programmatically formed keys and real rendering remain separate QA checks.")

if __name__ == "__main__":
    main()
