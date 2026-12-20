"""Offline compare before/after copies of an isolated old compatibility save."""
from argparse import ArgumentParser
import json
from pathlib import Path
from verify_natural import Regions, STRUCTURE

def inspect(instance,start,points):
    if not (instance/".riftstrata-qa").is_file():raise ValueError("Not marked as a disposable dedicated QA fixture")
    r=Regions(instance/"world/region")
    data=r.chunk(*start)
    if data is None or str(data.get("Status","")).split(":")[-1]!="full":
        raise ValueError("Old start is not FULL in both snapshots")
    structure=data.get("structures",{}).get("starts",{}).get(STRUCTURE,{})
    if str(structure.get("id",""))!=STRUCTURE:raise ValueError("Expected native old waypoint start")
    cells=[r.block_state(*q) for q in points]
    if any(x is None for x in cells):raise ValueError("Old user edits and no-retrogen probes must be in FULL chunks")
    return {"pieces":[{"id":str(p["id"]),"bb":list(map(int,p["BB"])),
            "rotation":str(p.get("rotation","")), "template":str(p.get("pool_element",{}).get("location",""))}
            for p in structure["Children"]],"cells":cells}

def main():
    ap=ArgumentParser(description=__doc__)
    ap.add_argument("--before",type=Path,required=True)
    ap.add_argument("--after",type=Path,required=True)
    ap.add_argument("--start-chunk",type=int,nargs=2,required=True)
    ap.add_argument("--edit",type=int,nargs=3,action="append",required=True)
    ap.add_argument("--below",type=int,nargs=3,action="append",required=True)
    o=ap.parse_args()
    allowed=(Path.cwd()/".local").resolve()
    left,right=(p.resolve(strict=True) for p in (o.before,o.after))
    if left==right or any(not p.is_relative_to(allowed) for p in (left,right)):
        ap.error("Use different dedicated snapshots inside this worktree .local")
    left,right=(inspect(p,o.start_chunk,o.edit+o.below) for p in (left,right))
    same=left==right
    legacy=left["pieces"][0]["bb"]
    old_height=legacy[4]-legacy[1]+1
    # Scope requires an actual old upper-only structure; do not allow a test
    # that inadvertently compares two freshly generated v0.13 rail cellars.
    result={"pass":same and old_height==25,"legacy_height":old_height,
            "edits_probed":o.edit,"no_retrogen_points":o.below,"before":left,"after":right,
            "scope":"sampled old chunks and explicitly supplied edits only; no private world or claim about new chunks"}
    print(json.dumps(result,indent=2))
    raise SystemExit(0 if result["pass"] else 1)
if __name__=="__main__":main()
