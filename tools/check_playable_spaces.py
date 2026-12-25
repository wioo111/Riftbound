"""Read the complete local instructions and compare their version across worktrees.

This checks files only. It does not evaluate a level or certify that anyone read it.
"""
import argparse
import hashlib
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
WORKFLOW = Path(".agents/skills/design-playable-spaces")
READING = (
    Path("AGENTS.md"),
    WORKFLOW / "SKILL.md",
    WORKFLOW / "references/structure.md",
    WORKFLOW / "references/review.md",
)
FILES = (*READING, WORKFLOW / "scripts/compare_layouts.py", Path("tools/check_playable_spaces.py"))


def load_workflow(root):
    # Use the files actually seen by the thread, including local edits.
    # Universal newlines keep equivalent Windows and Unix checkouts comparable.
    contents = {}
    digest = hashlib.sha256()
    for path in FILES:
        value = (root / path).read_text(encoding="utf-8-sig")
        if not value.strip():
            raise ValueError(f"空文件 {path.as_posix()}")
        contents[path] = value
        for field in (path.as_posix(), value):
            data = field.encode("utf-8")
            digest.update(len(data).to_bytes(8, "big"))
            digest.update(data)
    for path in READING[1:]:
        if f"({path.as_posix()})" not in contents[READING[0]]:
            raise ValueError(f"AGENTS.md 缺少必读入口 {path.as_posix()}")
    return digest.hexdigest(), contents


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--expect", help="Super 提供的规范指纹，使用完整 SHA-256")
    parser.add_argument("--show", action="store_true", help="输出根规范、完整流程和两份参考文档")
    args = parser.parse_args()
    try:
        version, contents = load_workflow(ROOT)
    except (OSError, ValueError) as exc:
        parser.exit(1, f"无法核对工作流 — {exc}\n")
    print(f"workflow_sha256={version}")
    if args.expect is not None and args.expect.lower() != version:
        parser.exit(1, "规范版本与 Super 指定的版本不同，请核对工作树和本地改动。\n")
    if args.show:
        for path in READING:
            print(f"\n=== {path.as_posix()} ===\n")
            print(contents[path])


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    sys.stderr.reconfigure(encoding="utf-8")
    main()
