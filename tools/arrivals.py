"""Original 20 Hz entrance choreography and procedural mono sound design.
Run with --audio to rebuild the Ogg masters (FFmpeg/libvorbis). No external samples.
"""
from math import sin, pi, exp, tanh
from pathlib import Path
import array, json, random, subprocess, sys
from rig import ASSETS, save
from locale_source import read_locales, apply_contextual_copy

# Each tuple is (start tick, Hz, end Hz, decay seconds, amplitude, noise mix).
# Poses are in Blockbench degrees, sixteenths of a block and local scale factors.
def rotation(axis,*v):
    return ('rotation',[[a if i==axis else 0 for i in range(3)] for a in v])

def lift(*v):
    return ('position',[[0,y,0] for y in v])

def size(*v):
    return ('scale',[[x,x,x] if isinstance(x,(int,float)) else x for x in v])

clips={}
def cue(key,title,english,times,parts,voices):
    bones={}
    for bone,track in parts.items():
        channel,values=track
        assert len(values)==len(times)
        bones[bone]={channel:{str(t/20):v for t,v in zip(times,values)}}
    clips[key]=(title,english,times[-1],bones,voices)

cue('frost','冰甲崩裂，巨拳落地','Ice fractures and fists land',[0,8,17,23,29,36],{
    'root':lift(-13,-10,2,-2,1,0),'torso':rotation(0,38,32,-13,9,-3,0),
    'left_arm':rotation(0,-64,-88,-119,-15,-27,0),'right_arm':rotation(0,-53,-71,-130,-18,-24,0),
    'head':rotation(0,29,15,-18,7,1,0),'core':size(.4,.7,1.24,1.12,.96,1)},
    [(0,90,34,.45,.8,.46),(8,1620,560,.13,.33,.48),(10,2400,1200,.09,.2,.6),(17,452,510,.34,.42,.02),(23,128,31,.23,1.3,.31)])
cue('ray','裂隙鳐振翅长鸣','Rift Ray unfurls its wings',[0,6,14,21,27,32],{
    'root':lift(19,12,-5,1,4,0),'body':rotation(0,28,17,-16,-6,4,0),
    **{side+'_'+bone:rotation(2,*[sign*x for x in angles])
       for side,sign in [('left',1),('right',-1)]
       for bone,angles in [('root',[59,76,-26,12,-8,0]),('mid',[32,40,-11,-8,6,0]),('tip',[21,33,14,-30,10,0])]}},
    [(0,852,318,.71,.42,.05),(4,416,738,.58,.36,.02),(6,140,46,.41,.41,.86),(14,323,177,.42,.67,.24),(21,620,842,.34,.27,.03)])
cue('eye','瞳孔收缩，血管震颤','Iris contracts with a wet tremor',[0,5,12,17,23,30],{
    'root':rotation(2,-64,-48,13,-8,5,0),'core':size(.48,.71,1.13,.92,1.05,1),
    'iris':size([.2,.04,.2],[.6,.15,.6],1.2,.36,1.1,1),
    **{'vein%d_0'%i:rotation(0,42,32,(-1)**i*29,-11,7,0) for i in range(5)}},
    [(0,68,120,.35,.63,.24),(5,112,42,.19,.85,.1),(12,880,238,.17,.7,.42),(17,140,49,.22,.93,.15),(23,502,221,.15,.45,.35)])
cue('deer','雪地脚步与巨鹿咆哮','Heavy steps and an antlered roar',[0,8,16,23,32,42],{
    'hips':lift(2,-3,1,-2,2,0),'legL':rotation(0,-34,9,26,0,0,0),'legR':rotation(0,22,-4,-31,0,0,0),
    'spine':rotation(0,23,14,28,-21,-11,0),'head':rotation(1,-33,-18,15,0,6,0),
    'jaw':rotation(0,2,4,9,42,28,0),'armL':rotation(2,-3,0,-10,-52,-24,0),'armR':rotation(2,3,0,10,52,24,0)},
    [(0,180,59,.19,.68,.65),(8,101,27,.22,1,.42),(16,86,30,.23,.96,.3),(21,103,51,.84,.84,.24),(23,211,92,.63,.54,.32),(25,317,116,.45,.27,.28)])
cue('slime','凝胶聚合，皇冠弹起','Gel coalesces and a crown bounces',[0,5,11,16,20,25,30],{
    'body':size([1.27,.14,1.27],[1.36,.41,1.36],[.76,1.29,.76],[1.22,.65,1.22],[.91,1.15,.91],[1.05,.93,1.05],1),
    'royal':lift(16,6,-4,12,-1,3,0),'face':rotation(2,-18,-7,12,-6,4,-2,0)},
    [(0,89,291,.21,.65,.14),(5,130,482,.17,.75,.04),(11,567,191,.32,.56,.08),(16,176,43,.18,.98,.49),(20,1240,1230,.25,.36,.03),(25,852,849,.16,.26,.02)])
cue('eater','地层撕裂，颚齿咬合','Rock tears and jaws snap',[0,7,14,18,26,38],{
    'plate':rotation(2,-20,19,-10,15,-6,0),'eyes':size(.3,.7,1.2,.83,1.1,1),
    'upper':rotation(0,-5,-28,-48,2,-21,0),'lower':rotation(0,4,33,53,-3,17,0)},
    [(0,76,33,.79,.94,.54),(7,270,91,.3,.56,.63),(14,570,207,.26,.51,.3),(18,183,45,.21,1.05,.7),(26,97,37,.55,.79,.44)])
cue('brain','双脑搏动，神经展开','Twin lobes pulse and unfold',[0,6,12,19,25,31,36],{
    'root':lift(-9,-3,4,1,5,2,0),'midline':rotation(1,76,43,-16,8,-4,2,0),
    **{side:rotation(2,*[sign*v for v in [42,27,-19,5,-14,3,0]]) for side,sign in [('left',1),('right',-1)]},
    **{side+'_nerve_'+str(i):rotation(0,-62+i*9,-38,34,-15,21,-7,0) for side in ['left','right'] for i in range(3)}},
    [(0,214,192,.8,.4,.04),(1,221,199,.82,.4,.04),(6,94,32,.18,.84,.16),(12,122,58,.23,.87,.1),(19,438,550,.42,.4,.08),(25,108,43,.19,.91,.12)])
cue('machine','齿轮逐级啮合，电弧放电','Gears lock and an arc discharges',[0,5,11,16,24,32,40],{
    'carapace':rotation(2,-25,-25,12,12,-5,-5,0),'mandible':rotation(0,0,15,37,37,-5,11,0),
    'spine':lift(-4,-4,1,1,4,0,0),'lamp':size(.16,.7,1.36,.5,1.23,.87,1)},
    [(0,66,246,1.25,.47,.08),(5,292,112,.09,.81,.36),(11,366,121,.1,.88,.37),(16,452,173,.12,.96,.33),(24,1440,69,.32,.69,.69),(32,111,31,.25,.87,.18)])
cue('abyss','海妖龙低吟，鳃鳍舒展','A deep call and flaring gills',[0,8,16,23,32,40],{
    'skull':rotation(2,-35,-18,21,-9,4,0),'jaw':rotation(0,0,15,44,31,9,0),
    'ruff_port':rotation(1,-53,-32,24,6,-11,0),'ruff_starboard':rotation(1,53,32,-24,-6,11,0),
    **{'fin_'+side+str(i):rotation(2,sign*42,sign*36,sign*(i*8-21),-sign*18,sign*6,0)
       for side,sign in [('p',1),('s',-1)] for i in range(4)}},
    [(0,93,46,1.55,.7,.08),(2,186,91,1.12,.38,.03),(8,416,233,.98,.41,.01),(16,286,315,.81,.45,.02),(23,595,292,.4,.17,.12),(32,108,71,.36,.41,.25)])
cue('moon','天界和弦，双掌开启','Celestial chord and opening palms',[0,10,20,29,38,46,52],{
    'root':lift(24,17,4,-2,2,0,0),'head':rotation(0,32,26,17,-14,-6,3,0),
    **{side+'_shoulder':rotation(2,*[sign*x for x in [53,49,25,-18,-8,4,0]]) for side,sign in [('left',1),('right',-1)]},
    **{side+'_wrist':rotation(1,*[sign*x for x in [65,51,45,14,-12,5,0]]) for side,sign in [('left',1),('right',-1)]},
    **{side+'_digit_'+str(i):rotation(0,54,54,49,18+i*7,-11,4,0) for side in ('left','right') for i in range(4)}},
    [(0,65,65,2,.6,.04),(1,131,131,2,.35,.02),(10,196,196,1.6,.43,.01),(20,294,294,1.3,.37,.01),(29,392,392,.98,.45,.02),(38,784,779,.62,.35,.06),(38,93,32,.52,.75,.18)])

def audio(path,ticks,voices):
    rate=44100
    pcm=array.array('h')
    rng=random.Random(path.stem)
    noise=0
    for frame in range(ticks*rate//20):
        now=frame/rate
        noise=noise*.82+rng.uniform(-.48,.48)
        amp=0
        for start,f,g,decay,weight,mix in voices:
            t=now-start/20
            if t<0: continue
            phase=2*pi*(g*t+(f-g)*decay*(1-exp(-t/decay)))
            tone=sin(phase+.18*sin(25*t))+.29*sin(2.01*phase)+.11*sin(3*phase)
            amp+=min(1,t*130)*exp(-t/decay)*weight*((1-mix)*tone+mix*noise)
        pcm.append(round(27700*tanh(amp)*min(1,(ticks/20-now)*7)))
    subprocess.run(['ffmpeg','-loglevel','error','-y','-f','s16le','-ar',str(rate),'-ac','1','-i','-',
                    '-c:a','libvorbis','-q:a','5','-fflags','+bitexact',str(path)],input=pcm.tobytes(),check=True)

if __name__=='__main__':
    sounds=json.loads((ASSETS/'sounds.json').read_bytes())
    atlas={}
    for key,(zh,en,ticks,bones,voices) in clips.items():
        name='arrival_'+key
        atlas['arrival.'+key]=dict(loop=False,animation_length=ticks/20,bones=bones)
        sounds[name]=dict(subtitle='riftstrata.'+name,sounds=['riftstrata:'+name])
        if '--audio' in sys.argv: audio(ASSETS/'sounds'/(name+'.ogg'),ticks,voices)
    save('animations/arrivals.animation.json',dict(format_version='1.8.0',animations=atlas))
    save('sounds.json',sounds)
    for lang, text in read_locales(ASSETS).items():
        file='lang/'+lang+'.json'
        for key,entry in clips.items(): text['riftstrata.arrival_'+key]=entry[lang=='en_us']
        text['riftstrata.attuned']=('已共鸣 · 开战获得 %1$s %2$s 秒' if lang=='zh_cn'
            else 'Attuned · Gain %1$s for %2$s seconds on summon')
        for item,zh,en in [('worm_food','腐化裂谷的哭泣黑曜石','crying obsidian in a Corruption Rift'),
                            ('bloody_spine','猩红巢域的红石块','a redstone block in a Crimson Nest'),
                            ('mechanical_worm','远古驿站的红石灯','a redstone lamp in an Ancient Waystation'),
                            ('abyssal_conch','深渊海沟的海晶灯','a sea lantern in an Abyss Trench')]:
            text['item.riftstrata.'+item+'.attune']=('潜行使用'+zh+' · 开战获得 %1$s %2$s 秒'
                if lang=='zh_cn' else 'Sneak-use on '+en+' · %1$s for %2$s seconds at battle start')
        for key,zh,en in [('brace','保持潜行','Hold sneak'), ('up','仰头望天','Look up'),
                          ('face','直视巨眼','Face the eye'), ('run','保持疾跑','Sprint'),
                          ('away','背对巨脑','Turn away from the brain'), ('dive','潜入水下','Submerge'),
                          ('success','共鸣成功','Resonance')]:
            text['arrival.riftstrata.'+key]=(zh+' · %1$s %2$s 秒' if lang=='zh_cn' else en+' · %1$s %2$ss')
        apply_contextual_copy(text, lang)
        save(file,text)
