"""Run Riftstrata's production build checks or recheck versioned combat logs."""

import argparse
import os
from pathlib import Path
import shutil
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
        check(tree, "check_deer.py")
        check(tree, "check_moon.py", jar)


def verify_history():
    for version in ("v0.2.0", "v0.3.0", "v0.3.1"):
        evidence = ROOT / "evidence" / version
        print(f"Historical Guardian evidence: {version}", flush=True)
        check(ROOT, "check_encounter.py", evidence / "suite.log", evidence / "reload.log")
    print("Historical Rift Ray evidence: v0.3.0", flush=True)
    check(ROOT, "check_ray.py", ROOT / "evidence" / "v0.3.0")
    print("Historical Rift Wave evidence: v0.3.1", flush=True)
    check(ROOT, "check_waves.py")
    print("Historical aerial pursuit evidence: v0.4.0-dev", flush=True)
    check(ROOT, "check_aerial.py")
    print("Historical Eye evidence: v0.4.0", flush=True)
    check(ROOT, "check_eye.py")
    print("Historical Eater evidence: v0.5.0", flush=True)
    check(ROOT, "check_worm.py")
    print("Deerclops architecture evidence: v0.6.0-dev", flush=True)
    check(ROOT, "check_deer.py", "--architecture-log", ROOT / "evidence" / "v0.6.0-dev" / "architecture.log")
    print("Historical Deerclops combat evidence: v0.6.0", flush=True)
    check(ROOT, "check_deer.py", "--client")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("mode", choices=("build", "history"))
    args = parser.parse_args()
    try:
        if args.mode == "build":
            verify_build()
        else:
            verify_history()
    except subprocess.CalledProcessError as error:
        return error.returncode
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
