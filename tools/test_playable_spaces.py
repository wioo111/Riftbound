"""Regression checks for dispatch and layout comparison. No Minecraft installation needed."""
import json
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

import check_playable_spaces as workflow


class DispatchTests(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        for path in workflow.FILES:
            (self.root / path).parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(workflow.ROOT / path, self.root / path)
        self.version, self.docs = workflow.load_workflow(workflow.ROOT)

    def run_tool(self, *args):
        return subprocess.run(
            [sys.executable, str(self.root / "tools/check_playable_spaces.py"), *args],
            cwd=self.root / "tools", encoding="utf-8", capture_output=True,
        )

    def test_full_text_from_worker_directory(self):
        result = self.run_tool("--expect", self.version, "--show")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn(f"workflow_sha256={self.version}", result.stdout)
        for path in workflow.READING:
            self.assertIn(self.docs[path], result.stdout)

    def test_crlf_bom_and_unrelated_code(self):
        for path in workflow.FILES:
            (self.root / path).write_bytes(self.docs[path].replace("\n", "\r\n").encode("utf-8-sig"))
        (self.root / "another_file").write_text("branch-specific code", encoding="utf-8")
        result = self.run_tool("--expect", self.version)
        self.assertEqual(result.returncode, 0, result.stderr)

    def test_drift_in_each_file_is_visible(self):
        for path in workflow.FILES:
            with self.subTest(path=path):
                copy = self.root / path
                copy.write_text(self.docs[path] + "\n# local edit\n", encoding="utf-8")
                self.assertNotEqual(self.run_tool("--expect", self.version).returncode, 0)
                copy.write_text(self.docs[path], encoding="utf-8")

    def test_missing_empty_and_unlinked(self):
        ref = self.root / workflow.READING[-1]
        ref.unlink()
        self.assertNotEqual(self.run_tool().returncode, 0)
        ref.touch()
        self.assertNotEqual(self.run_tool().returncode, 0)
        shutil.copyfile(workflow.ROOT / workflow.READING[-1], ref)
        (self.root / "AGENTS.md").write_text("missing links", encoding="utf-8")
        self.assertNotEqual(self.run_tool().returncode, 0)

    def test_layout_tool(self):
        script = self.root / workflow.WORKFLOW / "scripts/compare_layouts.py"
        masks = self.root / "layout.json"
        examples = {
            "original": [["####", "#..#", "#..#"]],
            "rotated": [["###", "..#", "..#", "###"]],
            "mirrored": [["#..#", "#..#", "####"]],
            "expanded": [["........", "########", "##....##", "##....##"]],
            "closed": [["####", "#..#", "####"]],
        }
        masks.write_text(json.dumps(examples), encoding="utf-8")
        cmd = [sys.executable, str(script), str(masks)]
        groups = json.loads(subprocess.check_output(cmd, encoding="utf-8"))["candidates"]
        self.assertEqual(len(groups), 1)
        self.assertEqual({row["name"] for row in groups[0]}, set(examples) - {"closed"})
        masks.write_text('{"a":[["#"]],"a":[["."]]}', encoding="utf-8")
        self.assertNotEqual(subprocess.run(cmd, capture_output=True).returncode, 0)


if __name__ == "__main__":
    unittest.main()
