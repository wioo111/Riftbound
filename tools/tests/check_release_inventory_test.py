"""Run release inventory controls against a supplied verified v0.16.0 baseline; never edit it."""
from argparse import ArgumentParser
from pathlib import Path
import json
import sys
from tempfile import TemporaryDirectory
from warnings import catch_warnings, simplefilter
from zipfile import ZipFile, ZIP_DEFLATED

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from check_expansion_inventory import ADDITIONS, fingerprint, inspect, GECKOLIB_PATH

def main(baseline):
    baseline = Path(baseline)
    exclusions = {name:"Historical control has no expansion Bosses." for name in ADDITIONS}
    version = "0.16.0"
    sha = fingerprint(baseline.read_bytes())
    assert inspect(baseline,version,sha,[],exclusions)["expected_bosses"] == 10


    def fail(path, message, ship=None, exclude=None, digest=None, mod_version=version):
        try:
            inspect(path,mod_version,digest or fingerprint(path.read_bytes()),
                    [] if ship is None else ship,exclusions if exclude is None else exclude)
        except ValueError as e:
            assert message in str(e),(message,str(e))
        else:
            raise AssertionError("Expected failure: "+message)


    def fixture(path,omit=None,add=None,replace=None):
        with ZipFile(baseline) as src, ZipFile(path,"w",ZIP_DEFLATED) as dest:
            for info in src.infolist():
                if info.filename != omit:
                    dest.writestr(info.filename,(replace or {}).get(info.filename,src.read(info)))
            for key,value in (add or {}).items():
                dest.writestr(key,value)


    fail(baseline,"Outer JAR SHA",digest="0"*64)
    fail(baseline,"exactly one Riftstrata mod",mod_version="0.25.0")
    fail(baseline,"Every new Boss",exclude={})
    with TemporaryDirectory() as d:
        root=Path(d)
        p=root/"missing.jar"
        fixture(p,omit="data/riftstrata/loot_tables/entities/king_slime.json")
        fail(p,"king_slime: missing or incomplete")
        p=root/"stowaway.jar"
        fixture(p,add={"test-asset.stl":b"static QA marker"})
        fail(p,"Known raw model/editor")
        p=root/"extra-mod.jar"
        fixture(p,add={"META-INF/jarjar/unapproved.jar":b"static QA marker"})
        fail(p,"only the pinned GeckoLib")
        p=root/"geckolib-mismatch.jar"
        fixture(p,replace={GECKOLIB_PATH:b"not a dependency"})
        fail(p,"GeckoLib pin mismatch")
        p=root/"partial-boss.jar"
        fixture(p,add={"data/riftstrata/loot_tables/entities/wall_of_flesh.json":b'{"pools":[]}'})
        fail(p,"wall_of_flesh: excluded but present")
        only_wall={k:v for k,v in exclusions.items() if k!="wall_of_flesh"}
        fail(p,"wall_of_flesh: missing or incomplete",ship=["wall_of_flesh"],exclude=only_wall)
        p=root/"duplicate.jar"
        with catch_warnings():
            simplefilter("ignore",UserWarning)
            fixture(p,add={"META-INF/mods.toml":b"duplicate synthetic control"})
        fail(p,"Duplicate archive member")
        for name,member,message in [
            ("orphan-model","assets/riftstrata/geo/wall_of_flesh.geo.json","excluded but present"),
            ("orphan-module","dev/riftstrata/wall/WallContent.class","excluded but owned content"),
            ("qa-class","dev/riftstrata/qa/PrivateSmoke.class","Known raw model/editor"),
            ("wall-renderer","dev/riftstrata/client/WallOfFleshRenderer$Model.class","excluded but owned content"),
            ("wall-advancement","data/riftstrata/advancements/wall_stilled.json","excluded but owned content"),
        ]:
            p=root/f"{name}.jar"
            fixture(p,add={member:b"static audit fixture"})
            fail(p,message)
        for entry,key,data in [
            ("lang/en_us.json","subtitles.riftstrata.wall.strike","stray caption"),
            ("sounds.json","wall.strike",{"sounds":[]}),
            ("sounds.json","matriarch_warning",{"sounds":[]}),
            ("lang/en_us.json","subtitles.riftstrata.court_lord.chime","stray caption"),
        ]:
            p=root/(key+".jar")
            member="assets/riftstrata/"+entry
            with ZipFile(baseline) as b:
                mapping=json.loads(b.read(member))
            mapping[key]=data
            fixture(p,replace={member:json.dumps(mapping).encode()})
            fail(p,"excluded but owned content")
    print("Riftstrata archive inventory: actual historical baseline and 19 negative controls pass.")


if __name__ == "__main__":
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("baseline", type=Path, help="verified historical v0.16.0 single JAR")
    main(parser.parse_args().baseline)
