"""Recreate the 0.15 client benchmark in a NEW disposable instance under .local.
No commands are installed in the mod. Never load the lab datapack in an existing save.
"""
from pathlib import Path
import argparse
import json
import shutil
import tempfile

ROOT=Path(__file__).resolve().parents[2]
ROUTES=[
    ('frost_sigil','froststone_guardian','minecraft:snowy_plains','0 27'),
    ('worm_food','eater_of_worlds','riftstrata:corruption','-90 -2'),
    ('sky_lure','rift_ray','minecraft:plains','0 27'),
    ('suspicious_lens','eye_of_cthulhu','minecraft:plains','0 -48'),
    ('slime_crown','king_slime','minecraft:swamp','0 27'),
    ('hostile_flare','deerclops','minecraft:snowy_plains','0 27'),
    ('bloody_spine','brain_of_cthulhu','riftstrata:crimson','0 27'),
    ('abyssal_conch','eidolon_wyrm','minecraft:deep_ocean','-90 8'),
    ('celestial_sigil','moon_lord',None,'0 0'),
    ('mechanical_worm','the_destroyer',None,'0 4')
]
FULL=[0,1,2,3,9,4,5,6,7,8]
REPEAT=[9,1,7]

def prepare(header,repeat,effects=False,spatial=False,side=False):
    effects=effects or spatial or side
    # Start with a world header only. No player data, entities, chunks or datapacks from another world.
    if header.name!='level.dat' or not header.resolve().is_relative_to((ROOT/'.local/ritual-test').resolve()):
        raise ValueError('Expected a dedicated ritual-lab world header')
    instance=Path(tempfile.mkdtemp(prefix='arrival-test-',dir=ROOT/'.local'))
    save=instance/'saves/Routes'
    pack=save/'datapacks/ritualqa'
    scripts=pack/'data/qa/functions'
    scripts.mkdir(parents=True)
    shutil.copyfile(header,save/'level.dat')
    (pack/'pack.mcmeta').write_text(json.dumps({'pack':{'pack_format':15,'description':'Disposable test world only'}}))
    tags=pack/'data/minecraft/tags/functions'
    tags.mkdir(parents=True)
    (tags/'tick.json').write_text('{"values":["qa:tick"]}')
    def write(name,commands):
        (scripts/(name+'.mcfunction')).write_text('\n'.join(commands)+'\n',encoding='ascii')
    write('setup',[
        'tag @s add ritual_setup','gamerule doDaylightCycle false','gamerule doMobSpawning false',
        'weather clear','difficulty normal','gamemode survival @s','effect give @s resistance infinite 4 true',
        'effect give @s night_vision infinite 0 true','effect give @s water_breathing infinite 0 true',
        'tp @s 8.5 120 8.5 0 27','forceload add -32 -32 47 47',
        'execute in minecraft:the_end run forceload add -16 -16 31 31',
        *[f'item replace entity @s hotbar.{i} with riftstrata:{item} 2' for i,(item,*_) in enumerate(ROUTES[:9])],
        'scoreboard objectives add qa dummy','scoreboard players set @s qa 0'])
    tick=['execute as @a[tag=!ritual_setup] at @s run function qa:setup','scoreboard players add @a qa 1']
    order=[0,2] if side else REPEAT if repeat else FULL
    for index,i in enumerate(order):
        item,boss,biome,angle=ROUTES[i]
        prev=f',tag=seen{order[index-1]}' if index else ''
        tick.extend([f'execute as @a[tag=!ready{i},scores={{qa=40..}}{prev}] at @s run function qa:stage{i}',
                     f'execute as @a[tag=ready{i},tag=!seen{i}] at @s if entity @e[type=riftstrata:{boss},distance=..80] run function qa:seen{i}'])
        seen=[f'tag @s add seen{i}',f'say RITUAL_ENTITY {boss}',
              'scoreboard players set @s qa '+(('-55' if effects else '-560') if i in REPEAT else '-70')]
        if i in (2,5) or effects and i in (0,3,4,6,8,9):
            seen.append(f'tp @s ~ ~ ~ facing entity @e[type=riftstrata:{boss},limit=1,sort=nearest] eyes')
        if effects and i in (0,2,4,5,6,8,9):
            seen.append(f'tp @s 8.5 ~ 3.5 facing entity @e[type=riftstrata:{boss},limit=1,sort=nearest] feet')
        if spatial or side:
            if i==2: seen[2]='scoreboard players set @s qa -235'
            if i in (7,8): seen.append(f'tp @s ~ ~ ~ facing entity @e[type=riftstrata:{boss},limit=1,sort=nearest] eyes')
            if i==8: seen.append('tp @s 8.5 120 2.5 0 -10')
            if side: seen.append(f'tp @s 16.5 120 11.5 facing entity @e[type=riftstrata:{boss},limit=1,sort=nearest] feet')
        write(f'seen{i}',seen)
        cmds=[f'tag @s add ready{i}','kill @e[type=!minecraft:player]','time set '+('12000' if i==2 else '15000')]
        y=30 if i in (6,7) else 120
        if biome or (i==9 and repeat): cmds.append('fill -24 119 -24 40 119 40 minecraft:stone')
        if biome: cmds.append(f'fillbiome -8 {y-8} -8 24 {y+8} 24 {biome}')
        if i==0: cmds.append('setblock 8 118 11 minecraft:ice')
        if i==6: cmds.append('fill -6 29 -6 22 29 22 minecraft:stone')
        if i==7: cmds.append('fill -6 22 -6 22 48 22 minecraft:water')
        if i==9: cmds.extend(['setblock 8 119 8 minecraft:redstone_lamp','setblock 8 118 8 minecraft:redstone_block'])
        end='execute in minecraft:the_end run ' if i==8 else ''
        if i==8:
            cmds.extend([end+'fill -5 119 -5 21 119 21 minecraft:end_stone',end+'setblock 8 119 8 minecraft:obsidian'])
            for x,z in [(7,8),(9,8),(8,7),(8,9)]: cmds.append(end+f'setblock {x} 119 {z} minecraft:purpur_block')
        cmds.extend([end+f'tp @s 8.5 {y} 8.5 {angle}',f'say RITUAL_STAGE {item}'])
        cmds.extend(f'item replace entity @s hotbar.{slot} with riftstrata:{item} 2' for slot in range(9))
        write(f'stage{i}',cmds)
    if effects and not side:
        tick.extend(['execute as @a[tag=seen6,tag=!ready7,scores={qa=-46}] at @s run tp @s ~ ~ ~ ~180 0',
                     'execute as @a[tag=seen2,tag=!ready3,scores={qa=-48}] at @s run tp @s ~ ~ ~ ~ -55',
                     'execute as @a[tag=seen8,scores={qa=-36}] at @s run tp @s ~ ~ ~ ~ -55'])
    if spatial:
        tick=[line.replace('qa=-48','qa=-205').replace('qa=-36','qa=-25') for line in tick]
        tick.append('execute as @a[tag=seen2,tag=!ready3,scores={qa=-194..-120}] at @s run tp @s ~ ~ ~ 0 16')
    write('tick',tick)
    return instance

if __name__=='__main__':
    cli=argparse.ArgumentParser(description=__doc__)
    cli.add_argument('header',type=Path)
    mode=cli.add_mutually_exclusive_group()
    mode.add_argument('--repeat',action='store_true')
    mode.add_argument('--effects',action='store_true')
    mode.add_argument('--spatial',action='store_true')
    mode.add_argument('--side',action='store_true')
    args=cli.parse_args()
    print(prepare(args.header,args.repeat,args.effects,args.spatial,args.side))
