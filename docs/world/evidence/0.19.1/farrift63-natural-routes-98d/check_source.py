from pathlib import Path
import json,sys
d=Path(__file__).resolve().parent
p=d/'src/privateqa/farrift63/FarWalk.java'
data=json.loads((d/'cold-route-plan.json').read_text())
def csv(x):return ','.join(map(str,x))
body=[]
for name,key,chunk in [('SHIP','lost_shipyard',(88,156)),('VILLAGE','suspended_village',(-20,105))]:
 s=data[key];legs=',\n   '.join('{'+','.join(json.dumps(csv(x)) for x in row)+'}' for row in s['legs'])
 caches=',\n   '.join('new Cache(pos("%s"),"%s",%dL)'%(csv(x['barrel']),x['table'],x['loot_seed']) for x in s['barrels'])
 body.append(' static final Site %s=new Site("%s",%dL,%d,%d,new String[][]{\n   %s},new Cache[]{\n   %s});'%(name,key,s['seed'],*chunk,legs,caches))
start=' // BEGIN_SITES\n';end=' // END_SITES'
text=p.read_text();head,tail=text.split(start);old,tail=tail.split(end)
expected='\n'.join(body)+'\n'
if sys.argv[1:]==['--materialize']:p.write_text(head+start+expected+end+tail)
else:assert old==expected,'observer coordinates differ from cold plan'
