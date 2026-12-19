"""Each boss runs with an isolated UV atlas, bone hierarchy and animation catalog."""
from pathlib import Path
import subprocess, sys, os
tools = Path(__file__).resolve().parent
env = dict(os.environ, PYTHONPATH=str(tools), PYTHONDONTWRITEBYTECODE="1", PYTHONUTF8="1")
for module in sorted((tools/'bosses').glob('*.py')) + [tools/'survival.py', tools/'progression.py', tools/'arrivals.py']:
    subprocess.run([sys.executable,str(module)],env=env,check=True)
