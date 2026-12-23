"""Read only the test-owned save after an actual shutdown; distinguish warm root from frozen root."""
import pathlib,sys,json,math,gzip,hashlib,re,uuid
p=pathlib.Path(sys.argv[1]);t=json.loads((p/'terminal.json').read_bytes());i=json.loads((p/'input.json').read_bytes())
assert t['exit']==0 and t['eof'] and not t['forced'] and len(t['dimensions'])==4 and t['source_untouched']
world=p/'CorruptionTwo35Synthetic';sys.argv[1]=str(world)
q=pathlib.Path('close-crafts/rechart-natural/read_map_persistence.py');exec(q.read_text().split("d=root/'data")[0])
f=world/'data/chunks.dat'
forced=NBT(gzip.decompress(f.read_bytes())).root()['data'].get('Forced',[]) if f.is_file() else []
assert not forced
uid='35000000-0000-4000-8000-000000000037'
f=world/'playerdata'/f'{uid}.dat';player=NBT(gzip.decompress(f.read_bytes())).root()
seed=i['seed']
home,seal={12001:((-218,72,262),(-211,49,257)),-50119:((-410,130,-458),(-403,107,-463))}[seed]
chunk=load('region',seal[0]>>4,seal[2]>>4)
x,y,z=seal
sec=next(s for s in chunk['sections'] if s['Y']==y//16)['block_states']
pal=sec['palette'];nb=max(4,(len(pal)-1).bit_length());per=64//nb;j=(y%16)*256+(z%16)*16+x%16
cell=pal[(sec['data'][j//per]>>(nb*(j%per)))&((1<<nb)-1) if 'data' in sec else 0]
assert cell['Name']=='riftstrata:corruption_seal'
actual=tuple(math.floor(v) for v in player['Pos'])
report=dict(seed=seed,root_scope=('historical same-seed trigger reused' if seed==12001 else 'actual new trigger required'),passed=t['passed'],position=player['Pos'],grounded=bool(player['OnGround']),hp=player['Health'],player_sha=sha(f),same_outdoor_block=actual==home,forced=forced,seal=seal,spent=cell['Properties']['spent'],runtime_marks=t['marks'],raw=t['raw_sha'],production=t['prod'],observer=t['observer'],original_source_untouched=t['source_untouched'])
if t['passed']:
 assert report['same_outdoor_block'] and report['grounded']
 if seed==12001:
  assert report['spent']=='false'
  assert sum('HISTORICAL_TRIGGER_REUSED' in x for x in t['marks'])==1
  assert not any('NATIVE_SPAWN' in x or '_CLICK ' in x for x in t['marks'])
 else:
  assert report['spent']=='true'
  marks=[re.search(r'NATIVE_SPAWN uuid=([0-9a-f-]+) wait=(\d+) hp=([0-9.]+)',x) for x in t['marks'] if 'NATIVE_SPAWN' in x]
  assert len(marks)==1 and marks[0] and int(marks[0][2])>=100 and float(marks[0][3])>0
  assert sum('HINT riftstrata.corruption.warning' in x for x in t['marks'])==1
  assert sum('_CLICK real=' in x for x in t['marks'])==1
  warm=str(uuid.UUID(marks[0][1]))
  ledger=world/'data/riftstrata_corruption_seal.dat'
  history=NBT(gzip.decompress(ledger.read_bytes())).root()['data'] if ledger.is_file() else {}
  uid=lambda value:str(uuid.UUID(bytes=struct.pack('>iiii',*value)))
  active=uid(history['Active']) if history.get('Active') else None
  if active:assert active==warm
  frozen=[]; sx,sz=seal[0]//16,seal[2]//16
  for cx in range(sx-2,sx+3):
   for cz in range(sz-2,sz+3):
    try:entities=load('entities',cx,cz).get('Entities',[])
    except (AssertionError,FileNotFoundError):continue
    for a in entities:
     if a['id']=='riftstrata:eater_of_worlds':frozen.append(dict(id=uid(a['UUID']),health=a.get('Health'),position=a['Pos']))
  report.update(actual_warm_root=warm,warm_wait=int(marks[0][2]),warm_health=float(marks[0][3]),cold_active=active,cold_frozen_roots_in_bounded_5x5=frozen,cold_exact_root_seen=any(x['id']==warm for x in frozen))
print(json.dumps(report,indent=2))
