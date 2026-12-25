"""Run the Ancient CLI against a disposable copy; no Forge or repo writes."""
import gzip
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

REPO = Path(__file__).resolve().parents[2]
DATA = Path("src/main/resources/data/riftstrata")
POOL = Path("worldgen/template_pool/ancient")
STRUCTURES = Path("structures/ancient")


class AncientGeneratorTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.data = self.root / DATA
        shutil.copytree(REPO / DATA, self.data)
        script = self.root / "tools/generate_ancient.py"
        script.parent.mkdir()
        # The standalone generator now composes these reviewed helper modules.
        for name in ("generate_ancient.py", "exploration_reward_loot.py", "ancient_reading_nook.py",
                     "generate_crafts_archaeology.py", "wild_dungeon_loot.py"):
            shutil.copyfile(REPO / "tools" / name, script.parent / name)
        self.script = script

    def snapshot(self):
        return {p.relative_to(self.data): hashlib.sha256(p.read_bytes()).hexdigest()
                for p in self.data.rglob("*") if p.is_file()}

    def cli(self, *args, ok=True):
        run = subprocess.run([sys.executable, str(self.script), *args],
                             cwd=self.root, capture_output=True, text=True, timeout=20)
        self.assertEqual(run.returncode == 0, ok, run.stdout + run.stderr)
        return run.stdout + run.stderr

    def locations(self, name):
        rows = json.loads((self.data / POOL / f"{name}.json").read_text())["elements"]
        return [row["element"]["location"].removeprefix("riftstrata:ancient/") for row in rows]

    def test_clean_and_idempotent(self):
        original = self.snapshot()
        for args in ((), ("--write",), ("--write",)):
            self.assertIn("36 generator-owned assets; 0 updated", self.cli(*args))
            self.assertEqual(self.snapshot(), original)
        self.assertEqual(self.locations("start"), ["waystation_living_railway"])
        self.assertEqual(self.locations("works"),
                         ["rail_station", "mechanical_forge", "cells", "facility_warehouse_works"])
        self.assertEqual(self.locations("city"), ["library", "tomb", "lower_court_cache", "library_reading_nook"])
        city = json.loads((self.data / POOL / "city.json").read_text())["elements"]
        self.assertEqual([row["weight"] for row in city], [2, 3, 3, 1])
        for name in ("power", "storage", "quarters"):
            self.assertEqual(self.locations(f"living_{name}"), [f"living_{name}"])

    def test_rebuild_owned_assets_without_touching_external_assets(self):
        original = self.snapshot()
        for name in ("start", "works", "city", "living_storage"):
            (self.data / POOL / f"{name}.json").unlink()
        for name in ("waystation", "waystation_railway", "waystation_living_railway", "living_storage"):
            (self.data / STRUCTURES / f"{name}.nbt").unlink()
        incomplete = self.snapshot()
        self.cli(ok=False)
        self.assertEqual(self.snapshot(), incomplete)
        self.assertIn("8 updated", self.cli("--write"))
        rebuilt = self.snapshot()
        self.assertEqual(rebuilt.keys(), original.keys())
        for path, sha in original.items():
            if path in incomplete or path.suffix != ".nbt":
                self.assertEqual(sha, rebuilt[path])
            else:
                self.assertEqual(gzip.decompress((REPO / DATA / path).read_bytes()),
                                 gzip.decompress((self.data / path).read_bytes()))
        fixed = self.snapshot()
        self.assertIn("0 updated", self.cli("--write"))
        self.assertEqual(self.snapshot(), fixed)

    def test_missing_or_corrupt_authored_input_fails_before_any_writes(self):
        cache = self.data / STRUCTURES / "lower_court_cache.nbt"
        works = self.data / STRUCTURES / "facility_warehouse_works.nbt"
        cache.unlink()
        (self.data / POOL / "start.json").unlink()
        before = self.snapshot()
        self.assertIn("lower_court_cache.nbt", self.cli("--write", ok=False))
        self.assertEqual(self.snapshot(), before)
        shutil.copyfile(REPO / DATA / STRUCTURES / cache.name, cache)
        works.write_bytes(gzip.compress(b"\x0a\x00\x00", mtime=0))
        before = self.snapshot()
        self.assertIn("facility_warehouse_works.nbt", self.cli("--write", ok=False))
        self.assertEqual(self.snapshot(), before)


    def test_wrong_well_formed_and_header_only_inputs(self):
        for name, other in (("lower_court_cache", "lower_court"),
                            ("facility_warehouse_works", "rail_station")):
            target = self.data / STRUCTURES / (name + ".nbt")
            original = target.read_bytes()
            fake = gzip.compress(bytes.fromhex("0a000000"), mtime=0)
            other_nbt = (self.data / STRUCTURES / (other + ".nbt")).read_bytes()
            for content in (other_nbt, fake):
                with self.subTest(name=name, bytes=len(content)):
                    target.write_bytes(content)
                    start = self.data / POOL / "start.json"
                    start.write_text("{}")
                    before = self.snapshot()
                    output = self.cli("--write", ok=False)
                    self.assertIn(name + ".nbt", output)
                    self.assertIn("does not match the reviewed template", output)
                    self.assertEqual(self.snapshot(), before)
            target.write_bytes(original)

    def test_authored_template_recompression_is_accepted_and_preserved(self):
        for name in ("facility_warehouse_works", "lower_court_cache"):
            asset = self.data / STRUCTURES / f"{name}.nbt"
            original = asset.read_bytes()
            variant = gzip.compress(gzip.decompress(original), compresslevel=1, mtime=9)
            self.assertNotEqual(variant, original)
            asset.write_bytes(variant)
        snapshot = self.snapshot()
        self.assertIn("0 updated", self.cli("--write"))
        self.assertEqual(snapshot, self.snapshot())


if __name__ == "__main__":
    unittest.main()
