"""Run only from a disposable, loopback-only Forge test server with EULA accepted."""
from pathlib import Path
import sys, time, subprocess, threading

assert 'server-ip=127.0.0.1' in Path('server.properties').read_text()
server = subprocess.Popen(['java','-Xmx3G','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/win_args.txt','nogui'],
    stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,errors='replace')
ready,joined = threading.Event(),threading.Event()
def log():
    for line in server.stdout:
        print(line.rstrip(),flush=True)
        if 'Done (' in line: ready.set()
        if ' joined the game' in line: joined.set()
threading.Thread(target=log,daemon=True).start()
def send(*commands):
    for c in commands:
        print('> '+c,flush=True)
        server.stdin.write(c+'\n')
    server.stdin.flush()

mob = '@e[type=riftstrata:froststone_guardian,limit=1]'
try:
    if not ready.wait(180): raise RuntimeError('startup failed')
    send('forceload add 0 0','gamerule doMobSpawning false','gamerule doDaylightCycle false',
         'time set noon','weather clear','gamerule naturalRegeneration false','difficulty normal')
    time.sleep(3)
    if 'reload' in sys.argv:
        send('data get entity '+mob+' UUID','data get entity '+mob+' Health','data get entity '+mob+' SlamNext')
        time.sleep(3)
    else:
        send('fill -12 63 -12 12 63 18 minecraft:smooth_stone','setworldspawn 0 64 8',
             'kill @e[type=riftstrata:froststone_guardian]')
        if not joined.wait(1200): raise RuntimeError('no client')
        time.sleep(5)
        send('gamemode creative @a','tp @a 0.5 64 9.5 180 -3','effect give @a instant_health 1 5',
             'summon riftstrata:froststone_guardian 0.5 64 0.5 {Rotation:[0f,0f]}')
        time.sleep(8)
        send('data get entity '+mob+' Pos','gamemode survival @a')
        time.sleep(4)
        send('data get entity '+mob+' Pos','data get entity @p Health')
        time.sleep(2.25)
        send('data get entity @p Health','gamemode creative @a','tp @a 0.5 64 14.5 180 -3')
        time.sleep(2)
        send('damage '+mob+' 135 minecraft:generic')
        time.sleep(3)
        send('data get entity '+mob+' Health','kill '+mob)
        time.sleep(3)
        send('execute unless entity '+mob+' run say RIFT_DEATH_REMOVED',
             'summon riftstrata:froststone_guardian 0.5 64 7.5 {Health:123.0f,SlamNext:1b}',
             'data get entity '+mob+' UUID','save-all flush')
        time.sleep(5)
finally:
    if server.poll() is None:
        send('stop')
        server.wait(timeout=90)

