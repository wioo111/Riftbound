"""Regenerate all independently authored non-wilderness immersion assets.
The ordinary generator invokes this after base art and before locale/sound sync.
Audio masters are retained unless an explicit species audio command is used.
No world save, code, registries, or unrelated model assets are edited."""
from pathlib import Path
import subprocess,sys
from immersion import corrosion_wing
import generate_crag_burrower
import generate_blood_sac_crawler
import generate_wreck_hermit
from immersion_crimson_hunter import generate as crimson_hunter
from immersion_abyss_stalker import generate as abyss_stalker
TOOLS=Path(__file__).resolve().parent
def run(name):subprocess.run([sys.executable,"-B",str(TOOLS/name)],cwd=TOOLS.parent,check=True)
def main():
    # Eight Far Rift rigs and their authored variant overlays.
    run("generate_far_rift_creatures.py")
    # Real additional natural habitat layers, distinct from old spawn files.
    run("generate_crystal_butterfly_habitat.py")
    run("generate_rock_shell_coexistence.py")
    run("generate_blood_sac_crawler_coexistence.py")
    # Independent ancient and aquatic authoring sources.
    run("generate_copper_sentinel_immersion.py")
    run("generate_ruin_scavenger_immersion.py")
    run("generate_lantern_jelly_immersion.py")
    # Independent world wildlife, with audio intentionally not re-encoded.
    generate_crag_burrower.art()
    generate_blood_sac_crawler.art()
    corrosion_wing.model()
    crimson_hunter.generate();crimson_hunter.fragments()
    abyss_stalker.generate();abyss_stalker.fragments()
    for variant in range(6): generate_wreck_hermit.make(variant)
if __name__=="__main__":main()
