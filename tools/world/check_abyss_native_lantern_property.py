#!/usr/bin/env python3
"""Exact one-property source correction and pinned native state definition; no Java."""
import argparse,gzip,hashlib,subprocess,sys,zipfile
from pathlib import Path
from check_abyss import nbt_lite
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from check_wayfinding_merchant_abi import Klass
ROOT=Path(__file__).resolve().parents[2]
BASE='b9e7be6ad1f09eebc39917aa6906251153975bf9edc139eaaa3f12b29cf92624'
ASSET='src/main/resources/data/riftstrata/structures/abyss/district/body_ossuary_full.nbt'
OLD='cb851a64575da1db1badecd278fc00562f571a75cdb8628783fb02aaf6917005'
MAPPED='eb96cd01706be96697d7c6c76ab56bd015b219339a09ed291d0b9180a54ece55'
sha=lambda data:hashlib.sha256(data).hexdigest()
def typed(doc,row):
    return tuple(row['pos']),doc['palette'][row['state']],{k:v for k,v in row.items() if k not in ('pos','state')}
def main():
    a=argparse.ArgumentParser();a.add_argument('native',type=Path);p=a.parse_args().native
    old=subprocess.check_output(['git','show',BASE+':'+ASSET],cwd=ROOT);assert sha(old)==OLD
    now=(ROOT/ASSET).read_bytes();before=nbt_lite(gzip.decompress(old));after=nbt_lite(gzip.decompress(now))
    assert {k:v for k,v in before.items() if k not in ('palette','blocks')}=={k:v for k,v in after.items() if k not in ('palette','blocks')}
    assert before['size']==after['size']==[31,27,31] and len(before['blocks'])==len(after['blocks'])==17574
    oldrow=((12,7,27),{'Name':'minecraft:sea_lantern','Properties':{'axis':'x'}},{})
    newrow=((12,7,27),{'Name':'minecraft:sea_lantern'},{})
    mismatch=[]
    for n,(x,y) in enumerate(zip(before['blocks'],after['blocks'])):
        v,w=typed(before,x),typed(after,y)
        if v!=w:mismatch.append((n,v,w))
    assert len(mismatch)==1 and mismatch[0][1:]==(oldrow,newrow),mismatch[:3]
    assert len(before['palette'])==len(after['palette'])+1
    assert all(s['Name']!='minecraft:sea_lantern' or 'Properties' not in s for s in after['palette'])
    assert "L if x==12 else ridge_material,**({'axis':'x'} if i==3 and x!=12 else {})" in (ROOT/'tools/world/abyss_districts.py').read_text()
    assert sha(p.read_bytes())==MAPPED
    with zipfile.ZipFile(p) as z:
        block=Klass(z.read('net/minecraft/world/level/block/Block.class'))
        assert block.methods[('createBlockStateDefinition','(Lnet/minecraft/world/level/block/state/StateDefinition$Builder;)V')][1]==b'\xb1'
        blocks=Klass(z.read('net/minecraft/world/level/block/Blocks.class'));cp=blocks.cp
        field=next(i for i,v in enumerate(cp) if isinstance(v,tuple) and v[0]==9 and cp[cp[v[2]][1]]=='SEA_LANTERN')
        code=blocks.methods[('<clinit>','()V')][1];at=code.index(b'\xb3'+field.to_bytes(2,'big'))
        # Pinned mapped bytecode: new ordinary Block (not RotatedPillarBlock),
        # then constructor and register and unique putstatic SEA_LANTERN.
        assert at==19092 and code[19039]==0xbb and cp[cp[int.from_bytes(code[19040:19042],'big')][1]]=='net/minecraft/world/level/block/Block'
    print('PASS exact 17574 rows/one property correction/all other NBT unchanged, native ordinary Block definition empty',sha(now))
if __name__=='__main__':main()
