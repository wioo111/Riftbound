"""Read actual dressed columns, even when B doesn't place a piece; no planner claim."""
import pathlib,sys,json
d=pathlib.Path(__file__).resolve().parent
r=pathlib.Path(sys.argv[1]);t=json.loads((r/'terminal.json').read_bytes())
assert t['seed']==12001 and t['eof'] and t['exit']==0 and not t['forced'] and len(t['four_saves'])==4
s=(d/'cold-native-12001.py').read_text()
s=s.replace('print(json.dumps(report,sort_keys=True,indent=2))','''caps=[]
for label,x,z,ds in (("old_lane_A",-526,44,-1),("old_lane_B",-532,23,1)):
 heights=[]
 for dz in (-1,0,1,2,3):
  zz=z+dz*ds
  heights.append(dict(x=x,z=zz,levels={y:cell(x,y,zz) for y in range(73,95)}))
 caps.append(dict(label=label,columns=heights))
report.update(actual_post_decoration_old_shaft_profiles=caps,raw=t['raw_sha'])
print(json.dumps(report,sort_keys=True,indent=2))''')
s=s[:s.index("if receipt['arm']=='B'")]
exec(s)
