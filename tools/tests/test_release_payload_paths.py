"""Exercise all player-archive path guards without building or shipping a package."""
from io import BytesIO
from pathlib import Path
import sys
from zipfile import ZipFile
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from check_expansion_inventory import is_denied as expansion_denied
from check_release_upgrade import inventory
from package_riftstrata_single import verify_source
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
]

def fixture(extra=""):
    data=BytesIO()
    with ZipFile(data,"w") as z:
        for path,payload in GOOD.items():
            z.writestr(path,payload)
        if extra:
            z.writestr(extra,b"synthetic static fixture")
    data.seek(0)
    return ZipFile(data)

with fixture() as z:
    verify_source(z,"0.25.0")
    inventory(z)
    assert all(not is_denied(n) and not expansion_denied(n) for n in GOOD)

for path in BAD:
    assert is_denied(path) and expansion_denied(path),path
    with fixture(path) as z:
        for fn,want in ((lambda:verify_source(z,"0.25.0"), "Testing assets cannot ship"),
                        (lambda:inventory(z), "contains a test probe")):
            try:
                fn()
            except ValueError as exc:
                assert want in str(exc),str(exc)
            else:
                raise AssertionError("Stowaway accepted: "+path)
print("PASS: benign payload and 10 development/QA stowaways across 3 release checks")
