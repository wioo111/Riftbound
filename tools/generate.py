"""Each boss runs with an isolated UV atlas, bone hierarchy and animation catalog."""
from pathlib import Path
import subprocess, sys, os
from locale_source import read_locales

tools = Path(__file__).resolve().parent
# Fail before running any child if a tracked translation map is unreadable.
read_locales(tools.parent / "src/main/resources/assets/riftstrata")
env = dict(os.environ, PYTHONPATH=str(tools), PYTHONDONTWRITEBYTECODE="1", PYTHONUTF8="1")
from resource_generation_transaction import resource_transaction

def generate():
    for module in sorted((tools/'bosses').glob('*.py')) + [tools/'survival.py', tools/'progression.py', tools/'generate_magic_cast_art.py', tools/'arrivals.py', tools/'wayfarer_journal.py',
            tools/'wildlife_assets.py',tools/'long_night_creatures.py',tools/'wild_relics.py',tools/'long_night_e_assets.py',tools/'long_night_f_assets.py',
            tools/'generate_wild_weapons.py',tools/'regenerate_immersion_specials.py',tools/'sync_wild_resources.py',
            tools/'regenerate_wilderness_world.py',tools/'generate_long_night_villages.py']:
        subprocess.run([sys.executable,str(module)],env=env,check=True)
    subprocess.run([sys.executable,str(tools/'generate_lighthouse_repair_cue.py'),'--write'],env=env,check=True)

    # Each crafts generator owns its resource fragment, then central locale integration is applied.
    subprocess.run([sys.executable,str(tools/'generate_crafts_1.py')],env=env,check=True)
    subprocess.run([sys.executable,str(tools/'crafts_2.py')],env=env,check=True)
    subprocess.run([sys.executable,str(tools/'generate_crafts_stonework.py')],env=env,check=True)
    subprocess.run([sys.executable,str(tools/'crafts_4_assets.py')],env=env,check=True)
    subprocess.run([sys.executable,str(tools/'generate_crafts_archaeology.py'),'--write'],env=env,check=True)
    subprocess.run([sys.executable,str(tools/"world/abyss_wreck_pocket.py")],env=env,check=True)
    subprocess.run([sys.executable,str(tools/"world/abyss_districts.py")],env=env,check=True)
    subprocess.run([sys.executable,str(tools/"world/large_wreck.py")],env=env,check=True)
    subprocess.run([sys.executable,str(tools/'crafts_9.py')],env=env,check=True)
    subprocess.run([sys.executable,str(tools/'crafts5.py')],env=env,check=True)
    subprocess.run([sys.executable,str(tools/'crafts_smithing.py')],env=env,check=True)
    subprocess.run([sys.executable,str(tools/'generate_crafts_7.py')],env=env,check=True)
    subprocess.run([sys.executable,str(tools/'sync_crafts_resources.py')],env=env,check=True)

    # #68 exact existing dungeon room geometry; final idempotent overlay after loot/craft sources.
    subprocess.run([sys.executable,str(tools/'generate_dungeon_room_variants.py'),'--apply'],env=env,check=True)

    # Player-tested route reward layer; never edits vanilla tables or world state.
    subprocess.run([sys.executable,str(tools/"exploration_reward_loot.py"),"--apply"],env=env,check=True)

    # Exact published Badlands production reward overlay.
    subprocess.run([sys.executable,str(tools/"generate_badlands_production.py")],env=env,check=True)
    subprocess.run([sys.executable,str(tools/"sync_badlands_production_sounds.py")],env=env,check=True)
    subprocess.run([sys.executable,str(tools/"generate_badlands_rewards.py")],env=env,check=True)

    # Restore exact adaptive routing only after legacy generators have completed.
    subprocess.run([sys.executable,str(tools/"generate_corruption_complex.py"),"--write"],env=env,check=True)
    subprocess.run([sys.executable,str(tools/"generate_far_rift_village_district.py"),"--write"],env=env,check=True)
    subprocess.run([sys.executable,str(tools/"generate_far_rift_realm.py"),"--write"],env=env,check=True)
    subprocess.run([sys.executable,str(tools/"generate_lost_village_production.py"),"--write"],env=env,check=True)
    subprocess.run([sys.executable,str(tools/"generate_realm_mining_network.py"),"--write"],env=env,check=True)
    subprocess.run([sys.executable,str(tools/"generate_crimson_complex.py")],env=env,check=True)
    subprocess.run([sys.executable,str(tools/"generate_realm_royal_court.py"),"--write"],env=env,check=True)
    subprocess.run([sys.executable,str(tools/"world/forest_hunting_camp.py")],env=env,check=True)
    subprocess.run([sys.executable,str(tools/"check_recovery_structure_wiring.py"),"--apply"],env=env,check=True)

if __name__=="__main__":
    with resource_transaction(tools.parent / "src/main/resources"):
        generate()
