"""Read-only evidence validation of R8-linked native portal return; run after clean owner terminal."""
from pathlib import Path
import ast,hashlib,json,re,sys
raw,term=map(Path,sys.argv[1:]); buf=raw.read_bytes(); s=buf.decode(errors="replace"); t=term.read_text()
u="79797900-0000-4000-8000-000000018961"
a=re.findall(r"^TERMINAL (\{.*\})$",t,re.M); rt=ast.literal_eval(a[-1]) if a else {}
d=set(re.findall(r"Saving chunks for level '[^']*'/([\w:]+)",s))
fo=[int(x) for x in re.findall(r"^WALLPORTAL_WALK_OUT index=(\d+)",s,re.M)]
ba=[int(x) for x in re.findall(r"^WALLPORTAL_WALK_BACK index=(\d+)",s,re.M)]
done=rt.get("rc")==0 and rt.get("eof") is True and d=={"minecraft:overworld","minecraft:the_nether","minecraft:the_end","riftstrata:far_rift"} and "All dimensions are saved" in s
ok=(done and rt.get("passed") is True and "WALLPORTAL_END HOLD" not in s and "WALLPORTAL_END PASS" in s
 and f"WALLPORTAL_ACTUAL_PATH_FROM_GENERATED_DOOR restoredActor={u}" in s and "expectedReturnSteps=95" in s
 and f"WALLPORTAL_NATURAL_SHORE_COLD_STABLE actor={u}" in s and f"WALLPORTAL_RETURN_STOCK sameActor={u}" in s
 and fo==[] and ba==list(range(94,-1,-1))
 and s.count("WALLPORTAL_REMOVED_TEMPORARY native actual Survival dig")==6)
print(json.dumps({"scope":"same genuine native R6-built portal and scoped synthetic Survival player; real cold start and packet movement","status":"R6_R7_R9_PORTAL_NATURAL_SHORE_AND_BACK" if ok else "HOLD","actor":u,"clean_terminal":done,"completed_out_indices":fo,"completed_return_indices":ba,"raw_sha256":hashlib.sha256(buf).hexdigest(),"terminal":rt}))
raise SystemExit(0 if ok else 2)
