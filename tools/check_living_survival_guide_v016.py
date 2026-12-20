"""Source-only contract check. Run: python3 -B tools/check_living_survival_guide_v016.py."""
import json
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "src/main/java/dev/riftstrata"
LANG = ROOT / "src/main/resources/assets/riftstrata/lang"

def section(name, start, end):
    return (JAVA / name).read_text(encoding="utf8").split(start, 1)[1].split(end, 1)[0]

class GuideContract(unittest.TestCase):
    def test_ritual_failures_are_actionable_in_both_languages(self):
        mechanical = section("DestroyerContent.java", "class MechanicalWorm", "class PrismLance")
        sigil = section("moon/MoonContent.java", "class Sigil", "class Ward")
        names = re.findall(r'fail\(player,\s*stack,\s*"([^"]+)"\)', mechanical)
        expected = {
            "ritual.overworld", "destroyer.wait_night", "ritual.non_peaceful", "ritual.stand",
            "destroyer.near", "destroyer.open_sky", "destroyer.stand_lamp", "destroyer.power_lamp",
            "ritual.wait_for_chunks", "destroyer.face_inward", "destroyer.above_bottom", "destroyer.retry",
        }
        self.assertEqual({f"riftstrata.{key}" for key in expected}, set(names))
        moon = re.findall(r'fail\(player,\s*stack,\s*"([^"]+)"\)', sigil)
        self.assertEqual({"go_end", "non_peaceful", "stand_obsidian", "altar_unloaded", "add_purpur", "near", "land_on_altar", "retry"}, set(moon))
        keys = names + ["riftstrata.moon." + key for key in moon]
        for lang in ("en_us", "zh_cn"):
            table = json.loads((LANG / f"{lang}.json").read_text(encoding="utf8"))
            for key in keys:
                with self.subTest(lang=lang, key=key):
                    self.assertTrue(table[key].strip())
                    self.assertNotEqual(table[key], key)

    def test_ritual_consumption_is_after_accepted_add(self):
        mechanical = section("DestroyerContent.java", "class MechanicalWorm", "class PrismLance")
        commit = section("world/ResonantItem.java", "protected void commit(", "\n    }")
        self.assertRegex(commit, r"if\s*\(\s*!player.getAbilities\(\).instabuild\s*\)\s*stack.shrink\(1\);")
        self.assertEqual(1, mechanical.count("commit(player,stack)"))
        self.assertNotRegex(mechanical, r"stack\.(shrink|setCount|hurtAndBreak)\(")
        self.assertRegex(mechanical, r'if\s*\(\s*!level.addFreshEntity\(boss\)\)\s*return fail\(player,stack,"riftstrata.destroyer.retry"\);\s*commit\(player,stack\);')
        sigil = section("moon/MoonContent.java", "class Sigil", "class Ward")
        self.assertEqual(1, len(re.findall(r"stack\.(shrink|setCount|hurtAndBreak)\(", sigil)))
        self.assertRegex(sigil, r"if\s*\(\s*!world.addFreshEntity\(boss\)\) continue;\s*if\s*\(!player.getAbilities\(\).instabuild\) stack.shrink\(1\);")
        for body in (mechanical, section("moon/MoonContent.java", "static InteractionResultHolder<ItemStack> fail", "class Sigil")):
            fail = body.split(" fail(Player", 1)[-1]
            self.assertIn("InteractionResultHolder.fail(stack)", fail)
            self.assertNotRegex(fail, r"stack\.(shrink|setCount|hurtAndBreak)\(")

    def test_arrival_guide_matches_registered_durations(self):
        guide = (ROOT / "docs/world/living-survival-guide-v016.md").read_text(encoding="utf8")
        guide = guide.split("### 不用召唤物也可能遇见", 1)[0]
        self.assertEqual(10, len(re.findall(r"^\| .*→.* 秒 \|$", guide, re.M)))
        source = (JAVA / "Riftstrata.java").read_text(encoding="utf8")
        seconds = re.findall(r"Arrival\.Response\.\w+, \(\) -> [\w.]+, (\d+)\);", source)
        self.assertEqual(seconds, re.findall(r"^\| .*→.* (\d+) 秒 \|$", guide, re.M))

if __name__ == "__main__":
    unittest.main()
