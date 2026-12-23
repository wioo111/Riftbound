from pathlib import Path
import json,sys,zipfile
import pinnedb8 as b
SEVEN_SHA='7f941ac9f1a79910f5a7f04822ba8858ac601f226b0353c4cf74e17bd60aaa28'
SEVEN_MAPPED='bab2aaec6fd3f3434bc05f0a57fd5615a48b1e1b80dcb3be746fe46a5f585322'
def select(pin):
 assert pin in ('b8','7f')
 base=b.verify()
 if pin=='b8':return {'tag':b.SHA[:6],'jar':b.A,'sha':b.SHA,'mapped':b.MSHA,'comparison':base,'fauna_and_far_rift_scope_entries_identical':base['fauna_and_far_rift_scope_entries_identical']}
 jar=b.INTEG/'offline-f9425a10-full'/b.J
 assert b.h(jar)==SEVEN_SHA and b.h(jar.with_name('mapped.jar'))==SEVEN_MAPPED
 with zipfile.ZipFile(jar) as new,zipfile.ZipFile(b.A) as old:
  assert len(new.namelist())==2181 and new.namelist()==old.namelist() and new.testzip() is None
  delta=[k for k in old.namelist() if new.read(k)!=old.read(k)]
  assert delta==['dev/riftstrata/world/wayfinding/Wayfinding.class']
  assert all(new.read(k)==old.read(k) for k in base['scope'])
 meta={'reference_sha256':b.SHA,'changed_members':delta,'fauna_and_far_rift_scope_entries_identical':len(base['scope'])}
 return {'tag':SEVEN_SHA[:6],'jar':jar,'sha':SEVEN_SHA,'mapped':SEVEN_MAPPED,'comparison':meta,'fauna_and_far_rift_scope_entries_identical':len(base['scope'])}
if __name__=='__main__':
 found=select(sys.argv[1])
 if sys.argv[2:]==['--shell']:
  from shlex import quote
  print('PIN_JAR='+quote(str(found['jar'])))
  print('PIN_SHA='+quote(found['sha']))
  print('PIN_TAG='+quote(found['tag']))
 else:print(json.dumps(found,default=str,indent=2))
