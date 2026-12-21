"""Run Riftstrata's production build checks or recheck versioned combat logs."""

import argparse
import os
from pathlib import Path
import shutil
import stat
import subprocess
import sys
from tempfile import TemporaryDirectory


ROOT = Path(__file__).resolve().parents[1]
LOCAL = ROOT / ".local"


def check(tree, script, *args):
    subprocess.run(
        [sys.executable, str(tree / "tools" / script), *map(str, args)],
        cwd=tree,
        check=True,
    )


def verify_build():
    env = os.environ.copy()
    env.setdefault("GRADLE_USER_HOME", str(LOCAL / "cache"))
    wrapper = ROOT / ("gradlew.bat" if os.name == "nt" else "gradlew")
    subprocess.run([str(wrapper), "build"], cwd=ROOT, env=env, check=True)

    properties = dict(
        line.split("=", 1)
        for line in (ROOT / "gradle.properties").read_text(encoding="utf-8").splitlines()
        if "=" in line and not line.lstrip().startswith("#")
    )
    jar = ROOT / "build" / "libs" / f"{properties['mod_id']}-{properties['mod_version']}.jar"
    check(ROOT, "check_production_inputs.py", ROOT / "build" / "classes" / "java" / "main", jar)
    LOCAL.mkdir(exist_ok=True)
    # check.py regenerates resources. Keep the developer's working copy untouched.
    with TemporaryDirectory(prefix="boss-check-", dir=LOCAL) as temporary:
        tree = Path(temporary)
        for path in ("tools", "src/main/java", "src/main/resources"):
            shutil.copytree(ROOT / path, tree / path, ignore=shutil.ignore_patterns("__pycache__"))
        if (ROOT / "art").is_dir():
            shutil.copytree(ROOT / "art", tree / "art")
        shutil.copy2(ROOT / "gradle.properties", tree)
        check(tree, "check.py", jar)
        check(tree, "check_progression.py", jar)
        check(tree, "check_wayfarer_journal.py", jar)
        check(tree, "check_deer.py")
        check(tree, "check_moon.py", jar)


HISTORY_REVISION = "9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088"
HISTORY_RUNNER_BLOB = "cefb86a1f97cb8a56617e78498137353bf253e977cff8437d39fddfae29b1f7e"


def verify_history(archive_root):
    """Use the historical scripts and inputs as a unit, without copying them to main."""
    try:
        root = archive_root.resolve(strict=True)
        git_env = {k: v for k, v in os.environ.items() if not k.upper().startswith("GIT_")}

        def git(*args):
            return subprocess.check_output(
                ["git", "-C", str(root), *args], env=git_env, text=True, stderr=subprocess.DEVNULL,
            ).strip()
        if Path(git("rev-parse", "--show-toplevel")).resolve() != root:
            raise ValueError("path must be the historic checkout root")
        if git("rev-parse", "HEAD") != HISTORY_REVISION:
            raise ValueError("checkout does not match the frozen history revision")
        tracked = subprocess.check_output(
            ["git", "-C", str(root), "ls-files", "-v", "-z", "--cached"],
            env=git_env, stderr=subprocess.DEVNULL,
        )
        checked = set()
        for entry in tracked.split(b"\0"):
            if not entry:
                continue
            flag, separator, raw_path = entry.partition(b" ")
            if not separator or len(flag) != 1 or not raw_path:
                raise ValueError("could not verify historic index entries")
            if flag == b"S" or flag.islower():
                raise ValueError("historic index hides tracked files")
            path = root
            for part in os.fsdecode(raw_path).split("/"):
                if part in ("", ".", ".."):
                    raise ValueError("invalid path in historic index")
                path = path / part
                if path in checked:
                    continue
                details = path.lstat()
                if stat.S_ISLNK(details.st_mode) or (
                    getattr(details, "st_file_attributes", 0)
                    & stat.FILE_ATTRIBUTE_REPARSE_POINT
                ):
                    raise ValueError("historic tracked path uses a symlink or junction")
                checked.add(path)
        if git("status", "--porcelain=v1", "--untracked-files=all", "--ignored=matching"):
            raise ValueError("historic checkout is not clean")
        if git("hash-object", "--path=tools/verify_bosses.py", "tools/verify_bosses.py") != HISTORY_RUNNER_BLOB:
            raise ValueError("historic runner does not match the archived blob")
        runner = root / "tools" / "verify_bosses.py"
    except (OSError, subprocess.CalledProcessError, ValueError) as error:
        raise ValueError(f"cannot use archive: {error}") from error
    print(f"Rechecking logs from {HISTORY_REVISION}. This does not run the current game build.", flush=True)
    env = {**os.environ, "PYTHONDONTWRITEBYTECODE": "1"}
    # Use dependencies installed for the chosen Python (the original checks need Pillow).
    # Do not pick up an unrelated PYTHONPATH from the current development workspace.
    env.pop("PYTHONPATH", None)
    subprocess.run([sys.executable, "-B", str(runner), "history"], cwd=root, env=env, check=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("mode", choices=("build", "history"))
    parser.add_argument("--archive-root", type=Path, help="clean checkout of the frozen combat evidence")
    args = parser.parse_args()
    if args.mode == "history" and args.archive_root is None:
        parser.error(f"history needs --archive-root pointing to a clean checkout of {HISTORY_REVISION}")
    if args.mode == "build" and args.archive_root is not None:
        parser.error("--archive-root applies only to history")
    try:
        if args.mode == "build":
            verify_build()
        else:
            verify_history(args.archive_root)
    except subprocess.CalledProcessError as error:
        return error.returncode
    except ValueError as error:
        parser.exit(2, f"{error}\n")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
