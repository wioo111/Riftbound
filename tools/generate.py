"""Each boss runs with an isolated UV atlas, bone hierarchy and animation catalog."""
from pathlib import Path
import subprocess, sys, os
tools = Path(__file__).resolve().parent
env = dict(os.environ, PYTHONPATH=str(tools), PYTHONDONTWRITEBYTECODE="1", PYTHONUTF8="1")
living_sources = [
    tools/'generate_crag_burrower.py', tools/'generate_corrosion_wing.py',
    tools/'generate_blood_sac_crawler.py', tools/'generate_crimson_hunter.py',
    tools/'world/lantern_jelly.py', tools/'world/abyss_stalker.py', tools/'world/wreck_hermit.py',
    tools/'living/copper_sentinel.py', tools/'living/ruin_scavenger.py',
]
for module in sorted((tools/'bosses').glob('*.py')) + [
    tools/'survival.py', tools/'progression.py', tools/'arrivals.py',
] + living_sources:
    subprocess.run([sys.executable,str(module)],env=env,check=True)
