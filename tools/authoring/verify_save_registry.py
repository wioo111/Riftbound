#!/usr/bin/env python3
"""Check registry identifiers and block coordinates in original and converted saves.

Reads native Java NBT without a third-party package. The historical namespace is
supplied by the frozen build's Gradle properties. Optionally checks a disposable
converted world after a real current Forge startup and clean save.
"""
import argparse
from collections import Counter,defaultdict
import gzip
import json
from pathlib import Path
import struct

from migrate_namespace import identity
from verify_save_roundtrip import canonical

class NBT:
    def __init__(self,data):self.data=data;self.pos=0
    def read(self,fmt):
        x=struct.unpack_from(">"+fmt,self.data,self.pos)[0];self.pos+=struct.calcsize(fmt);return x
    def raw(self,n):
        if n<0 or self.pos+n>len(self.data):raise ValueError("invalid NBT length")
        v=self.data[self.pos:self.pos+n];self.pos+=n;return v
    def s(self):return self.raw(self.read("H")).decode("utf-8",errors="replace")
    def value(self,t,depth=0):
        if depth>128:raise ValueError("NBT nesting cap")
        if t in (1,2,3,4,5,6):return self.read({1:"b",2:"h",3:"i",4:"q",5:"f",6:"d"}[t])
        if t==7:return self.raw(self.read("i"))
        if t==8:return self.s()
        if t==9:
            u,n=self.read("B"),self.read("i")
            if n<0 or n>len(self.data):raise ValueError("invalid list count")
            return [self.value(u,depth+1) for _ in range(n)]
        if t==10:
            c={}
            while (u:=self.read("B")):
                k=self.s()
                if k in c:raise ValueError("duplicate NBT key")
                c[k]=self.value(u,depth+1)
            return c
        if t in (11,12):
            n=self.read("i")
            if n<0 or n>len(self.data)//(4 if t==11 else 8):raise ValueError("invalid array count")
            return [self.read("i" if t==11 else "q") for _ in range(n)]
        raise ValueError(t)
    def root(self):
        if self.read("B")!=10:raise ValueError("root not compound")
        self.s();r=self.value(10)
        if self.pos!=len(self.data):raise ValueError("trailing NBT data")
        return r

def world_data(world):
    return NBT(gzip.decompress((world/"level.dat").read_bytes())).root()

def registry_maps(world):
    r=world_data(world)["fml"]["Registries"]
    output={}
    for key,rows in r.items():
        ids=rows["ids"]; table={x["K"]:x["V"] for x in ids}
        if len(table)!=len(ids) or len(set(table.values()))!=len(table):
            raise ValueError("duplicate registry name or numeric identity: "+key)
        output[key]=table
    return output

def convert_key(s,old):
    return "riftstrata:"+s.split(":",1)[1] if s.startswith(old+":") else s

def mod_blocks(world,namespace):
    result=defaultdict(set)
    for file in (world/"region").glob("*.mca"):
        for _,_,raw in canonical(file):
            if (namespace+":").encode() not in raw:continue
            d=NBT(raw).root();cx,cz=d["xPos"],d["zPos"]
            for sec in d.get("sections",[]):
                a=sec.get("block_states",{});palette=a.get("palette",[])
                marked={i:r["Name"] for i,r in enumerate(palette) if r["Name"].startswith(namespace+":")}
                if not marked:continue
                bits=max(4,(len(palette)-1).bit_length());per=64//bits;data=a.get("data",[])
                for i in range(4096):
                    ix=(data[i//per]>>((i%per)*bits))&((1<<bits)-1) if len(palette)>1 else 0
                    if ix in marked:
                        result[marked[ix]].add((16*cx+i%16,16*sec["Y"]+i//256,16*cz+(i//16)%16))
    return dict(result)

def check(old,converted,previous,loaded=None):
    oldmaps=registry_maps(old);newmaps=registry_maps(converted)
    expected={k:{convert_key(n,previous):v for n,v in vals.items()} for k,vals in oldmaps.items()}
    if expected!=newmaps:raise ValueError("offline registry name/numeric map does not match")
    known={convert_key(k,previous):v for k,v in mod_blocks(old,previous).items()}
    if known!=mod_blocks(converted,"riftstrata"):raise ValueError("offline mod block palette/coordinate difference")
    report={"registries":len(expected),"original_ids":sum(map(len,expected.values())),"renamed_ids":sum(k.startswith(previous+":") for v in oldmaps.values() for k in v),
            "offline_collisions_or_omissions":0,"preserved_mod_block_count":sum(map(len,known.values()))}
    if loaded is not None:
        final=registry_maps(loaded); missing=[];numeric_changes=0
        for reg,ids in expected.items():
            for key,value in ids.items():
                if key not in final.get(reg,{}):missing.append((reg,key))
                elif final[reg][key]!=value:numeric_changes+=1
        if missing:raise ValueError("current runtime missing previously registered keys: "+str(missing[:20]))
        blocks=mod_blocks(loaded,"riftstrata")
        if any(not coords.issubset(blocks.get(k,set())) for k,coords in known.items()):
            raise ValueError("original block positions lost after native save")
        report.update({"current_runtime_missing_original_ids":0,"current_runtime_numeric_changes":numeric_changes,
                       "current_runtime_original_positions_preserved":sum(map(len,known.values()))})
    return report

if __name__=="__main__":
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--source",required=True,type=Path);ap.add_argument("--converted",required=True,type=Path)
    ap.add_argument("--historical-gradle",required=True,type=Path);ap.add_argument("--native-saved",type=Path)
    a=ap.parse_args();old,_=identity(a.historical_gradle)
    print(json.dumps(check(a.source,a.converted,old,a.native_saved),indent=2))
