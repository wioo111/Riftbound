"""Rare native passive corruption-depth rock shell encounter. Old Far Rift source unchanged."""
from pathlib import Path
import json
path=Path(__file__).resolve().parents[1]/'src/main/resources/data/riftstrata/forge/biome_modifier/rock_shell_corruption_spawns.json'
def generate():
    obj={'type':'forge:add_spawns','biomes':['riftstrata:corruption'],
         'spawners':{'type':'riftstrata:rock_shell','weight':1,'minCount':1,'maxCount':1}}
    path.write_bytes((json.dumps(obj,indent=2,ensure_ascii=False)+'\n').encode())
if __name__=='__main__':generate()
