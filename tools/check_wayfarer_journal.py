"""Check the tracked and, optionally, packaged Wayfarer Journal (#251)."""
import json
import re
import sys
from zipfile import ZipFile

from locale_source import LANGUAGES, apply_contextual_copy, read_locales
from wayfarer_journal import ROOT, FONT_OUTPUT, MANIFEST, OUTPUT, definitions, overview_font

PREFIX = "advancement.riftstrata.guide."
WELCOME = "riftstrata.guide.welcome"
RESOURCE = ROOT / "src/main/resources"
LANG_DIR = "assets/riftstrata"
definitions_by_chapter = definitions()
folder = RESOURCE / OUTPUT
font_source = overview_font()
assert json.loads((RESOURCE / FONT_OUTPUT).read_text(encoding="utf-8")) == font_source
assert {file.stem for file in folder.glob("*.json")} == definitions_by_chapter.keys()
for chapter, expected in definitions_by_chapter.items():
    assert json.loads((folder / f"{chapter}.json").read_text(encoding="utf-8")) == expected, chapter

manifest = json.loads(MANIFEST.read_text(encoding="utf-8"))
assert manifest["rows"] == [
    ["first_tools", "grow_stronger", "signs_in_night"],
    ["first_exploration", "corruption_and_crimson", "echoes_of_deep"],
    ["visitors_in_snow", "shadow_over_peaks", "edge_of_lava_sea"],
    ["far_rift", "lost_court", "where_giants_dwell"],
]
assert len(set(manifest["icons"].values())) == 13
assert manifest["icons"]["start"] == "minecraft:writable_book"
assert {"start", "first_tools", "grow_stronger", "first_exploration"} <= definitions_by_chapter.keys()
keys = {WELCOME}
for chapter, definition in definitions_by_chapter.items():
    assert definition["criteria"] == {"open": {"trigger": "minecraft:impossible"}}
    assert "rewards" not in definition and "requirements" not in definition
    display = definition["display"]
    assert display["title"].get("font") == ("riftstrata:wayfarer_title" if chapter == "start" else None)
    assert not any(display[flag] for flag in ("hidden", "show_toast", "announce_to_chat"))
    keys |= {PREFIX + chapter, PREFIX + chapter + ".desc"}
assert len(keys) == 27
tables = read_locales(RESOURCE / LANG_DIR)
for locale in LANGUAGES:
    authored = {}
    apply_contextual_copy(authored, locale)
    assert {k for k in authored if k.startswith(PREFIX) or k == WELCOME} == keys
    assert {k for k in tables[locale] if k.startswith(PREFIX) or k == WELCOME} == keys
    assert all(tables[locale][k] == authored[k] and authored[k].strip() for k in keys)
    assert authored[WELCOME].count("%s") == 1
    assert not any("%s" in authored[k] for k in keys - {WELCOME})
assert tables["zh_cn"][WELCOME] == "按下 [%s]，查阅《诸界断层·行者手记》。"
title = tables["en_us"][PREFIX + "start"]
assert tables["en_us"][WELCOME] == f"Press [%s] to read §o{title}§r."
java = (ROOT / "src/main/java/dev/riftstrata/progression/FirstJoinGuide.java").read_text(encoding="utf-8")
rows_src = java.split("String[][] ROWS = {", 1)[1].split("};", 1)[0]
java_rows = [re.findall(r'"([a-z_]+)"', line) for line in rows_src.strip().splitlines()]
assert java_rows == manifest["rows"]
assert 'String ROOT = "start"' in java and 'Component.keybind("key.advancements")' in java
if len(sys.argv) > 1:
    assert len(sys.argv) == 2, "optionally pass the production or complete installable JAR"
    with ZipFile(sys.argv[1]) as jar:
        assert jar.namelist().count(FONT_OUTPUT.as_posix()) == 1
        assert json.loads(jar.read(FONT_OUTPUT.as_posix())) == font_source
        guide_prefix = OUTPUT.as_posix() + "/"
        expected_guide = {f"{guide_prefix}{chapter}.json" for chapter in definitions_by_chapter}
        assert set(name for name in jar.namelist() if name.startswith(guide_prefix) and name.endswith(".json")) == expected_guide
        for chapter, expected in definitions_by_chapter.items():
            name = f"{guide_prefix}{chapter}.json"
            assert jar.namelist().count(name) == 1
            assert json.loads(jar.read(name)) == expected, name
        for locale in LANGUAGES:
            name = f"{LANG_DIR}/lang/{locale}.json"
            assert jar.namelist().count(name) == 1
            packed = json.loads(jar.read(name))
            assert {k: packed[k] for k in keys} == {k: tables[locale][k] for k in keys}, name
print("Wayfarer Journal: 54 translations, 13 icons, four linked rows, legacy IDs and silent rewards verified (resources).")
