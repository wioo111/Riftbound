"""Rare passive crawler source; actual loaded mine/host gate resides in entity placement."""
from pathlib import Path
import json
out=Path(__file__).resolve().parents[1]/'src/main/resources/data/riftstrata/forge/biome_modifier/blood_sac_mine_coexistence.json'
if __name__=='__main__':
    out.write_bytes((json.dumps({'type':'forge:add_spawns','biomes':'#riftstrata:has_structure/expansion_dungeons',
        'spawners':{'type':'riftstrata:blood_sac_crawler','weight':1,'minCount':1,'maxCount':1}},indent=2)+'\n').encode())
