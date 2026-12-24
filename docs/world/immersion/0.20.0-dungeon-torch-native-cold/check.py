from pathlib import Path
import sys,hashlib,json
sys.path.insert(0,'qa-repo/tools/fixtures/far_rift_life');from collect_saved_population import read_chunk,palette,Terrain
orig=Path('qa-wildlife-20261223/runtime-20261222-154934/Wild275Synthetic');dirs={'north':(0,1),'south':(0,-1),'east':(-1,0),'west':(1,0)};cache={}
def at(p,x,y,z):
 k=(p,x//16,z//16)
 if k not in cache:cache[k]=Terrain(read_chunk(p/'region',*k[1:]))
 t=cache[k];assert t.full,k;section=t.section[y//16];i=(y%16)*256+(z%16)*16+x%16;d=section.get('BlockLight');return palette(section['block_states'],i,4),None if d is None else ((d[i//2]&255)>>(4*(i%2)))&15,t.raw.get('isLightOn')
results=[]
for x,z,n,suf in [(-108,-68,'shallow_library','043559'),(-197,-82,'shallow_library','043830'),(67,154,'expansion_prison','043559'),(-464,-614,'expansion_prison','043830')]:
 p=Path('qa-wildlife-20261223/story260-latest/runtime-20261223-'+suf+'/Wild275Synthetic');st=read_chunk(orig/'region',x,z)['structures']['starts']['riftstrata:'+n];ct=read_chunk(p/'region',x,z)['structures']['starts']['riftstrata:'+n];assert st['Children'][0]['BB']==ct['Children'][0]['BB'];a,b,c,d,e,f=st['Children'][0]['BB'];out=[]
 for X in range(a,d+1):
  for Y in range(b,e+1):
   for Z in range(c,f+1):
    s,l,on=at(orig,X,Y,Z);v,after,on2=at(p,X,Y,Z)
    if s['Name']!='minecraft:wall_torch':
     assert v['Name']!='minecraft:wall_torch' and v['Name']!='minecraft:torch'
     continue
    face=s['Properties']['facing'];dx,dz=dirs[face];s0=at(orig,X+dx,Y,Z+dz)[0];s1=at(p,X+dx,Y,Z+dz)[0]
    assert s==v and s0==s1 and s0['Name']=='minecraft:deepslate_bricks' and l==after==14 and on==on2==1
    out.append([X,Y,Z,face,l,after,s0['Name']])
 assert len(out)==9
 results.append(dict(structure=n,root=[x,z],piece=st['Children'][0]['pool_element']['location'],rotation=st['Children'][0]['rotation'],cold_runtime=str(p),rows=out,rows_sha=hashlib.sha256(json.dumps(out,separators=(',',':')).encode()).hexdigest(),raw_sha=hashlib.sha256((p.parent/'native.log').read_bytes()).hexdigest()))
print(json.dumps(results,indent=2))
