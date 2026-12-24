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

# Discover the original namespace from the pinned commit, without restoring it into main.
PIN_PATHS=git("ls-tree","-r","--name-only",PIN).decode("utf-8").splitlines()
old_roots={p.split("/")[4] for p in PIN_PATHS if p.startswith("src/main/resources/data/") and p.endswith("/recipes/amethyst_staff.json") and "/advancements/" not in p}
assert len(old_roots)==1
OLD_NAMESPACE=next(iter(old_roots))
def old_path(path):
    return path.relative_to(ROOT).as_posix().replace("/riftstrata/",f"/{OLD_NAMESPACE}/")
def base(path):
    return git("show",f"{PIN}:{old_path(path)}").replace(OLD_NAMESPACE.encode(),b"riftstrata")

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
        files = git("ls-tree", "-r", "--name-only", PIN, "--", old_path(directory))
        return [ROOT / name.replace(f"/{OLD_NAMESPACE}/","/riftstrata/") for name in files.decode("utf-8").splitlines() if name.endswith(".json")]

    recipes = {p.stem: p for p in pinned_json(DATA / "recipes")}
    loot = pinned_json(DATA / "loot_tables")
    assert len(recipes) == 13 and len(loot) == 10
    for path in [*recipes.values(), *loot]:
        assert load(path) == json.loads(base(path)), path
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
        # #261 deliberately separates concise descriptions from the shared
        # numeric mana/cooldown component, preventing old duplicate formatting.
        for k in ("amethyst_staff", "starlight_staff", "rift_wing", "iris_focus"):
            line = values[f"item.riftstrata.{k}.hint"]
            assert line.strip() and "%" not in line, (lang, k, line)
        assert values["riftstrata.progression.spell_cost"].count("%s")==2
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
    # #261 changed PlayerProgression insufficient-mana feedback intentionally.
    # Verify the current life/mana limits and real consumption contract, and
    # retain the exact archived unchanged classes that were not redesigned.
    from check_survival_unlocks import growth_contract
    growth_contract()
    assert 'Component.translatable("riftstrata.progression.spell_cost",' in spell
    # MagicBrewing retains the original exact archived source. Rimeblade has one
    # independently native A/B-verified #65 presentation-only change; don't
    # require the obsolete trace to pass through a physical wall.
    p = SRC / "progression/MagicBrewing.java"
    assert p.read_bytes().replace(b"\r\n", b"\n") == base(p).replace(b"\r\n", b"\n"), p
    p = SRC / "Rimeblade.java"
    rel = p.relative_to(ROOT).as_posix()
    trace_pin = "73d108578fcd817bcb4f306a25ec2a45d9bebd0158dd51353a4a4cbc33e9b285"
    normalized = lambda value: value.replace(b"\r\n", b"\n")
    original = normalized(base(p))
    prior = normalized(git("show", f"{trace_pin}^:{rel}"))
    clipped = normalized(git("show", f"{trace_pin}:{rel}"))
    assert original == prior, "Rimeblade #65 preimage must equal the original archived source"
    assert normalized(p.read_bytes()) == clipped, "Rimeblade must equal the reviewed #65 source"

    # Independently invert ONLY the approved presentation change. This keeps
    # damage cone/LOS, damage values, mana, cooldowns, wear, sounds and all
    # remaining source precisely pinned to the original contract.
    old_trace = b"""            for (int i=1; i<=reach; i++) {
                var pos = player.getEyePosition().add(aim.scale(i));
"""
    safe_trace = b"""            // Particles are a forward trace, not a second area-of-effect calculation.
            // Stop its centers at the first physical obstruction; the existing damage cone and
            // individual target visibility remain authoritative and are otherwise unchanged.
            var traceStart = player.getEyePosition();
            var traceEnd = traceStart.add(aim.scale(reach));
            var traceHit = server.clip(new ClipContext(traceStart,traceEnd,
                ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player));
            double traceDistance = traceHit.getType() == net.minecraft.world.phys.HitResult.Type.MISS
                ? reach : traceStart.distanceTo(traceHit.getLocation());
            for (int i=1; i<=reach && i<traceDistance+1.0E-7; i++) {
                var pos = traceStart.add(aim.scale(i));
"""
    clip_import = b"import net.minecraft.world.level.ClipContext;\n"
    assert clipped.count(safe_trace) == 1 and clipped.count(clip_import) == 1
    assert clipped.replace(safe_trace, old_trace).replace(clip_import, b"") == original
    print("PASS: 13 unchanged recipes and unlock paths, 10 unchanged loot tables, 23 hints in each locale, "
          "source mode/compatibility checks. Live Forge verification remains separate.")

if __name__ == "__main__":
    verify()
