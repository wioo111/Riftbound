import sys
from pathlib import Path
sys.path.insert(0,'qa-repo/tools/fixtures/far_rift_life')
from collect_saved_population import Terrain,read_chunk
w=Path('/tmp/rift19-watchtower-native-alt/native-12001-tower3/Natural61Private')
# Native saved starts data proves rotation CW90 and origin (-1384,69,-376).
for x,z in [(-1382,-374),(-1383,-374),(-1384,-374),(-1385,-374),(-1382,-373),(-1383,-373),(-1384,-373),(-1385,-373)]:
 t=Terrain(read_chunk(w/'region',x//16,z//16))
 assert t.full
 print((x,71,z),[t.block(x,y,z) for y in (70,71,72)])
