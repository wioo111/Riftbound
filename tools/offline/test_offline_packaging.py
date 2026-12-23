"""Small regression for exact-source resource packaging; no real game or compiler."""
from pathlib import Path
from tempfile import TemporaryDirectory
import importlib.util
from zipfile import ZipFile
import sys
module=Path(__file__).with_name('build_offline.py')
spec=importlib.util.spec_from_file_location('build_offline',module);b=importlib.util.module_from_spec(spec);spec.loader.exec_module(b)
P={'mod_id':'riftstrata','mod_name':'Riftstrata','mod_authors':'Riftstrata','mod_version':'1.2.3'}
with TemporaryDirectory() as t:
 root=Path(t);src=root/'src/main/resources';gen=root/'src/generated/resources';src.mkdir(parents=True);gen.mkdir(parents=True)
 (src/'old.txt').write_text('old')
 (src/'pack.mcmeta').write_text('{"description":"${mod_id} ${mod_version}"}')
 a=b.resource_payload(root,P);assert a['old.txt']==b'old'
 (src/'old.txt').unlink();(src/'fresh.txt').write_text('new');(gen/'generated_test.json').write_text('{}')
 p={**P,'mod_version':'9.9.9'};r=b.resource_payload(root,p)
 assert 'old.txt' not in r and r['fresh.txt']==b'new' and r['generated_test.json']==b'{}'
 assert r['pack.mcmeta']==b'{"description":"riftstrata 9.9.9"}' and b'Implementation-Version: 9.9.9' in r['META-INF/MANIFEST.MF']
 (gen/'fresh.txt').write_text('collision')
 try:b.resource_payload(root,p);raise AssertionError('expected duplicate rejection')
 except ValueError as e:assert 'Duplicate' in str(e)
 (gen/'fresh.txt').unlink();(gen/'FRESH.txt').write_text('case collision')
 try:b.resource_payload(root,p);raise AssertionError('expected case conflict rejection')
 except ValueError as e:assert 'case-conflicting' in str(e)
 (gen/'FRESH.txt').unlink();(src/'unsafe.class').write_text('fixture')
 try:b.resource_payload(root,p);raise AssertionError('expected class in resources rejection')
 except ValueError as e:assert 'packaging/class' in str(e)
 (src/'unsafe.class').unlink();(src/'pack.mcmeta').write_text('${unknown_property}')
 try:b.resource_payload(root,p);raise AssertionError('expected unknown template rejection')
 except KeyError:pass
 print('PASS exact source add/remove/generated, version metadata injection, duplicate, case collision, resource class and unknown template rejection')
