"""Check the world-expansion progression delta without starting Forge.

From the repository root: python tools/check_equipment_usability.py
Run in a Git worktree with the pinned baseline present. Live interaction,
world migration, actual visual feedback and frame time require the QA client.
"""
import json
from pathlib import Path
import re
import subprocess

ROOT = Path(__file__).resolve().parents[1]
PIN = "3b7809ec8661e71d15725a96439dbb5930af5e0b55937a0fb8d1eeda8dff5932"
DATA = ROOT / "src/main/resources/data/riftstrata"
SRC = ROOT / "src/main/java/dev/riftstrata"
ASSETS = ROOT / "src/main/resources/assets/riftstrata"
PY = ROOT / "tools"

def git(*args):
    return subprocess.check_output(["git", *args], cwd=ROOT)

def base(path):
    return git("show", f"{PIN}:{path.relative_to(ROOT).as_posix()}")

def load(path):
    def unique(pairs):
        obj = dict(pairs)
        assert len(obj) == len(pairs), f"{path}: duplicate key"
        return obj
    return json.loads(path.read_bytes(), object_pairs_hook=unique)

def java(path):
    return (SRC / path).read_text(encoding="utf-8")

def verify():
    # Keep this audit useful on the later joint-test branch, where newly
    # added Boss drops/recipes may coexist with the original progression.
    def pinned_json(directory):
        files = git("ls-tree", "-r", "--name-only", PIN, "--", directory.relative_to(ROOT).as_posix())
        return [ROOT / name for name in files.decode("utf-8").splitlines() if name.endswith(".json")]

    recipes = {p.stem: p for p in pinned_json(DATA / "recipes")}
    loot = pinned_json(DATA / "loot_tables")
    assert len(recipes) == 13 and len(loot) == 10
    for path in [*recipes.values(), *loot]:
        assert path.read_bytes().replace(b"\r\n", b"\n") == base(path).replace(b"\r\n", b"\n"), path
    unlocks = {name: [] for name in recipes}
    for p in (DATA / "advancements").rglob("*.json"):
        spec = load(p)
        for reward in spec.get("rewards", {}).get("recipes", []):
            if reward.startswith("riftstrata:") and reward.split(":")[1] in unlocks:
                unlocks[reward.split(":")[1]].append(spec)
    assert all(unlocks.values()), unlocks
    starlight, = unlocks["starlight_staff"]
    criteria = starlight["criteria"]
    assert criteria["starter_staff"]["conditions"]["items"] == [{"items": ["riftstrata:amethyst_staff"]}]
    assert set(starlight["requirements"][0]) == {"material", "known", "starter_staff"}
    assert len(starlight["requirements"]) == 1, "Must be OR, not three required triggers"

    wanted = {
        "item.riftstrata." + k + ".hint" for k in (
            "amethyst_staff", "starlight_staff", "rift_wing", "iris_focus",
            "night_iris", "glacier_heart", "rift_fin", "shadow_scale", "deerclops_eyeball",
            "fallen_star", "sky_lure", "suspicious_lens", "worm_food", "hostile_flare", "eyebrella",
        )
    } | {
        "riftstrata.blade.hint", "riftstrata.progression.frost_hint",
        "riftstrata.progression.iris_night", "riftstrata.progression.iris_already_lit",
        "riftstrata.progression.iris_shared_cooldown", "riftstrata.progression.night_iris_upgrade",
        "riftstrata.progression.life_full_hint", "riftstrata.progression.mana_full_hint",
    }
    for lang in ("zh_cn", "en_us"):
        p = ASSETS / "lang" / (lang + ".json")
        values = load(p)
        assert set(json.loads(base(p))) <= values.keys(), lang
        assert wanted <= values.keys(), (lang, wanted - values.keys())
        for k in ("amethyst_staff", "starlight_staff", "rift_wing", "iris_focus"):
            line = values[f"item.riftstrata.{k}.hint"]
            assert line.count("%s") == 1, (lang, k, line)
        assert "25" in values["riftstrata.progression.night_iris_upgrade"]
        assert "0" in values["riftstrata.progression.iris_night"]
        assert "0" in values["riftstrata.blade.hint"]

    # These are source/compatibility gates. The Forge client asserts real cooldown,
    # effects, mana, hand switching and profile persistence separately.
    spell = java("progression/SpellItem.java")
    assert re.search(r"IRIS\(25,\s*160,\s*160\)", spell)
    assert "spell == Spell.IRIS && caster.isCrouching()" in spell
    assert "PlayerProgression.castCost(stack, spell.cost)" in spell
    assert spell.count("PlayerProgression.cast(caster, stack, spell.cost, spell.cooldown)") == 1
    night = spell.split("if (nightVision)", 1)[1].split("} else {", 1)[0]
    assert not re.search(r"cast\(|[Cc]onsumeMana", night)
    assert "MobEffects.NIGHT_VISION" in night and "existing.isInfiniteDuration()" in night
    assert "caster.getCooldowns().addCooldown(this, NIGHT_VISION_COOLDOWN)" in night
    assert spell.index("isOnCooldown(this)") < spell.index("if (nightVision)")
    assert spell.count("stack.hurtAndBreak(1") == 1
    assert spell.index("} else {", spell.index("if (nightVision)")) < spell.index("stack.hurtAndBreak(1")
    for file in ("progression/PlayerProgression.java", "progression/MagicBrewing.java", "Rimeblade.java"):
        p = SRC / file
        assert p.read_bytes().replace(b"\r\n", b"\n") == base(p).replace(b"\r\n", b"\n"), file
    print("PASS: 13 unchanged recipes and unlock paths, 10 unchanged loot tables, 23 hints in each locale, "
          "source mode/compatibility checks. Live Forge verification remains separate.")

if __name__ == "__main__":
    verify()
