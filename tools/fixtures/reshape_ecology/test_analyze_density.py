"""Synthetic validator cases only: no Forge run, game observations or performance."""
from pathlib import Path
import json,tempfile,unittest
from analyze_density import aggregate,load,sha,CONTEXT,VARIANTS,Hold,OLD_METRICS

def java_map(m):return '{'+', '.join(f'{k}={v}'for k,v in m.items())+'}'

def fixtures(root,legacy=False):
    allfiles=[]
    for context,layer in CONTEXT.items():
        for variant in VARIANTS:
            p=root/(context+'-'+variant);p.mkdir();world=p/'ReshapeEcologySynthetic';world.mkdir();control=None
            if variant=='control':
                c=world/'datapacks/ecology-control';m=c/'data/riftstrata/forge/biome_modifier/ordinary_hostile_weights.json';m.parent.mkdir(parents=True);m.write_text('{"type":"forge:none"}');(c/'pack.mcmeta').write_text('{}');control={z.relative_to(c).as_posix():sha(z)for z in c.rglob('*')if z.is_file()}
            b=dict(sha='a'*64,package='b'*64,observer='c'*64,seed=99,x=0,z=0,ticks=2400,context=context,variant=variant,controlDatapack=control,stockForge='d'*64)
            (p/'input.json').write_text(json.dumps(b));k=layer+'/minecraft:zombie';mode=layer+'/riftstrata:wraith';ticks=dict(actualTicks=2400,samples=24,unmatchedJoin=0,longestNoVisibleSampleTicks=100)
            n=10 if variant=='control'else 3
            if not legacy:ticks.update(longestNoVisibleModSampleTicks=200,warmupNativeNatural=2,unresolvedWarmupJoin=0,confirmedNaturalIdentityCount=2+n+4)
            anchor=f'pos=BlockPos{{x=0, y=5, z=0}} biome=Optional[minecraft:forest] layer={layer} time={6000 if context=="underground_day"else 18000}'
            maps={'PLACEMENT_ATTEMPTS':{k:20,mode:10},'PLACEMENT_ALLOWED':{k:15,mode:8},'LIVE_NATURAL_BIRTHS':{k:n,mode:4},'BIRTH_SKY_EXPOSURE':{layer+'/covered/minecraft:zombie':n,layer+'/covered/riftstrata:wraith':4},'STOCK_SAMPLE_SUM':{k:120,mode:30},'VISIBLE_32_SAMPLE_SUM':{k:8,mode:10},'TARGETING_ACTOR_SAMPLE_SUM':{k:8,mode:10}}
            if not legacy:maps.update({'NATIVE_NATURAL_STOCK_SAMPLE_SUM':{k:n*10,mode:25},'NATIVE_NATURAL_VISIBLE_32_SAMPLE_SUM':{k:4,mode:5},'NATIVE_NATURAL_TARGETING_ACTOR_SAMPLE_SUM':{k:4,mode:5},'DISTINCT_VISIBLE_LOS':{k:2,mode:2},'DISTINCT_TARGETING_ACTOR':{k:2,mode:2},'DISTINCT_NATURAL_VISIBLE_LOS':{k:2,mode:2},'DISTINCT_NATURAL_TARGETING_ACTOR':{k:2,mode:2}})
            rows=[f'START seed=99 variant={variant} context={context} x=0 z=0 ticks=2400 plainsZ=100->{100 if variant=="control"else 30}',f'ANCHOR {anchor}','NATIVE_READY actualSpawnableChunks=100 warmup=100','WINDOW '+' '.join(f'{k}={n}'for k,n in ticks.items())]+[k+' '+java_map(m)for k,m in maps.items()]+['DONE synthetic']
            raw=p/'native.log';raw.write_text(''.join('RESHAPE_ECOLOGY '+l+'\n'for l in rows));r=dict(input=b,passed=True,clean=True,failure=None,noHumanPlayer=True,sha256=sha(raw),actual=dict(window=ticks,anchor=anchor,**{j:maps[j]for j in OLD_METRICS}));f=p/'receipt.json';f.write_text(json.dumps(r));allfiles.append(f)
    return allfiles

class Analytics(unittest.TestCase):
    def test_density_not_stock_or_weight(self):
        with tempfile.TemporaryDirectory()as p:
            r=aggregate(fixtures(Path(p)));self.assertEqual(r['overall'],'LIMITED_ACTUAL_OBSERVATION_NOT_FULL_329_CLOSURE')
            for w in r['windows'].values():
                self.assertEqual(w['sample_target'],'OBSERVED_TARGET_BAND');self.assertAlmostEqual(w['native_stock_reduction'],70);self.assertEqual(w['groups']['four_combined']['mean_stock_all_origins_reduction_pct'],0);self.assertIsNone(w['groups']['minecraft:skeleton']['live_natural_births_per_player_hour_reduction_pct']);self.assertEqual(w['longest_sampled_no_seen_mod_ticks']['modified'],200)
    def test_legacy_no_natural_stock(self):
        with tempfile.TemporaryDirectory()as p:
            r=aggregate(fixtures(Path(p),True));self.assertEqual(r['windows']['surface_night']['sample_target'],'UNMEASURED_NATIVE_ORIGIN');self.assertIsNone(r['windows']['surface_night']['native_stock_reduction'])
    def test_missing_and_duplicate(self):
        with tempfile.TemporaryDirectory()as p:
            f=fixtures(Path(p));
            with self.assertRaises(Hold):aggregate(f[:5])
            with self.assertRaises(Hold):aggregate(f[:5]+[f[0]])
    def test_raw_and_datapack_tampering(self):
        with tempfile.TemporaryDirectory()as p:
            f=fixtures(Path(p));(f[0].parent/'native.log').write_text('not the exact source')
            with self.assertRaises(Hold):load(f[0])
            extra=f[1].parent/'ReshapeEcologySynthetic/datapacks/unmatched';extra.mkdir(parents=True)
            with self.assertRaises(Hold):load(f[1])
    def test_anchor_mismatch(self):
        with tempfile.TemporaryDirectory()as p:
            f=fixtures(Path(p));raw=f[1].parent/'native.log';raw.write_text(raw.read_text().replace('x=0, y=5, z=0','x=0, y=6, z=0'));data=json.loads(f[1].read_text());data['sha256']=sha(raw);data['actual']['anchor']=data['actual']['anchor'].replace('x=0, y=5, z=0','x=0, y=6, z=0');f[1].write_text(json.dumps(data))
            with self.assertRaises(Hold):aggregate(f)
if __name__=='__main__':unittest.main()
