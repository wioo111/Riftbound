"""Read all true saved contacts below the authored bottom, independent of the native writer and its log."""
import argparse,csv,gzip,json,collections
from pathlib import Path
from cold_readback import read_chunk,palette,snapshot
from restore_toolchain import WORK,digest
# Explicit dry full, non-falling geological cells accepted. No mod/datapack-only tag membership inferred.
BASE=set('stone deepslate granite andesite diorite tuff calcite bedrock terracotta clay packed_mud red_sandstone sandstone smooth_red_sandstone smooth_sandstone dirt coarse_dirt rooted_dirt grass_block podzol mycelium magma_block dripstone_block'.split())
COLORS='white orange magenta light_blue yellow lime pink gray light_gray cyan purple blue brown green red black'.split()
BASE.update(x+'_terracotta'for x in COLORS);BASE.update(t+p+'_ore' for t in ('','deepslate_') for p in ('coal','copper','iron','gold','diamond','lapis','emerald','redstone'))
def main():
    p=argparse.ArgumentParser()
    for arg in ('receipt','manifest','out'):p.add_argument('--'+arg,type=Path,required=True)
    p.add_argument('--receipt-sha',required=True);a=p.parse_args()
    for v in (a.receipt,a.manifest):assert v.resolve().is_relative_to(WORK.resolve())and v.is_file()
    r=json.loads(a.receipt.read_bytes());m=json.loads(a.manifest.read_bytes());s=m['descriptor'];assert digest(a.receipt)==a.receipt_sha and r['clean']and r['mode']in('physical','cold')and r['javaExit']==0 and r['witnessSHA']==m['tsvSHA']and r['bind']==s['artifactPins']and r['digest']==s['digest']and r['root']==s['root']
    world=a.receipt.parent/'RecoveryBadlandsSynthetic';assert snapshot(world)==r['worldFiles'];src=WORK/('source-'+r['bind']['source'][:12])/'src/main/resources/data/riftstrata/badlands_production/column-mask.bin.gz';assert digest(src)==s['runtimePaths']['src/main/resources/data/riftstrata/badlands_production/column-mask.bin.gz']
    mask=gzip.decompress(src.read_bytes());assert len(mask)==224**2*2; out=a.out.resolve();assert out.is_relative_to(WORK.resolve())and not out.exists()and not out.is_relative_to(world);out.mkdir()
    org=s['origin'];rot=s['rotation'];groups=collections.defaultdict(list)
    for i in range(224):
        for j in range(224):
            x,z={'NONE':(i,j),'CLOCKWISE_90':(223-j,i),'CLOCKWISE_180':(223-i,223-j),'COUNTERCLOCKWISE_90':(j,223-i)}[rot];x+=org[0];z+=org[2];y=org[1]+mask[(i*224+j)*2];groups[x//16,z//16].append((x,y,z))
    assert set(groups)<=set(map(tuple,r['footprint']));tot=collections.Counter();states=collections.Counter();warnings=[];dest=out/'all-contact-columns.tsv.gz'
    with gzip.open(dest,'xt',encoding='utf8',newline='')as fp:
        wr=csv.writer(fp,delimiter='\t',lineterminator='\n');wr.writerow(('x','bottomY','z','bottomState','immediateState','fallingLayers','firstNonFallingY','firstNonFalling','classification'))
        for q,positions in groups.items():
            ch=read_chunk(world/'region',*q);assert ch and ch['Status']=='minecraft:full'and (ch['xPos'],ch['zPos'])==q;sections={s['Y']:s['block_states']for s in ch['sections']if'block_states'in s}
            for x,y,z in positions:
                def sample(h):
                    table=sections.get(h//16)
                    return palette(table,(h%16)*256+(z%16)*16+x%16,4)if table else {'Name':'minecraft:air'}
                source=sample(y);first=sample(y-1);k=y-1;end=first
                while k>=-64 and end['Name']in('minecraft:sand','minecraft:red_sand','minecraft:gravel')and end.get('Properties',{}).get('waterlogged')!='true':
                    k-=1;end=sample(k)
                nm=end['Name'];v=nm.split(':',1)[-1];n=y-1-k;wet=end.get('Properties',{}).get('waterlogged')=='true'
                status=('loose-on-full'if n else'dry-full') if nm.startswith('minecraft:')and v in BASE and not wet else ('gap'if nm in ('minecraft:air','minecraft:void_air','minecraft:cave_air') else 'fluid'if wet or nm in ('minecraft:water','minecraft:lava')else 'unclassified')
                row=(x,y,z,source['Name'],first['Name'],n,k,nm,status);wr.writerow(row);states[first['Name']]+=1;tot[status]+=1
                if status not in('dry-full','loose-on-full'):warnings.append(row)
    assert sum(tot.values())==50176 and snapshot(world)==r['worldFiles'];e=dict(nativeReceipt=a.receipt_sha,source=r['bind']['source'],nativeRoot=r['root'],columnMask=digest(src),savedWorldUnchanged=True,exactSavedColumns=50176,counts=tot,allImmediate=states,firstProblems=warnings[:100],rawGzipSHA=digest(dest),scope='Blocks directly below every source-owned lowest body cell in the stopped native world. Explicit full geological witness and separate loose material chains; unrecognized shapes not silently accepted. Does not prove all blocks to bedrock, nor player survival.')
    (out/'receipt.json').write_text(json.dumps(e,indent=2)+'\n');print('ACTUAL_SAVED_CONTACTS',dict(tot),len(warnings),digest(out/'receipt.json'));return 0 if not warnings else 2
if __name__=='__main__':raise SystemExit(main())
