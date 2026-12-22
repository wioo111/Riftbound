"""Exercise all player-archive path guards without building or shipping a package."""
from io import BytesIO
from pathlib import Path
import sys
from zipfile import ZipFile
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from check_expansion_inventory import is_denied as expansion_denied
from check_release_upgrade import inventory
from package_riftstrata_single import HISTORICAL_VERSION, verify_source
from release_payload_paths import is_denied

MOD_META = b"""modLoader="javafml"
[[mods]]
modId="riftstrata"
version="0.25.0"
[[dependencies.riftstrata]]
modId="minecraft"
mandatory=true
[[dependencies.riftstrata]]
modId="forge"
mandatory=true
[[dependencies.riftstrata]]
modId="geckolib"
mandatory=true
"""
GOOD = {
    "META-INF/mods.toml": MOD_META,
    "dev/riftstrata/Riftstrata.class": b"",
    "dev/riftstrata/world/AncientLiftRenderer$Leg.class": b"",
    "data/riftstrata/loot_tables/chests/testament_vault.json": b"{}",
    "assets/riftstrata/models/item/stone_probe_tool.json": b"{}",
    "assets/riftstrata/lang/en_us.json": b'{"item.test":"T"}',
    "assets/riftstrata/lang/zh_cn.json": b'{"item.test":"T"}',
}
BAD = [
    "dev/riftstrata/encounter/DeerFlareNativeQa.class",
    "dev/riftstrata/encounter/DeerFlareNativeQa$Probe.class",
    "dev/riftstrata/world/dungeon/PrisonActionNativeConsole$LocalClient.class",
    "dev/riftstrata/encounter/RelayPair3069Console.class",
    "dev/riftstrata/encounter/BloodFixture$Actor.class",
    "dev/riftstrata/qa/Smoke.class",
    "dev/riftstrata/testkit/Temp.class",
    "dev/riftstrata/encounter/ProbeQaObserver.class",
    "assets/riftstrata/geo/draft.bbmodel",
    "evidence/native-console.txt",
    "com/other/PrivateHook.class",
    "privateqa/DetachedFixture.class",
    "dev/legacyexample/LegacyEntry.class",
    "dev/riftstrata_evidence/Injected$Nested.class",
    "DEV/RIFTSTRATA/Alias.class",
    "dev/riftstrata/../other/Traversal.class",
    "assets/riftstrata/models/obj/raw_whale.OBJ",
]

def fixture(extra="", version="0.25.0"):
    data=BytesIO()
    with ZipFile(data,"w") as z:
        for path,payload in GOOD.items():
            z.writestr(path,payload.replace(b"0.25.0",version.encode("ascii")) if path=="META-INF/mods.toml" else payload)
        if extra:
            z.writestr(extra,b"synthetic static fixture")
    data.seek(0)
    return ZipFile(data)

with fixture() as z:
    verify_source(z,"0.25.0")
    inventory(z)
    assert all(not is_denied(n) and not expansion_denied(n) for n in GOOD)

# The current packer still recognizes its historical version under the
# Riftstrata source namespace, and its exact input SHA pin is unchanged.
with fixture(version=HISTORICAL_VERSION) as z:
    verify_source(z,HISTORICAL_VERSION)
# The nested dependency's internal members are not outer archive paths.
assert not is_denied("META-INF/jarjar/geckolib-forge-1.20.1-4.8.6.jar")

for path in BAD:
    assert is_denied(path) and expansion_denied(path),path
    with fixture(path) as z:
        source_message = "Unexpected archive member" if ".." in path.split("/") else "Testing assets cannot ship"
        for fn,want in ((lambda:verify_source(z,"0.25.0"), source_message),
                        (lambda:inventory(z), "contains a test probe")):
            try:
                fn()
            except ValueError as exc:
                assert want in str(exc),str(exc)
            else:
                raise AssertionError("Stowaway accepted: "+path)
print(f"PASS: benign payload and {len(BAD)} blocked stowaways across 3 release checks")
