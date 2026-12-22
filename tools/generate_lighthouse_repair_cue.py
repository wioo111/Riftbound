"""Repair cue for #66 coastal lighthouse; one sign, no wider worldgen."""
from argparse import ArgumentParser
from hashlib import sha256
from pathlib import Path
from struct import pack
import gzip
import io
import json

from wild_dungeon_loot import btext, parse_spans, string_tag

TEMPLATE=Path("src/main/resources/data/riftstrata/structures/facility/coastal_lighthouse_narrow.nbt")
LAMPS={(3,16,2),(2,16,3),(4,16,3)}
SOCKET=(3,16,3)
SIGN=(5,15,4)
ROWS=("空座放红石块","塔灯就会亮","Fit a redstone","block in socket")

def number(raw):
    return int.from_bytes(raw,"big",signed=True)

def int_tag(name,v):
    return b"\x03"+btext(name)+pack(">i",v)

def byte_tag(name,v):
    return b"\x01"+btext(name)+pack(">b",v)

def strings(name,items):
    return b"\x09"+btext(name)+pack(">Bi",8,len(items))+b"".join(btext(v) for v in items)

def position(name,p):
    return b"\x09"+btext(name)+pack(">Biiii",3,3,*p)

def compound(name,payload):
    return b"\x0a"+btext(name)+payload+b"\x00"

def read_layout(raw):
    root=parse_spans(raw)
    states=root["palette"][1]
    records=root["blocks"][1]
    lookup={tuple(map(number,r["pos"][1])):r for r in records}
    names={p:states[number(r["state"][1])]["Name"][1] for p,r in lookup.items()}
    assert tuple(map(number,root["size"][1]))==(7,21,7) and len(records) in (406,407)
    assert names.get(SOCKET) in (None,"minecraft:air")
    assert names[(3,15,3)]=="minecraft:chiseled_deepslate"
    assert names[(5,14,4)]=="minecraft:polished_deepslate"
    assert {p for p,n in names.items() if n=="minecraft:redstone_lamp"}==LAMPS
    assert all(sum(abs(x-y) for x,y in zip(SOCKET,p))==1 for p in LAMPS)
    assert all(names[(2,y,2)]=="minecraft:ladder" for y in range(1,15))
    assert all(names.get(p) in (None,"minecraft:air") for p in ((2,15,2),(2,16,2),(3,15,2),(4,15,2),(5,15,3)))
    return root,states,records,lookup,names

def add_sign(data):
    raw=gzip.decompress(data)
    root,states,records,lookup,names=read_layout(raw)
    if names.get(SIGN)=="minecraft:spruce_sign":
        assert [json.loads(line)["text"] for line in lookup[SIGN]["nbt"][1]["front_text"][1]["messages"][1]]==list(ROWS)
        assert [json.loads(line)["text"] for line in lookup[SIGN]["nbt"][1]["back_text"][1]["messages"][1]]==list(ROWS)
        return data
    if SIGN in lookup:raise ValueError("refusing to replace an existing lighthouse cell")
    assert not any(s["Name"][1]=="minecraft:spruce_sign" for s in states)
    state=string_tag("Name","minecraft:spruce_sign")+compound("Properties",
        string_tag("rotation","4")+string_tag("waterlogged","false"))+b"\x00"
    text=strings("messages",[json.dumps({"text":l},ensure_ascii=False,separators=(",",":")) for l in ROWS])
    text+=string_tag("color","black")+byte_tag("has_glowing_text",0)
    entity=compound("nbt",string_tag("id","minecraft:sign")+byte_tag("is_waxed",1)
        +compound("front_text",text)+compound("back_text",text))
    sign=position("pos",SIGN)+int_tag("state",len(states))+entity+b"\x00"
    pending=[]
    for key,rows,extra in (("palette",states,state),("blocks",records,sign)):
        start,end=root[key][2:4]
        count=start+1+len(btext(key))+1
        pending.extend(((count,count+4,pack(">i",len(rows)+1)),(end,end,extra)))
    for i,j,v in sorted(pending,reverse=True):raw=raw[:i]+v+raw[j:]
    _,_,_,_,post=read_layout(raw)
    assert post=={**names,SIGN:"minecraft:spruce_sign"}
    out=io.BytesIO()
    with gzip.GzipFile(fileobj=out,mode="wb",mtime=0,filename="") as f:f.write(raw)
    result=out.getvalue()
    assert add_sign(result)==result
    return result

if __name__=="__main__":
    p=ArgumentParser(description=__doc__)
    p.add_argument("--template",type=Path,default=TEMPLATE)
    p.add_argument("--write",action="store_true")
    a=p.parse_args()
    data=a.template.read_bytes()
    result=add_sign(data)
    if a.write and data!=result:a.template.write_bytes(result)
    elif not a.write:assert data==result,"lighthouse lacks the installed repair cue"
    print("PASS static: all 3 inactive lamps adjacent to one accessible socket; 14 ladder cells intact; sign only, two readable sides")
    print("template SHA256 "+sha256(result).hexdigest())
