"""Run with python -m unittest discover -s tools/tests -p test_locale_regeneration.py."""
import json
import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[2]
LANG = Path("src/main/resources/assets/riftstrata/lang")
FILES = ("en_us.json", "zh_cn.json")


class LocaleRegenerationTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        shutil.copytree(ROOT / "tools", self.root / "tools")
        shutil.copytree(ROOT / "art", self.root / "art")
        shutil.copytree(ROOT / "src/main/resources", self.root / "src/main/resources")
        # Wilderness composition validates actual Java registry declarations.
        shutil.copytree(ROOT / "src/main/java", self.root / "src/main/java")
        self.paths = [self.root / LANG / lang for lang in FILES]

    def snapshot(self):
        return [path.read_bytes().replace(b"\r\n", b"\n") for path in self.paths]

    def generate(self):
        return subprocess.run(
            [sys.executable, "-B", str(self.root / "tools/generate.py")],
            cwd=self.root, capture_output=True, timeout=90, check=False,
        )

    def test_tracked_locales_byte_stable_twice(self):
        before = self.snapshot()
        for _ in range(2):
            run = self.generate()
            self.assertEqual(run.returncode, 0, run.stderr.decode(errors="replace"))
            self.assertEqual(self.snapshot(), before)

    def test_generated_values_overwrite_stale_but_unknown_values_survive(self):
        originals = [json.loads(raw) for raw in self.snapshot()]
        # One owned key for each of survival, progression and arrivals.
        owned = (
            "entity.riftstrata.froststone_guardian",
            "entity.riftstrata.lantern_jelly",
            "riftstrata.attuned",
            "item.riftstrata.abyssal_conch.hint_detail",
            "item.riftstrata.mechanical_worm.hint_detail",
            "item.riftstrata.abyssal_conch.attune",
            "item.riftstrata.mechanical_worm.attune",
        )
        unknown = "qa.riftstrata.unowned_fixture"
        for path, original in zip(self.paths, originals):
            table = dict(original)
            self.assertNotIn(unknown, table)
            for key in owned:
                self.assertIn(key, table)
                table[key] = "QA stale"
            table[unknown] = "  手写 / retained %1$s\n"
            path.write_text(json.dumps(table, ensure_ascii=False), encoding="utf-8")
        run = self.generate()
        self.assertEqual(run.returncode, 0, run.stderr.decode(errors="replace"))
        for expected, actual in zip(originals, self.snapshot()):
            self.assertEqual(json.loads(actual), {**expected, unknown: "  手写 / retained %1$s\n"})

    def test_corrupt_second_locale_stops_before_any_asset_changes(self):
        for bad, diagnostic in (
            (b'{"dup":"first","dup":"last"}', b"duplicate translation key"),
            (b'{"bad":', b"Expecting value"),
            (b'["invalid root"]', b"string translations"),
            (b'{"bad":7}', b"string translations"),
            (b'{"bad":"\xff"}', b"invalid start byte"),
            (None, b"No such file"),
        ):
            with self.subTest(bad=bad):
                if bad is not None:
                    self.paths[0].write_bytes(bad)  # en_us is parsed second.
                else:
                    self.paths[0].unlink()
                resources = self.root / "src/main/resources"
                before = {p: p.read_bytes() for p in resources.rglob("*") if p.is_file()}
                run = self.generate()
                self.assertNotEqual(run.returncode, 0)
                self.assertIn(diagnostic, run.stderr)
                after = {p: p.read_bytes() for p in resources.rglob("*") if p.is_file()}
                self.assertEqual(after, before)
                self.assertEqual(run.stdout, b"")


if __name__ == "__main__":
    unittest.main()
