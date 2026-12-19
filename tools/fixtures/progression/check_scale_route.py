"""Real Forge client test: first Shadow Scale pickup -> unlocked Mechanical Worm -> crafting.

Run only with an opt-in progression QA client in a disposable flat world.
Requires no recipes granted by commands. Fixture supplies items; it does not certify
a command-free Eater victory or a natural encounter.
"""
import argparse
from combat_journal import INSTANCE_LOCK, exclusive
import runpy
from pathlib import Path

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("instance", type=Path)
    parser.add_argument("--record", action="store_true", help="Record the actual test framebuffer only")
    args = parser.parse_args()
    fixture = runpy.run_path(str(Path(__file__).with_name("probe_control.py")))
    probe = fixture["Probe"](args.instance)
    with exclusive(probe.path.resolve() / INSTANCE_LOCK):
        probe.wait_for_login()
        probe.command("difficulty normal", "gamerule doMobSpawning false", "time set 1000",
                      "gamemode survival Dev", "clear Dev",
                      "recipe take Dev riftbound:mechanical_worm",
                      "recipe take Dev riftbound:scale_diamond",
                      "advancement revoke Dev only riftbound:mechanical_worm_recipe",
                      "advancement revoke Dev only riftbound:scale_recipe",
                      "tp Dev .5 120 .5 0 24")
        probe.pause(1.0)
        probe.command("fill -2 119 -2 2 119 3 minecraft:stone",
                      "fill -2 120 -2 2 123 3 minecraft:air",
                      "setblock 0 120 2 minecraft:crafting_table", "tp Dev .5 120 .5 0 24")
        probe.expect("execute if block 0 120 2 minecraft:crafting_table", 1)
        probe.expect("execute unless entity @a[name=Dev,advancements={riftbound:mechanical_worm_recipe=true}]", 1)
        if args.record:
            probe.input("record_start")
        probe.command('summon minecraft:item .5 120.1 .5 {Item:{id:"riftbound:shadow_scale",Count:1b}}')
        probe.eventually("clear Dev riftbound:shadow_scale 0", 1)
        probe.expect("execute if entity @a[name=Dev,advancements={riftbound:mechanical_worm_recipe=true}]", 1)
        probe.expect("execute if entity @a[name=Dev,advancements={riftbound:scale_recipe=true}]", 1)
        probe.command("give Dev minecraft:iron_ingot 2", "give Dev minecraft:redstone 2")
        probe.input("use")
        probe.pause(.7)
        probe.input("craft mechanical_worm")
        probe.pause(.7)
        if args.record:
            probe.pause(1.2)
        probe.input("take")
        probe.pause(.7)
        probe.input("close")
        probe.expect("clear Dev riftbound:mechanical_worm 0", 1)
        probe.expect("clear Dev riftbound:shadow_scale 0", 0)
        probe.expect("clear Dev minecraft:iron_ingot 0", 0)
        probe.expect("clear Dev minecraft:redstone 0", 0)
        if args.record:
            probe.input("record_stop")
        print("forge pickup/unlock/craft: PASS", flush=True)

if __name__ == "__main__":
    main()
