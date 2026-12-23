"""Read-only #79 receipt verification; use after owner has completed the driver."""
import sys, re, json, ast, hashlib
from pathlib import Path
arm,raw,terminal=sys.argv[1:]
assert arm in ('portal','seed948123')
r=Path(raw).read_bytes(); s=r.decode(errors='replace')
t=Path(terminal).read_text()
key='WALLPORTAL_' if arm=='portal' else 'WALL79_'
need={'minecraft:overworld','minecraft:the_nether','minecraft:the_end','riftstrata:far_rift'}
dims=set(re.findall(r"Saving chunks for level '[^']*'/([\w:]+)",s))
tail=re.findall(r'^TERMINAL (\{.*\})$',t,re.M)
receipt=ast.literal_eval(tail[-1]) if tail else {}
clean=receipt.get('rc')==0 and receipt.get('eof') is True and dims==need and 'All dimensions are saved' in s
result='HOLD'
if clean and receipt.get('passed') and key+'END PASS' in s and key+'END HOLD' not in s:
 if arm=='portal':
  marks=('NATURAL_OVERWORLD_PLATFORM','IGNITED','NETHER_ARRIVAL','ACTUAL_PATH_FROM_GENERATED_DOOR','NATURAL_SHORE_REACHED','REMOVED_TEMPORARY')
  if all(key+m in s for m in marks) and 'actual stock transfer and return' in s: result='PORTAL_TO_SHORE_AND_BACK'
 elif key+'ENTRY' in s and 'one debit, same boss withdraw/discard without loot' in s:result='NATIVE_ENTRY_AND_WITHDRAWAL'
 elif key+'ENTRY' not in s and 'native clearance rejection only and both attempts free' in s:result='NATIVE_NEGATIVE_NO_DEBIT'
print(json.dumps({'arm':arm,'status':result,'clean_terminal':clean,'raw_sha256':hashlib.sha256(r).hexdigest(),'terminal':receipt},ensure_ascii=False))
raise SystemExit(0 if result!='HOLD' else 2)
