"""Exercise the archive entry point against real, isolated Git repositories."""
import importlib.util
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

script = Path(__file__).resolve().parents[1] / "verify_bosses.py"
spec = importlib.util.spec_from_file_location("rift_history_driver", script)
assert spec and spec.loader
mod = importlib.util.module_from_spec(spec)
spec.loader.exec_module(mod)


with TemporaryDirectory(prefix="rift-history-guard-") as temp:
    root = Path(temp) / "archive"
    root.mkdir()
    tools = root / "tools"
    tools.mkdir()
    runner = tools / "verify_bosses.py"
    runner.write_text(
        "import sys\nfrom pathlib import Path\n"
        "assert sys.argv[1:] == ['history']\n"
        "assert Path.cwd() == Path(__file__).resolve().parents[1]\n"
        "assert Path('tools/例 子.py').read_text(encoding='utf-8') == 'witness = 1\\n'\n",
        encoding="utf-8", newline="\n",
    )
    witness = tools / "例 子.py"
    witness.write_text("witness = 1\n", encoding="utf-8", newline="\n")

    def git(*args):
        return subprocess.check_output(
            ["git", "-C", str(root), *args], text=True,
        ).strip()

    git("init", "--quiet")
    git("add", ".")
    git("-c", "user.name=Archive fixture", "-c", "user.email=fixture@example.invalid",
        "-c", "commit.gpgsign=false", "commit", "-qm", "Freeze test inputs")
    mod.HISTORY_REVISION = git("rev-parse", "HEAD")
    mod.HISTORY_RUNNER_BLOB = git("hash-object", "tools/verify_bosses.py")

    def rejects(reason, directory=root):
        try:
            mod.verify_history(directory)
        except ValueError as error:
            assert reason in str(error), str(error)
            print("PASS rejected:", reason)
        else:
            raise AssertionError(f"accepted {reason}")

    mod.verify_history(root)
    print("PASS clean checkout executes its own runner from its own root")
    for flag in ("assume-unchanged", "skip-worktree"):
        git("update-index", "--" + flag, "--", "tools/例 子.py")
        witness.write_text("witness = 2\n", encoding="utf-8", newline="\n")
        assert not git("status", "--porcelain=v1", "--untracked-files=all", "--ignored=matching")
        rejects("historic index hides tracked files")
        git("update-index", "--no-" + flag, "--", "tools/例 子.py")
        witness.write_text("witness = 1\n", encoding="utf-8", newline="\n")

    (root / "extra").write_text("x", encoding="utf-8", newline="\n")
    rejects("historic checkout is not clean")
    (root / "extra").unlink()
    rejects("historic checkout root", tools)

    real_rev = mod.HISTORY_REVISION
    mod.HISTORY_REVISION = "0" * len(real_rev)
    rejects("frozen history revision")
    mod.HISTORY_REVISION = real_rev
    real_blob = mod.HISTORY_RUNNER_BLOB
    mod.HISTORY_RUNNER_BLOB = "0" * len(real_blob)
    rejects("historic runner does not match")
    mod.HISTORY_RUNNER_BLOB = real_blob

    outside = root.parent / "external.py"
    outside.write_text("witness = 1\n", encoding="utf-8", newline="\n")
    witness.unlink()
    try:
        witness.symlink_to(outside)
    except OSError as error:
        print("SKIP OS would not create test symlink:", error)
    else:
        rejects("historic tracked path uses a symlink or junction")
        witness.unlink()
    witness.write_text("witness = 1\n", encoding="utf-8", newline="\n")

    external_tools = root.parent / "external-tools"
    tools.rename(external_tools)
    try:
        try:
            tools.symlink_to(external_tools, target_is_directory=True)
        except OSError as error:
            print("SKIP OS would not create directory symlink:", error)
        else:
            rejects("historic tracked path uses a symlink or junction")
            tools.unlink()
    finally:
        external_tools.rename(tools)

    mod.verify_history(root)
    print("PASS restored clean checkout")
