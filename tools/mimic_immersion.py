"""Original #297 model, animation and sound masters; no third-party media."""
from __future__ import annotations
import argparse, math, random, subprocess, tempfile, wave
from array import array
from pathlib import Path
from wildlife_assets import ASSET, Rig, dump, p, r, s

PALETTE="50382b 986e50 20181a 754e51 dca77c"
SOUNDS={
 "echo_sheep":("A sheep-like bleat","似羊低叫",.72),
 "echo_villager":("A muffled murmur","闷声咕哝",.58),
 "echo_animal_hurt":("A brief animal cry","短促兽鸣",.55),
 "echo_door":("Wooden hinge creaks","木门吱响",.49),
 "echo_step":("One more footstep","又一声脚步",.24),
 "voice_crack":("The borrowed voice cracks","借来的嗓音破裂",.69),
 "hurt":("Mimic rasps in pain","拟声者哑嘶",.41),
 "death":("Mimic falls limp","拟声者软倒",.73),
 "alert":("Cloth rustles","衣襟窸窣",.34),
 "action":("Claws rake","长爪横掠",.33),
}
SCALE=[1,1,1]
HIDE=[.001,.001,.001]
ZERO=[0,0,0]


def model(_palette=PALETTE):
    g=Rig("mimic",_palette);j,b=g.joint,g.box
    j("root",(0,0,0));j("mask",(0,0,0),"root");j("hunch",(0,15,1),"mask")
    b("hunch",(-4,12,-3),(8,10,6),0,(-8,0,0))
    b("hunch",(-3,19,1),(6,4,4),1,(17,0,0))
    b("hunch",(-4,13,-3),(8,2,1),3)
    j("hood",(0,22,0),"hunch")
    b("hood",(-3,21,-4),(6,6,6),0,(-9,0,0))
    b("hood",(-4,23,-4),(2,3,6),0,(0,0,-13));b("hood",(2,23,-4),(2,3,6),0,(0,0,13))
    b("hood",(-2,21,-5),(4,4,1),2);b("hood",(-3,26,-5),(6,1,4),1)
    j("coat",(0,13,1),"hunch")
    b("coat",(-4,9,-3),(8,5,6),0);b("coat",(-3,7,2),(6,4,2),1,(10,0,0))
    for sign,side in ((-1,"l"),(1,"r")):
        j("sleeve_"+side,(sign*4,20,0),"hunch")
        b("sleeve_"+side,(sign*4-1,15,-2),(3,6,4),0,(0,0,sign*9))
        b("sleeve_"+side,(sign*2-1,14,-4),(3,3,2),3,(0,0,sign*24))
        j("boot_"+side,(sign*2,12,0),"mask")
        b("boot_"+side,(sign*2-1,2,-1),(2,10,3),2)
        b("boot_"+side,(sign*2-1,0,-3),(3,3,4),1)

    j("exposed",(0,0,0),"root");j("spine",(0,13,1),"exposed")
    b("spine",(-4,10,-2),(8,10,5),2,(-12,0,0))
    b("spine",(-5,16,0),(10,4,4),0,(16,0,0))
    j("chamber",(0,16,-3),"spine")
    b("chamber",(-3,12,-4),(6,7,2),3);b("chamber",(-1,13,-5),(2,5,1),4)
    for y in (13,16,18):
        b("chamber",(-4,y,-5),(2,1,3),1,(0,0,-14))
        b("chamber",(2,y,-5),(2,1,3),1,(0,0,14))
    j("neck",(0,19,-1),"spine")
    b("neck",(-2,19,-2),(4,5,3),3,(-15,0,0));b("neck",(-1,22,-3),(2,3,2),4)
    j("crown",(0,24,-1),"neck")
    b("crown",(-3,23,-4),(6,4,6),0)
    b("crown",(-2,23,-6),(4,3,2),2);b("crown",(-1,25,-7),(2,1,1),1)
    j("jaw",(0,23,-3),"crown")
    b("jaw",(-3,19,-6),(6,2,3),3)
    b("jaw",(-3,20,-6),(1,2,4),1);b("jaw",(2,20,-6),(1,2,4),1)
    b("jaw",(-1,20,-7),(2,1,1),4)
    for sign,side in ((-1,"l"),(1,"r")):
        j("clawbase_"+side,(sign*4,18,0),"spine")
        b("clawbase_"+side,(sign*4-1,10,-1),(2,8,3),3,(0,0,sign*17))
        j("forearm_"+side,(sign*6,12,0),"clawbase_"+side)
        b("forearm_"+side,(sign*6-1,4,-1),(2,8,3),1,(0,0,sign*17))
        j("claws_"+side,(sign*8,6,-1),"forearm_"+side)
        for zz in (-2,0,2):
            b("claws_"+side,(sign*8-1,3,zz),(2,4,1),4,(-13,0,sign*14))
        j("shin_"+side,(sign*2,12,1),"exposed")
        b("shin_"+side,(sign*2-1,2,0),(2,10,3),3)
        b("shin_"+side,(sign*2-1,0,-2),(2,3,5),2)
    j("torn_hem",(0,10,2),"spine")
    b("torn_hem",(-4,6,2),(3,7,2),0,(20,0,-9))
    b("torn_hem",(1,7,3),(3,7,2),0,(27,0,11))

    def forms(duration,exposed=False):
        return (s("mask",{0:HIDE if exposed else SCALE,duration:HIDE if exposed else SCALE}),
                s("exposed",{0:SCALE if exposed else HIDE,duration:SCALE if exposed else HIDE}))

    for side,polarity in (("",1),("_left",-1)):
        g.clip("idle"+side,46,(*forms(46),r("hunch",{0:[7,0,1],18:[9,0,2],32:[6,0,0],46:[7,0,1]}),
          r("hood",{0:ZERO,17:[1,1,polarity],25:[-3,8*polarity,5*polarity],31:[-2,3*polarity,2],46:ZERO}),
          r("coat",{0:ZERO,22:[-1,0,1],46:ZERO})),True)
        g.clip("walk"+side,24,(*forms(24),r("hunch",{0:[8,0,2*polarity],6:[9,0,0],12:[7,0,-2*polarity],18:[8,0,0],24:[8,0,2*polarity]}),
          r("hood",{0:[0,0,3*polarity],9:[0,0,0],18:[-2,1,1],24:[0,0,3*polarity]}),
          r("boot_l",{0:[18,0,0],6:[0,0,0],12:[-23,0,0],18:[-7,0,0],24:[18,0,0]}),
          r("boot_r",{0:[-20,0,0],6:[-8,0,0],12:[18,0,0],18:[2,0,0],24:[-20,0,0]}),
          r("coat",{0:[2,0,0],5:[-3,0,2],12:[3,0,0],17:[-2,0,-2],24:[2,0,0]})),True)
    g.clip("lure",36,(*forms(36),r("hunch",{0:[8,0,0],36:[8,0,0]}),
        r("hood",{0:ZERO,12:[0,-1,-1],20:[1,0,0],36:ZERO}),
        r("coat",{0:ZERO,17:[-2,0,1],36:ZERO})),True)
    for name,sign in (("turn_left",1),("turn_right",-1)):
        g.clip(name,23,(
          s("mask",{0:SCALE,16:SCALE,19:HIDE,23:HIDE}),s("exposed",{0:HIDE,16:HIDE,19:SCALE,23:SCALE}),
          # No translation or rotation of root/hips on the head-only turn.
          r("hunch",{0:[8,0,0],16:[8,0,0],23:[8,0,0]}),
          r("hood",{0:ZERO,4:[0,sign*10,-sign*3],9:[0,sign*52,-sign*6],
                    13:[-4,sign*111,-sign*13],16:[-7,sign*153,-sign*18]}),
          r("spine",{16:[12,0,0],20:[55,0,0],23:[53,0,0]}),
          p("neck",{16:[0,-3,1],20:[0,2,-1],23:[0,3,-2]}),
          r("crown",{16:[2,sign*145,0],20:[-8,sign*80,-sign*7],23:[-24,0,0]}),
          r("jaw",{16:[1,0,0],19:[61,0,0],23:[48,0,0]}),
          r("clawbase_l",{16:[6,0,-6],20:[-64,0,-46],23:[-51,0,-36]}),
          r("clawbase_r",{16:[6,0,6],20:[-62,0,46],23:[-48,0,34]}),
          s("chamber",{16:[.75,.8,.8],20:[1.18,.89,1.14],23:SCALE})))
    base=(r("spine",{0:[61,0,0],24:[61,0,0]}),p("spine",{0:[0,-3,0],24:[0,-3,0]}),r("crown",{0:[-34,0,0],24:[-34,0,0]}),
          p("neck",{0:[0,3,-2],24:[0,3,-2]}),r("jaw",{0:[48,0,0],13:[40,0,0],24:[48,0,0]}))
    g.clip("exposed_idle",24,(*forms(24,True),*base,
        r("clawbase_l",{0:[-48,0,-35],24:[-48,0,-35]}),r("clawbase_r",{0:[-45,0,35],24:[-45,0,35]}),
        s("chamber",{0:SCALE,11:[1.1,.96,1.18],24:SCALE}),
        r("torn_hem",{0:ZERO,10:[7,0,3],24:ZERO})),True)
    g.clip("crawl",24,(*forms(24,True),*base,
        r("clawbase_l",{0:[-66,2,-38],12:[-29,0,-31],24:[-66,2,-38]}),
        r("clawbase_r",{0:[-29,0,31],13:[-69,-2,36],24:[-29,0,31]}),
        r("forearm_l",{0:[-16,0,3],7:[23,0,-3],17:[-28,0,12],24:[-16,0,3]}),
        r("forearm_r",{0:[23,0,3],8:[-23,0,8],19:[28,0,-11],24:[23,0,3]}),
        r("shin_l",{0:[-21,0,0],12:[43,0,1],24:[-21,0,0]}),
        r("shin_r",{0:[42,0,-1],12:[-21,0,0],24:[42,0,-1]}),
        r("torn_hem",{0:[-8,0,5],9:[11,0,-3],17:[-12,0,4],24:[-8,0,5]})),True)
    g.clip("listen",22,(*forms(22,True),
        r("spine",{0:[53,0,0],11:[40,0,3],22:[25,0,-2]}),
        r("crown",{0:[-24,0,0],11:[-9,1,-6],22:[-4,0,0]}),
        r("jaw",{0:[42,0,0],9:[28,0,0],22:[62,0,0]}),
        s("chamber",{0:SCALE,8:[1.1,1.05,1.21],20:[1.28,.91,1.26],22:SCALE}),
        r("clawbase_l",{0:[-48,0,-35],12:[-21,0,-20],22:[-7,0,-15]}),
        r("clawbase_r",{0:[-45,0,35],11:[-38,0,27],22:[23,0,41]})))
    g.clip("action",18,(*forms(18,True),
        r("spine",{0:[25,0,-2],3:[62,-11,8],8:[58,-8,4],18:[53,0,0]}),
        r("clawbase_r",{0:[-82,11,6],3:[-112,-18,8],8:[-69,-7,22],18:[-44,0,35]}),
        r("clawbase_l",{0:[-15,-8,-22],4:[-65,10,-38],18:[-48,0,-35]}),
        r("jaw",{0:[61,0,0],5:[56,0,0],18:[48,0,0]}),
        r("torn_hem",{0:ZERO,5:[22,6,13],13:[-11,0,-4],18:ZERO})))
    g.clip("attack",18,tuple((bone,channel,{round(float(time)*20):v for time,v in frames.items()})
         for bone,channels in g.clips["action"]["bones"].items() for channel,frames in channels.items()))
    g.clip("hurt",9,(r("hunch",{0:ZERO,2:[-7,0,11],5:[6,0,-4],9:ZERO}),
                    r("hood",{0:ZERO,2:[9,-8,5],6:[-5,4,0],9:ZERO}),
                    r("spine",{0:ZERO,2:[-11,0,14],5:[6,0,-3],9:ZERO}),
                    r("torn_hem",{0:ZERO,4:[14,0,6],9:ZERO})))
    for name,is_open in (("death",False),("death_exposed",True)):
        g.clip(name,19,(*forms(19,is_open),
            r("root",({0:ZERO,5:[16,0,-4],12:[62,0,8],19:[88,0,4]} if is_open else
                          {0:ZERO,5:[0,0,-11],12:[0,0,-58],19:[0,0,-87]})),
            p("root",{0:ZERO,9:[0,0,0],19:[0,-.7,0]}),
            r("hood",{0:ZERO,8:[7,11,1],19:[19,7,-4]}),
            r("coat",{0:ZERO,10:[14,0,6],19:[7,0,-2]}),
            r("clawbase_l",{0:[-48,0,-35],8:[-25,0,-48],19:[3,0,-37]}),
            r("clawbase_r",{0:[-45,0,35],8:[-31,0,31],19:[9,0,29]}),
            r("jaw",{0:[48,0,0],13:[41,0,0],19:[25,0,0]})))
    # Flatten each actual death rig against y=0, based on the minimum corner on every authored tick.
    settle={
        "death":[0,.15,.31,.46,.61,.76,1.22,1.65,2.07,2.45,2.88,3.26,3.60,3.82,4.01,4.19,4.35,4.48,5.42,6.64],
        "death_exposed":[0,.21,.42,.63,.83,1.03,1.27,1.49,1.81,2.17,2.56,2.92,3.34,3.76,4.09,4.30,4.43,4.87,5.80,6.70],
    }
    for name,ground in settle.items():
        g.clips[name]["bones"]["root"]["position"]={str(t/20):[0,round(y-.07*max(0,t-9),3),0] for t,y in enumerate(ground)}
    g.save(2.8,3.1)
    return g


def sound(cue,duration):
    rate=32000
    rng=random.Random("mimic_overture_20261224_"+cue)
    out=array("h")
    old=0.0; phase=0.0
    for i in range(round(rate*duration)):
        t=i/rate; u=t/duration
        raw=rng.uniform(-1,1);old=.90*old+.10*raw
        if cue=="echo_step":
            signal=(math.sin(2*math.pi*(84-31*u)*t)*.58+old*.8)*math.exp(-12*u)
            signal += (raw-old)*.10*math.exp(-12*max(0,u-.14)) if u>.14 else 0
        elif cue=="echo_door":
            phase+=2*math.pi*(268+96*u+21*math.sin(38*t))/rate
            signal=(.25*math.sin(phase)+.10*math.sin(2.04*phase)+old*.64)*math.sin(math.pi*u)**.55
        elif cue in {"echo_sheep","echo_villager","echo_animal_hurt","voice_crack","hurt","death"}:
            f={"echo_sheep":176,"echo_villager":113,"echo_animal_hurt":284,"voice_crack":153,"hurt":115,"death":75}[cue]
            phase+=2*math.pi*(f*(1+.15*math.sin(t*38 if cue=="echo_sheep" else t*26))*(1-.35*u))/rate
            vowel=math.sin(phase)*.26+math.sin(2*phase)*.19+math.sin(3*phase)*.08
            if cue=="voice_crack" and .34<u<.58:
                vowel+=.44*math.sin(phase*1.81)*(1+raw*.35)
            if cue=="echo_villager":
                vowel*=.78+.22*math.sin(t*30)
            signal=(vowel+old*.19)*math.sin(math.pi*u)**.7
        else:
            signal=((raw-old)*.38+old*.42)*math.sin(math.pi*u)**1.8
        edge=min(1,t/.012,(duration-t)/.035)
        out.append(round(max(-.85,min(.85,signal*.80*max(0,edge)))*32767))
    return rate,out


def audio():
    folder=ASSET/"sounds/wild/mimic";folder.mkdir(parents=True,exist_ok=True)
    with tempfile.TemporaryDirectory() as temp:
        for cue,(_en,_zh,duration) in SOUNDS.items():
            rate,out=sound(cue,duration)
            src=Path(temp)/"mono.wav"
            with wave.open(str(src),"wb") as stream:
                stream.setparams((1,2,rate,0,"NONE","not compressed"));stream.writeframes(out.tobytes())
            subprocess.run(["ffmpeg","-v","error","-y","-i",str(src),"-c:a","libvorbis","-q:a","5",
                            "-map_metadata","-1","-fflags","+bitexact",str(folder/(cue+".ogg"))],check=True)

def fragments():
    root=Path(__file__).with_name("living_mimic")
    en,zh,fx={},{},{}
    for cue,(a,b,_time) in SOUNDS.items():
        k="night.mimic."+cue;sub="subtitles.riftstrata."+k
        en[sub],zh[sub]=a,b
        fx[k]={"subtitle":sub,"sounds":[{"name":"riftstrata:wild/mimic/"+cue,"attenuation_distance":13}]}
    for f,data in (("en_us.json",en),("zh_cn.json",zh),("sounds.json",fx)):
        dump(root/f,data)

if __name__=="__main__":
    parser=argparse.ArgumentParser();parser.add_argument("--audio",action="store_true");args=parser.parse_args()
    model();fragments()
    if args.audio:audio()
