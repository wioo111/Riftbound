#!/usr/bin/env python3
"""Actual binary read-order proof for the no-create Forge 47.3.0 survey hook. No JVM."""
import argparse, zipfile
from pathlib import Path
from check_wayfinding_merchant_abi import Klass
def main():
    p=argparse.ArgumentParser();p.add_argument('mapped_jar',type=Path);args=p.parse_args()
    storage='net/minecraft/world/level/chunk/storage/'
    with zipfile.ZipFile(args.mapped_jar) as z:
        def cls(name):return Klass(z.read(storage+name+'.class'))
        io=cls('IOWorker');region=cls('RegionFileStorage');rf=cls('RegionFile')
        method,= [k for k in io.methods if k[0].startswith('lambda$scanChunk$')]
        calls=io.calls(*method)
        targets=[(owner,n) for owner,n,_ in calls]
        pending=targets.index(('java/util/Map','get'))
        accept=targets.index(('net/minecraft/nbt/CompoundTag','acceptAsRoot'))
        disk=targets.index((storage+'RegionFileStorage','scanChunk'))
        assert pending<accept<disk
        scan,=[k for k in region.methods if k[0]=='scanChunk']
        assert scan[1]=='(Lnet/minecraft/world/level/ChunkPos;Lnet/minecraft/nbt/StreamTagVisitor;)V'
        assert any(n=='getRegionFile' for _,n,_ in region.calls(*scan))
        assert ('hasChunk','(Lnet/minecraft/world/level/ChunkPos;)Z') in rf.methods
        assert any(n=='regionCache' for n in region.cp if isinstance(n,str))
        assert any(n=='folder' for n in region.cp if isinstance(n,str))
    print('PASS Forge classfiles: pending map read -> pending root visitor or storage scan; default scan opens region. Region cache/hasChunk and specific scan descriptor matched. Runtime no-create proof pending.')
if __name__=='__main__':main()
