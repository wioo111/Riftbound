"""Run the assisted Guardian-to-Rimeblade stage on a marked Forge client."""
import argparse
from pathlib import Path
from time import sleep, monotonic
import re

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("instance", type=Path)
parser.add_argument("--wait-for", type=Path, help="Optional completion marker written by the preceding route")
args = parser.parse_args()
root = args.instance
assert (root / "riftstrata-progression-test").is_file()
log = root / "probe-console.log"

def content():
    data = log.read_bytes()
    codec = "utf-16" if data.startswith(b"\xff\xfe") else "utf-8"
    return data.decode(codec, errors="ignore")

def wait(test, timeout=190):
    deadline = monotonic() + timeout
    while monotonic() < deadline:
        if value := test():
            return value
        sleep(.08)
    raise TimeoutError(log)

def send(*lines):
    f = root / "progression.input"
    wait(lambda: not f.exists(), 15)
    stage = f.with_suffix(".next")
    stage.write_text("\n".join(lines) + "\n")
    stage.replace(f)
    wait(lambda: not f.exists(), 15)

def cmd(*commands):
    send(*["cmd " + c for c in commands])
    sleep(.45)

def result(command):
    count = len(re.findall(re.escape(command), content()))
    cmd(command)
    return int(wait(lambda: (re.findall(r"PROGRESSION_PROBE command=(\d+) " + re.escape(command), content()) or [None])[-1]
                    if len(re.findall(re.escape(command), content())) > count else None, 10))

if args.wait_for:
    wait(args.wait_for.exists, 255)
    assert args.wait_for.read_text().strip() == "0"
cmd("difficulty normal", "time set 18000", "kill @e[tag=route_target]",
    "tp Dev .5 120 .5 0 30",
    "spawnpoint Dev 0 120 0", "item replace entity Dev hotbar.0 with riftstrata:frost_sigil")
for slot, piece in (("feet", "boots"), ("legs", "leggings"), ("chest", "chestplate"), ("head", "helmet")):
    cmd(f'item replace entity Dev armor.{slot} with minecraft:diamond_{piece}{{Enchantments:[{{id:"minecraft:protection",lvl:4s}}]}}')
send("select 0")
sleep(.25)
send("use")
sleep(2)
assert result("execute if entity @e[type=riftstrata:froststone_guardian]") == 1
print("Guardian summoned by Frost Sigil", flush=True)
cmd("tp Dev .5 120 -3.5 0 0")
send("select 7")
for i in range(4):
    send("use")
    sleep(.9)
print("Combat with crafted staff", flush=True)
cmd("data get entity @e[type=riftstrata:froststone_guardian,limit=1] Health")
# Scripted finishing blow keeps the recorded segment bounded.
for i in range(4):
    cmd("damage @e[type=riftstrata:froststone_guardian,limit=1,sort=nearest] 1000 minecraft:player_attack by Dev")
    sleep(.8)
    if result("execute unless entity @e[type=riftstrata:froststone_guardian]") == 1:
        break
sleep(2)
cmd('execute at @e[type=minecraft:item,nbt={Item:{id:"riftstrata:glacier_heart"}},limit=1] run tp Dev ~ ~ ~')
assert result("clear Dev riftstrata:glacier_heart 0") == 1
cmd("tp Dev .5 120 .5 0 20", "setblock 0 120 2 minecraft:crafting_table", "give Dev minecraft:diamond")
send("select 0", "use")
sleep(.6)
send("craft rimeblade")
sleep(.6)
send("take")
sleep(.6)
send("close")
assert result("clear Dev riftstrata:rimeblade 0") == 1
cmd("setblock 0 120 2 minecraft:air", "tp Dev .5 120 .5 0 0", 'summon minecraft:husk .5 120 6.5 {NoAI:1b,Tags:["rime_target"]}')
slot = next(i for i in range(8, -1, -1) if result(
    f'execute if data entity Dev Inventory[{{Slot:{i}b,id:"riftstrata:rimeblade"}}]') == 1)
send("select " + str(slot))
sleep(2)
send("measure before_enhanced_frostwind", "hold_sneak_on")
sleep(.45)
send("use")
sleep(.4)
send("measure after_enhanced_frostwind", "hold_sneak_off")
cmd("data get entity @e[tag=rime_target,limit=1] Health")
print("Crafted Rimeblade and exercised empowered frostwind", flush=True)
