"""Run the original-palette Court Palace side-passage generator via mapped Forge Java 17."""
import argparse
from pathlib import Path
import subprocess

p = argparse.ArgumentParser(description=__doc__)
p.add_argument("source", type=Path)
p.add_argument("new_output", type=Path)
p.add_argument("--classpath", required=True)
p.add_argument("--java", default="java")
a = p.parse_args()
if a.new_output.exists() or a.source.resolve() == a.new_output.resolve():
    p.error("A new output file is required")
helper = Path(__file__).with_name("OpenCourtSidePassage.java")
subprocess.run([a.java, "--class-path", a.classpath, str(helper),
                str(a.source), str(a.new_output)], check=True, timeout=65)

