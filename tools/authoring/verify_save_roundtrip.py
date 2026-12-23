#!/usr/bin/env python3
"""Compare a disposable native Forge save with a synthetic retired-ID roundtrip.

This is a format and persistence fixture, not proof that a historical binary
release is compatible. Never use a personal or running save.
"""
import argparse
import gzip
from pathlib import Path
import struct
import zlib

from migrate_save_copy import migrate, payload

def canonical(path):
    data=path.read_bytes()
    if data.startswith(b"\x1f\x8b"):
        return gzip.decompress(data)
    if path.suffix==".mca":
        records=[]
        for i in range(1024) if data else ():
            off=int.from_bytes(data[i*4:i*4+3],"big")
            if not off:continue
            pos=4096*off;n=struct.unpack_from(">I",data,pos)[0];method=data[pos+4];value=data[pos+5:pos+4+n]
            if method&0x80:
                raise ValueError("native sample comparison requires internal chunks; external sidecar unit tests separate")
            decoded=gzip.decompress(value) if method==1 else zlib.decompress(value) if method==2 else value
            records.append((i,data[4096+i*4:4096+i*4+4],decoded))
        return records
    return payload(path,data,lambda x:x)

def verify(source, results):
    results.mkdir()
    a=migrate(source,results/"synthetic-retired","riftstrata",target_id="examplelegacy")
    b=migrate(results/"synthetic-retired",results/"restored","examplelegacy")
    count=0
    for original in source.rglob("*"):
        if not original.is_file() or original.name=="session.lock":continue
        copy=results/"restored"/original.relative_to(source)
        if not copy.is_file() or canonical(original)!=canonical(copy):
            raise AssertionError("roundtrip changed "+str(original.relative_to(source)))
        count+=1
    print(f"NATIVE_SAVE_FILE_ROUNDTRIP {count} files; {a['identity_matches']} outbound / {b['identity_matches']} inbound identity substitutions; decompressed contents equal")

if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source",required=True,type=Path)
    parser.add_argument("--results",required=True,type=Path)
    a=parser.parse_args();verify(a.source.resolve(),a.results.resolve())
