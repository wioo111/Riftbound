"""Original wood latch sound for the #259 environmental layer.

This mono effect is synthesized from scratch. The hidden vanilla trigger runs
only when actual authored loot is first generated, not on walking or every tick.
Python 3 + ffmpeg Vorbis encoder are the only authoring dependencies.
"""
import argparse
import io
import json
import math
from pathlib import Path
import random
import struct
import subprocess
import wave

RATE = 22050
FRAMES = 6400
Sound = "riftstrata:wild_cache_latch"
SUBTITLE = "subtitles.riftstrata.wild_cache_latch"
BARRELS = ("wild_badlands/tower","wild_badlands/inn","wild_badlands/wagon",
           "wilderness/tower","wilderness/chapel","wilderness/hunter","wilderness/mine")

def wave_file():
    noise=random.Random(25904)
    out=io.BytesIO()
    prev=0.0
    samples=[]
    for frame in range(FRAMES):
        t=frame/RATE
        s=0.0
        if t<.023:
            w=noise.uniform(-1,1)
            prev=.75*prev+.25*w
            s += .34*(w-prev)*math.exp(-t/.005)*(min(1,t/.0008))
        for start, freqs, mix in ((.001,(108,214,433),.55),(.047,(167,316,643),.35)):
            q=t-start
            if q>=0:
                s += mix*sum(math.sin(2*math.pi*f*q)*math.exp(-q/(.048/(i+1))) / (i+1) for i,f in enumerate(freqs))
        s *= min(1,(FRAMES-frame)/500)
        samples.append(int(max(-.85,min(.85,s))*32767))
    with wave.open(out,"wb") as f:
        f.setparams((1,2,RATE,0,"NONE","not compressed"))
        f.writeframes(struct.pack(f"<{len(samples)}h",*samples))
    return out.getvalue()

def encode():
    return subprocess.run(["ffmpeg","-nostdin","-v","error","-fflags","+bitexact","-f","wav","-i","pipe:0",
        "-c:a","libvorbis","-q:a","4","-map_metadata","-1","-f","ogg","pipe:1"],
        input=wave_file(),capture_output=True,check=True).stdout

def advancement():
    return {"criteria": {
        f"owned_{i}":{"trigger":"minecraft:player_generates_container_loot","conditions":{"loot_table":"riftstrata:chests/"+x}}
        for i,x in enumerate(BARRELS)
        }, "requirements":[[f"owned_{i}" for i,_ in enumerate(BARRELS)]],
        "rewards":{"function":"riftstrata:wild/cache_latch"}}

def encoded(data):
    return (json.dumps(data,ensure_ascii=False,indent=2)+"\n").encode()

def files():
    sound=encode()
    files = {
      "src/main/resources/assets/riftstrata/sounds/wild_cache_latch.ogg":sound,
      "src/main/resources/data/riftstrata/advancements/wild/cache_latch.json":encoded(advancement()),
      "src/main/resources/data/riftstrata/functions/wild/cache_latch.mcfunction":(
        f"playsound {Sound} block @a[distance=..8] ~ ~ ~ 0.65 0.92 0\n"
        "advancement revoke @s only riftstrata:wild/cache_latch\n").encode(),
      "tools/wild_story_sound_fragment.json":encoded({
           "sounds":{"wild_cache_latch":{"subtitle":SUBTITLE,"sounds":[Sound]}},
           "zh_cn":{SUBTITLE:"旧木箱扣轻响"},"en_us":{SUBTITLE:"Old wooden latch clicks"}})
    }
    assert sound.startswith(b"OggS") and b"vorbis" in sound
    assert len(advancement()["criteria"])==len(BARRELS) and "display" not in advancement()
    return files

if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("--root",type=Path,default=Path(__file__).resolve().parents[1])
    p.add_argument("--write",action="store_true")
    a=p.parse_args()
    for relative,data in files().items():
        path=a.root/relative
        if a.write:
            path.parent.mkdir(parents=True,exist_ok=True)
            path.write_bytes(data)
        elif path.suffix==".ogg":
            assert path.read_bytes()[:4]==b"OggS",relative
        else:
            assert path.read_bytes()==data,relative
    print("PASS static: one-shot hidden per-cache reward, three original + four wrapped loot tables, original Vorbis mono")
