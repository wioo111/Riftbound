"""Editable box-UV geometry, painted pixel atlases and GeckoLib clips for Far Rift."""
from pathlib import Path
import json
from PIL import Image
from rig import ASSETS, save

PALETTE = dict(hide='324864', pale='809eae', joint='28374d', antler='80dcf4', eye='ffe6a0',
               chitin='252c53', crystal='7b77c1', blue='527bc0', tip='bdf3ff', vein='667fe9', slate='5b5b6c', shard='918ca6', orange='ffc18a')


class Rig:
    def __init__(self, name, width, height, atlas_size=128):
        self.name, self.width, self.height = name, width, height
        self.bones, self.animations = {}, {}
        self.atlas_size = atlas_size
        self.texture = Image.new('RGBA', (atlas_size, atlas_size))
        self.glow = Image.new('RGBA', (atlas_size, atlas_size))
        self.x = self.y = self.row = 0

    def bone(self, name, pivot, parent=None):
        self.bones[name] = dict(name=name, pivot=pivot, cubes=[])
        if parent:
            self.bones[name]['parent'] = parent

    def box(self, bone, origin, size, color, rotation=None, pivot=None):
        w,h,d = size
        width, height = 2*(w+d), h+d
        if self.x + width > self.atlas_size:
            self.x, self.y, self.row = 0, self.y + self.row + 1, 0
        assert self.y + height <= self.atlas_size
        cube = dict(origin=origin, size=size, uv=[self.x,self.y])
        if rotation:
            cube.update(rotation=rotation,pivot=pivot or self.bones[bone]['pivot'])
        self.bones[bone]['cubes'].append(cube)
        base = bytes.fromhex(PALETTE[color])
        for x,y,a,b,lit in [(d,0,w,d,19),(d+w,0,w,d,-15),(0,d,d,h,-12),(d,d,w,h,0),(d+w,d,d,h,-6),(2*d+w,d,w,h,4)]:
            for j in range(b):
                for i in range(a):
                    bias = lit + ((i*13+j*7+i*j*5)%19)-9
                    border = i in (0,a-1) or j in (0,b-1)
                    if color in ('antler','crystal','blue','tip','vein'):
                        bias += 17 if (i+j*2)%5 == 0 else (-11 if border else 0)
                    if color == 'hide' and (i*7+j*3)%37 == 0:
                        bias += 43
                    xy = self.x+x+i,self.y+y+j
                    px = tuple(max(0,min(255,c+bias)) for c in base)+(255,)
                    self.texture.putpixel(xy,px)
                    if color in ('eye','tip') or color in ('vein','antler') and (i+j)%3 == 0:
                        self.glow.putpixel(xy,px)
        self.x += width + 1
        self.row = max(height,self.row)

    def clip(self, name, ticks, tracks, repeat=True):
        result = {}
        for key, frames in tracks.items():
            bone, _, channel = key.partition('.')
            assert bone in self.bones and max(frames) == ticks and (not repeat or frames[0] == frames[ticks])
            result.setdefault(bone,{})[channel or 'rotation'] = {str(k/20):v for k,v in frames.items()}
        self.animations[name] = dict(loop=repeat, animation_length=ticks/20,bones=result)

    def lifecycle(self):
        """Eight individually authored, non-looping reactions; final death pose holds
        before vanilla's 20-tick removal. Values remain in the original rig's model units."""
        zero = [0,0,0]
        def hurt(*poses): return dict(zip((0,2,5,8), (zero,*poses,zero)))
        def fall(*poses): return dict(zip((0,4,10,16), (zero,*poses)))
        # hurt has two intermediate poses; death has three intermediate/final poses.
        # Every entry retains its own motion chain: never substitute a generic spin.
        authored = {
            'star_deer': (
                {'torso':hurt([-8,0,9],[3,0,-3]), 'neck':hurt([17,0,-8],[-4,0,2]),
                 'left_ear':hurt([0,0,-25],[0,0,-8]), 'right_ear':hurt([0,0,25],[0,0,8]),
                 'left_front':hurt([-20,0,0],[8,0,0]), 'right_back':hurt([16,0,0],[-5,0,0])},
                {'root':fall([4,0,13],[9,0,50],[5,0,78]), 'root.position':fall([0,.6,0],[1,1.9,0],[0,3,0]),
                 'neck':fall([21,0,0],[33,0,-10],[40,0,-8]), 'left_front':fall([-15,0,0],[-52,0,0],[-67,0,0]),
                 'right_front':fall([-12,0,0],[-42,0,0],[-58,0,5]), 'left_back':fall([10,0,0],[40,0,0],[53,0,0]),
                 'right_back':fall([8,0,0],[38,0,0],[48,0,-5]), 'tail':fall([0,0,10],[12,0,20],[21,0,20])}),
            'floating_whale': (
                {'mantle':hurt([6,0,8],[-3,0,-3]),'peduncle':hurt([-7,14,0],[2,-7,0]),
                 'left_flipper':hurt([0,0,-28],[0,0,12]),'right_flipper':hurt([0,0,19],[0,0,-8]),
                 'fluke':hurt([17,0,0],[-8,0,0])},
                {'root':fall([3,0,5],[5,0,9],[6,0,12]), 'root.position':fall([0,0,0],[0,1,0],[0,3,0]),
                 'peduncle':fall([-4,3,0],[4,2,0],[8,0,0]), 'left_flipper':fall([0,0,10],[4,0,18],[8,0,30]),
                 'right_flipper':fall([0,0,-10],[4,0,-18],[8,0,-30]),'fluke':fall([4,0,0],[8,0,0],[10,0,0])}),
            'crystal_butterfly': (
                {'root':hurt([-9,0,16],[7,0,-7]),'left':hurt([0,0,-53],[0,0,19]),
                 'right':hurt([0,0,26],[0,0,-22]),'left_tip':hurt([0,0,32],[0,0,-10]),
                 'right_tip':hurt([0,0,-17],[0,0,9]),'head':hurt([10,0,0],[-4,0,0])},
                {'root':fall([6,0,12],[16,0,46],[35,0,68]),'root.position':fall([0,-1,0],[0,-.1,0],[0,-.5,0]),
                 'left':fall([0,0,40],[0,0,70],[0,0,83]),'right':fall([0,0,-17],[0,0,-65],[0,0,-81]),
                 'left_tip':fall([0,0,-22],[0,0,-45],[0,0,-58]),'right_tip':fall([0,0,8],[0,0,35],[0,0,48]),
                 'abdomen':fall([10,0,0],[21,0,0],[33,0,0])}),
            'rock_shell': (
                {'carapace':hurt([-7,0,7],[3,0,-2]),'beak.position':hurt([0,0,2],[0,0,.7]),
                 'left_front':hurt([-20,0,0],[8,0,0]),'right_front':hurt([-20,0,0],[8,0,0]),
                 'tail':hurt([0,18,0],[0,-7,0])},
                {'root':fall([3,0,4],[6,0,14],[7,0,26]),'root.position':fall([0,.3,0],[0,1.7,0],[0,3.1,0]),
                 'carapace':fall([4,0,0],[8,0,-7],[14,0,-12]),'beak.position':fall([0,0,1],[0,0,2],[0,0,2.6]),
                 'left_front':fall([-15,0,0],[-32,0,0],[-55,0,5]),'right_front':fall([-15,0,0],[-30,0,0],[-50,0,-4]),
                 'left_back':fall([12,0,0],[34,0,0],[48,0,-5]),'right_back':fall([12,0,0],[33,0,0],[47,0,5])}),
            'rift_hound': (
                {'shoulder':hurt([-8,0,10],[4,0,-4]),'head':hurt([12,-10,0],[-3,6,0]),
                 'jaw':hurt([19,0,0],[5,0,0]),'haunch':hurt([5,0,-9],[-3,0,4]),
                 'left_fore':hurt([-24,0,0],[8,0,0]),'right_hind':hurt([18,0,0],[-6,0,0])},
                {'root':fall([5,0,-12],[12,0,-49],[6,0,-76]),'root.position':fall([0,1.4,0],[-1,3.3,0],[0,3.8,0]),
                 'left_fore':fall([-14,0,0],[-47,0,0],[-60,0,0]),'right_fore':fall([-14,0,0],[-36,0,0],[-52,0,0]),
                 'left_hind':fall([11,0,0],[44,0,0],[58,0,0]),'right_hind':fall([11,0,0],[37,0,0],[49,0,0]),
                 'head':fall([8,0,0],[26,0,-7],[32,0,-12]),'tail':fall([0,8,0],[20,12,0],[32,5,0])}),
            'void_eel': (
                {'head':hurt([-9,0,13],[5,0,-5]),'jaw':hurt([19,0,0],[4,0,0]),'coil_0':hurt([0,16,0],[0,-6,0]),
                 'coil_2':hurt([0,-22,0],[0,9,0]),'coil_4':hurt([0,19,0],[0,-8,0]),'tail_fin':hurt([0,-25,0],[0,12,0])},
                {'root':fall([2,0,4],[4,0,9],[6,0,13]),'root.position':fall([0,.3,0],[0,2,0],[0,3.2,0]),
                 'head':fall([4,0,0],[8,0,0],[12,0,0]),'jaw':fall([6,0,0],[12,0,0],[15,0,0]),
                 'coil_0':fall([0,9,0],[0,22,0],[0,28,0]),'coil_1':fall([0,-7,0],[0,16,0],[0,32,0]),
                 'coil_2':fall([0,3,0],[0,23,0],[0,37,0]),'coil_3':fall([0,13,0],[0,20,0],[0,36,0]),
                 'coil_4':fall([0,-8,0],[0,14,0],[0,25,0]),'tail_fin':fall([0,12,0],[0,24,0],[0,31,0])}),
            'lost_sentinel': (
                {'frame':hurt([-8,12,5],[3,-4,-2]),'lens':hurt([12,-15,0],[4,3,0]),
                 'left_arm':hurt([-18,0,-11],[6,0,4]),'right_arm':hurt([21,0,13],[-5,0,-4]),
                 'left_leg':hurt([10,0,0],[-4,0,0])},
                {'root':fall([2,0,5],[6,0,22],[9,0,48]),'root.position':fall([0,0,0],[0,1.1,0],[0,2.2,0]),
                 'left_leg':fall([-8,0,0],[-42,0,0],[-58,0,0]),'left_shin':fall([12,0,0],[68,0,0],[82,0,0]),
                 'right_leg':fall([-10,0,0],[-32,0,0],[-45,0,0]),'right_shin':fall([10,0,0],[55,0,0],[70,0,0]),
                 'frame':fall([8,0,0],[26,0,-6],[42,0,-9]),'left_arm':fall([0,0,-10],[30,0,-20],[55,0,-28]),
                 'right_arm':fall([0,0,8],[26,0,18],[49,0,25]),'lens':fall([9,0,0],[19,0,0],[30,0,0])}),
            'court_guard': (
                {'core':hurt([-8,-12,6],[4,4,-3]),'helm':hurt([14,8,0],[-4,-3,0]),
                 'right_arm':hurt([-21,0,9],[7,0,-3]),'maul':hurt([15,0,0],[-6,0,0]),
                 'left_arm':hurt([9,0,-13],[-4,0,4])},
                {'root':fall([4,0,3],[11,0,14],[24,0,24]),'root.position':fall([0,2.5,0],[0,2.9,0],[0,.6,0]),
                 'left_leg':fall([-15,0,0],[-42,0,0],[-62,0,0]),'right_leg':fall([13,0,0],[27,0,0],[38,0,0]),
                 'core':fall([8,0,0],[24,0,-8],[37,0,-12]),'helm':fall([7,0,0],[18,0,0],[30,0,0]),
                 'left_arm':fall([7,0,-5],[28,0,-13],[42,0,-19]),'right_arm':fall([15,0,10],[39,0,17],[55,0,23]),
                 'maul':fall([16,0,0],[44,0,0],[64,0,0])}),
        }
        reactions, death = authored[self.name]
        self.clip('hurt',8,reactions,False)
        self.clip('death',16,death,False)

    def output(self):
        self.lifecycle()
        save(f'geo/{self.name}.geo.json', {'format_version':'1.12.0','minecraft:geometry':[{
            'description':{'identifier':f'geometry.{self.name}','texture_width':self.atlas_size,'texture_height':self.atlas_size,
                           'visible_bounds_width':self.width,'visible_bounds_height':self.height,
                           'visible_bounds_offset':[0,self.height/3,0]},
            'bones':list(self.bones.values())}]})
        save(f'animations/{self.name}.animation.json', {'format_version':'1.8.0','animations':self.animations})
        assert self.texture.getbbox() and self.glow.getbbox()
        self.texture.save(ASSETS / f'textures/entity/{self.name}.png')
        self.glow.save(ASSETS / f'textures/entity/{self.name}_glowmask.png')


def loop(ticks, a, b, c=None):
    if c is None:
        return {0:a,ticks//2:b,ticks:a}
    return {0:a,ticks//4:b,ticks//2:a,ticks*3//4:c,ticks:a}


def deer():
    r = Rig('star_deer',2.6,2.6)
    r.bone('root',[0,0,0])
    r.bone('torso',[0,12,0],'root')
    r.box('torso',[-4,10,-8],[8,8,17],'hide')
    r.box('torso',[-4,10,-7],[8,3,13],'pale')
    r.bone('neck',[0,15,-6],'torso')
    r.box('neck',[-2.5,15,-10],[5,8,5],'hide',[-17,0,0])
    r.bone('head',[0,22,-9],'neck')
    r.box('head',[-3,21,-13],[6,5,6],'pale')
    r.box('head',[-2,21,-15],[4,3,3],'joint')
    for s, label in [(-1,'left'),(1,'right')]:
        r.box('head',[s*2.5-.5,24,-12],[1,1,1],'eye')
        r.bone(label+'_ear',[s*2,25,-8],'head')
        r.box(label+'_ear',[s*2-1,25,-9],[2,4,2],'hide',[0,0,-s*39])
        r.bone(label+'_antler',[s*2,25,-9],'head')
        r.box(label+'_antler',[s*2-.5,25,-10],[1,8,2],'antler',[9,0,-s*19])
        r.box(label+'_antler',[s*3-.5,28,-11],[1,6,1],'antler',[20,0,-s*38],[s*3,28,-10])
        r.box(label+'_antler',[s*3-.5,30,-9],[1,4,2],'antler',[-29,0,-s*52],[s*3,30,-9])
        for z,which in [(-5,'front'),(6,'back')]:
            n = label+'_'+which
            x = s*2.6
            r.bone(n,[x,13,z],'torso')
            r.box(n,[x-1.5,6,z-1.5],[3,8,3],'hide')
            r.bone(n+'_shin',[x,7,z],n)
            r.box(n+'_shin',[x-1,1,z-1],[2,7,2],'joint')
            r.box(n+'_shin',[x-1,0,z-2],[2,2,3],'pale')
    r.bone('tail',[0,15,8],'torso')
    r.box('tail',[-1.5,13,8],[3,3,5],'pale',[25,0,0])
    r.clip('idle',52,{'neck':loop(52,[0,0,0],[3,4,-3]),'left_ear':loop(52,[0,0,0],[0,18,8]),
                      'tail':loop(52,[0,0,0],[0,-17,4],[0,17,-4])})
    # Lower the antlered head, chew on two differently timed motions, then lift.
    # The original Rig helper supports finite non-looping layers; runtime abort blends to flee.
    r.clip('graze',30,{'neck':{0:[0,0,0],8:[40,0,0],12:[46,0,0],22:[41,0,0],30:[0,0,0]},
                      'head':{0:[0,0,0],8:[-11,0,3],13:[-3,2,3],17:[-12,-3,3],22:[-4,0,-3],30:[0,0,0]},
                      'left_ear':{0:[0,0,0],8:[0,12,8],15:[0,-4,3],24:[0,8,4],30:[0,0,0]},
                      'right_ear':{0:[0,0,0],11:[0,-15,-9],21:[0,-5,-4],30:[0,0,0]}},False)

    for name,ticks,amp in [('walk',24,23),('flee',12,39)]:
        tracks = {'torso.position':loop(ticks,[0,0,0],[0,.8,0]),
                  'neck':loop(ticks,[1,0,0],[7 if name=='flee' else 3,0,0])}
        for i,n in enumerate(('left_front','right_front','left_back','right_back')):
            a = amp if i in (0,3) else -amp
            tracks[n] = loop(ticks,[0,0,0],[a,0,0],[-a,0,0])
            tracks[n+'_shin'] = loop(ticks,[0,0,0],[max(3,-a),0,0],[max(3,a),0,0])
        r.clip(name,ticks,tracks)
    r.output()


def butterfly():
    r = Rig('crystal_butterfly',2,1.6)
    r.bone('root',[0,3,0])
    r.box('root',[-1,2,-3],[2,2,6],'chitin')
    r.bone('head',[0,3,-3],'root')
    r.box('head',[-1,2,-5],[2,2,2],'tip')
    r.bone('abdomen',[0,3,2],'root')
    r.box('abdomen',[-1,2,2],[2,2,5],'blue')
    tracks = {'root.position':loop(10,[0,0,0],[0,1,0]), 'abdomen':loop(10,[0,0,0],[9,0,0])}
    for s,n in [(-1,'left'),(1,'right')]:
        r.box('head',[s*.7-.35,3,-6],[1,1,2],'vein',[14,0,-s*27],[s*.7,3,-4])
        r.bone(n,[s,3,0],'root')
        r.box(n,[min(s,s*8),3,-4],[7,1,6],'crystal',[0,s*20,0])
        r.box(n,[min(s*4,s*9),3,-1],[5,1,5],'blue',[0,-s*10,0])
        r.box(n,[min(s*2,s*7),3,2],[5,1,4],'vein',[0,-s*23,0])
        r.bone(n+'_tip',[s*6,3,-1],n)
        r.box(n+'_tip',[min(s*6,s*10),3,-4],[4,1,4],'tip',[0,s*22,0])
        r.box(n+'_tip',[min(s*7,s*10),3,0],[3,1,2],'crystal',[0,-s*18,0])
        tracks[n] = loop(10,[0,0,s*12],[0,0,s*67],[0,0,-s*49])
        tracks[n+'_tip'] = loop(10,[0,0,0],[0,0,s*16],[0,0,-s*13])
    r.clip('fly',10,tracks)
    r.output()


def whale():
    # Model-space 16 units per block. An adult has a 14-block longitudinal
    # silhouette; the core stays inside a separately tested passive hull.
    r = Rig('floating_whale',16,7,1024)
    r.bone('root',[0,49,0])
    r.bone('mantle',[0,49,0],'root')
    # Curved, layered abdomen and gently rounded rostrum.
    for z,w,h,y,d in [(-100,24,19,42,18),(-82,42,31,36,20),
                      (-62,66,46,26,27),(-35,78,54,22,45),
                      (10,70,46,26,25),(35,49,32,34,22)]:
        r.box('mantle',[-w//2,y,z],[w,h,d],'blue')
        r.box('mantle',[-w//2+3,y-5,z+1],[w-6,9,d-2],'pale')
        r.box('mantle',[-w//3,y+h-2,z+2],[2*w//3,5,d-4],'hide')
    # Actual ventral keel relief: parallel, long pale ribs with narrow gaps.
    for x in [-21,-14,-7,0,7,14,21]:
        r.box('mantle',[x-1,15,-45],[2,3,67],'joint')
    # Discontinuous star-cloud freckles in painted atlas plus geometric dorsal crystals.
    for z,x,h in [(-18,-9,13),(2,10,16),(19,-8,9)]:
        r.box('mantle',[x-2,74,z],[4,h,5],'crystal',[0,0,-13 if x<0 else 12],[x,74,z])
        r.box('mantle',[x-1,74+h-2,z+1],[2,3,2],'tip')
    r.bone('peduncle',[0,48,49],'mantle')
    r.box('peduncle',[-18,34,49],[36,28,24],'blue')
    r.bone('tail',[0,48,70],'peduncle')
    r.box('tail',[-10,38,70],[20,19,24],'blue')
    r.bone('fluke',[0,48,91],'tail')
    tracks={'root.position':loop(156,[0,0,0],[0,2.8,0]),
            'mantle':loop(156,[0,0,0],[-3,0,0],[3,0,0]),
            'peduncle':loop(156,[0,0,0],[12,0,0],[-12,0,0]),
            'tail':{0:[-6,0,0],39:[12,0,0],78:[6,0,0],117:[-13,0,0],156:[-6,0,0]},
            'fluke':{0:[-15,0,0],39:[6,0,0],78:[14,0,0],117:[-8,0,0],156:[-15,0,0]}}
    breath={'mantle':loop(32,[0,0,0],[-2,0,0]),
            'peduncle':loop(32,[0,0,0],[4,0,0]),'tail':loop(32,[-6,0,0],[-3,0,0]),
            'fluke':loop(32,[-15,0,0],[-9,0,0])}
    for side,n in [(-1,'left'),(1,'right')]:
        r.box('mantle',[side*30-2,47,-63],[4,4,5],'eye')
        r.bone(n+'_flipper',[side*35,37,-36],'mantle')
        r.box(n+'_flipper',[min(side*35,side*64),32,-35],[29,9,27],'blue',[0,side*21,0])
        r.bone(n+'_flipper_tip',[side*57,36,-22],n+'_flipper')
        r.box(n+'_flipper_tip',[min(side*56,side*79),33,-18],[23,6,15],'pale',[0,side*27,0])
        r.box('fluke',[min(0,side*45),45,91],[45,5,20],'blue',[0,-side*17,0])
        r.box('fluke',[min(side*31,side*54),45,101],[23,4,17],'pale',[0,-side*25,0])
        tracks[n+'_flipper']=loop(156,[0,0,side*5],[0,0,-side*12],[0,0,side*14])
        tracks[n+'_flipper_tip']=loop(156,[0,0,-side*8],[0,0,side*8],[0,0,-side*12])
        breath[n+'_flipper']=loop(32,[0,0,side*5],[0,0,side*13])
        breath[n+'_flipper_tip']=loop(32,[0,0,0],[0,0,side*5])
        for i,z in enumerate([-37,-12,12]):
            name=n+'_barbel_'+str(i); end=name+'_tip'; x=side*(23-i*4)
            r.bone(name,[x,21,z],'mantle')
            r.box(name,[x-1,12,z-1],[2,10,2],'vein',[9,0,side*9])
            r.bone(end,[x,12,z],name)
            r.box(end,[x-1,4,z-1],[2,8,2],'vein',[11,0,side*9])
            r.box(end,[x-1,3,z-1],[2,2,2],'tip')
            tracks[name]=loop(156,[0,0,side*(4+i)],[11+i,0,-side*4],[-7-i,0,side*8])
            tracks[end]=loop(156,[-7,0,0],[8,0,side*8],[4,0,-side*8])
            breath[name]=loop(32,[0,0,0],[4+i,0,side*3])
            breath[end]=loop(32,[0,0,0],[3,0,-side*3])
    # Pigment is painted into the atlas, not a flat colour replacement.
    for y in range(r.atlas_size):
        for x in range(r.atlas_size):
            p=r.texture.getpixel((x,y))
            if p[3] and 30 < p[0] < 116 and p[2] > p[0]+45:
                cloud=((x*39+y*17+x*y*5)%103<9 and (x//11+y//17)%4==0)
                if cloud:
                    r.texture.putpixel((x,y),tuple(min(255,c+d) for c,d in zip(p[:3],(42,29,38)))+(255,))
    r.clip('cruise',156,tracks)
    r.clip('breathe',32,breath)
    r.output()

def rock_shell():
    r = Rig('rock_shell',2.2,1.7)
    r.bone('root',[0,0,0])
    r.bone('carapace',[0,5,0],'root')
    r.box('carapace',[-6,3,-8],[12,6,16],'slate')
    r.box('carapace',[-5,7,-7],[10,4,14],'shard')
    r.box('carapace',[-3,10,-5],[6,3,10],'slate')
    for side in [-1,1]:
        r.box('carapace',[side*4-1,8,-6],[2,1,12],'vein',[0,side*10,0])
    r.bone('beak',[0,5,-6],'root')
    r.box('beak',[-3,3,-12],[6,4,6],'joint')
    r.box('beak',[-2,4,-13],[4,2,3],'shard')
    r.box('beak',[-3,6,-11],[6,1,1],'eye')
    r.bone('tail',[0,5,7],'root')
    r.box('tail',[-2,3,7],[4,3,4],'shard')
    r.box('tail',[-1,3,10],[2,2,3],'slate')
    walk={'carapace.position':loop(24,[0,0,0],[0,.55,0]), 'tail':loop(24,[0,0,0],[0,10,0],[0,-10,0])}
    # Bedrock-space hull is z=-8..8; stow the beak and tail behind
    # both rim faces with a half-model-unit margin. The walk/idle rig is unchanged.
    guard={'carapace.position':loop(12,[0,-2,0],[0,-2,0]),
           'beak.position':loop(12,[0,0,5.5],[0,0,5.5]),
           'tail.position':loop(12,[0,0,-5.5],[0,0,-5.5])}
    for side,n in [(-1,'left'),(1,'right')]:
        for z,ln in [(-5,'front'),(5,'back')]:
            name=n+'_'+ln
            r.bone(name,[side*5,4,z],'root')
            r.box(name,[side*6-1.5,1,z-2],[3,5,4],'slate')
            r.box(name,[side*6-1.5,0,z-3],[3,2,4],'joint')
            amp = 21*side if z>0 else -21*side
            walk[name]=loop(24,[0,0,0],[amp,0,0],[-amp,0,0])
            guard[name+'.position']=loop(12,[-side*2,1,0],[-side*2,1,0])
    r.clip('idle',50,{'beak':loop(50,[0,0,0],[7,10,0]),'tail':loop(50,[0,0,0],[0,-10,0])})
    r.clip('walk',24,walk)
    r.clip('guard',12,guard)
    r.output()


def hound():
    r=Rig('rift_hound',2.7,1.8)
    r.bone('root',[0,0,0])
    r.bone('shoulder',[0,9,-4],'root')
    r.box('shoulder',[-5,5,-8],[10,8,10],'joint')
    r.box('shoulder',[-4,10,-5],[8,4,10],'slate')
    r.bone('haunch',[0,8,2],'shoulder')
    r.box('haunch',[-4,5,0],[8,7,9],'chitin')
    r.bone('head',[0,10,-6],'shoulder')
    r.box('head',[-4,8,-13],[8,6,7],'hide')
    r.box('head',[-3,8,-16],[6,3,5],'joint')
    r.bone('jaw',[0,9,-11],'head')
    r.box('jaw',[-3,6,-16],[6,2,6],'slate')
    r.bone('tail',[0,8,8],'haunch')
    r.box('tail',[-1,7,8],[2,3,8],'blue',[17,0,0])
    tracks={'shoulder.position':loop(16,[0,0,0],[0,1.5,0]),'head':loop(16,[0,0,0],[-5,0,0],[6,0,0])}
    for side,n in [(-1,'left'),(1,'right')]:
        r.box('head',[side*3-1,10,-13],[2,1,2],'eye')
        r.box('head',[side*3-1,12,-10],[2,6,3],'slate',[24,0,-side*20])
        r.box('jaw',[side*2-1,8,-15],[1,2,2],'pale')
        for z,end,parent in [(-5,'fore','shoulder'),(6,'hind','haunch')]:
            b=n+'_'+end
            r.bone(b,[side*3,7,z],parent)
            r.box(b,[side*3-1,1,z-1],[2,6,3],'slate',[15 if z>0 else -10,0,0])
            r.bone(b+'_paw',[side*3,2,z],b)
            r.box(b+'_paw',[side*3-1.5,0,z-2],[3,2,4],'joint')
            angle=side*32 if z<0 else -side*26
            tracks[b]=loop(16,[0,0,0],[angle,0,0],[-angle,0,0])
            tracks[b+'_paw']=loop(16,[0,0,0],[max(angle,0),0,0],[max(-angle,0),0,0])
    r.clip('idle',46,{'head':loop(46,[0,0,0],[4,-8,0]),'tail':loop(46,[0,0,0],[0,13,0],[0,-13,0])})
    r.clip('bound',16,tracks)
    r.clip('bite',12,{'jaw':{0:[31,0,0],3:[4,0,0],12:[0,0,0]},
                      'head.position':{0:[0,0,-1.1],3:[0,0,-1.5],12:[0,0,0]}},False)
    r.output()


def eel():
    r=Rig('void_eel',3.8,1.9)
    r.bone('root',[0,6,0])
    r.bone('head',[0,5,-5],'root')
    r.box('head',[-4,3,-13],[8,5,10],'chitin')
    r.box('head',[-3,7,-11],[6,3,7],'crystal')
    r.bone('jaw',[0,4,-6],'head')
    r.box('jaw',[-3,1,-13],[6,3,7],'slate')
    for side in [-1,1]:
        r.box('head',[side*3-.5,6,-12],[1,1,2],'eye')
        r.box('jaw',[side*2-.5,3,-11],[1,2,4],'tip')
    idle={'jaw':loop(30,[0,0,0],[7,0,0])}
    draw={'jaw':loop(15,[34,0,0],[34,0,0]),'head':loop(15,[8,0,0],[8,0,0])}
    snap={'jaw':loop(10,[20,0,0],[0,0,0])}
    parent='root'
    for i in range(5):
        key=f'coil_{i}'
        z=-3+i*5
        width=6-i
        r.bone(key,[0,5,z],parent)
        r.box(key,[-width/2,5-width/2,z],[width,width,6],'blue' if i%2 else 'crystal')
        r.box(key,[-1,5+width/2,z+1],[2,2,3],'vein')
        idle[key]=loop(30,[0,5*(-1)**i,0],[0,15*(-1)**i,0],[0,-15*(-1)**i,0])
        draw[key]=loop(15,[0,27-i*3,0],[0,27-i*3,0])
        snap[key]=loop(10,[0,7*(-1)**i,0],[0,-7*(-1)**i,0])
        parent=key
    r.bone('tail_fin',[0,5,22],parent)
    r.box('tail_fin',[-1,2,22],[2,6,5],'tip')
    idle['tail_fin']=loop(30,[0,0,0],[0,-22,0],[0,22,0])
    r.clip('lurk',30,idle)
    r.clip('draw',15,draw)
    r.clip('snap',10,snap)
    r.output()


def sentinel():
    r=Rig('lost_sentinel',2.3,2.8)
    r.bone('root',[0,0,0])
    r.bone('frame',[0,13,0],'root')
    r.box('frame',[-4,12,-2],[8,8,5],'slate')
    r.box('frame',[-2,14,-3],[4,5,1],'vein')
    r.box('frame',[-5,19,-1],[10,2,4],'shard')
    r.bone('lens',[0,21,0],'frame')
    r.box('lens',[-3,21,-3],[6,6,6],'chitin')
    r.box('lens',[-1,23,-4],[2,2,1],'eye')
    r.box('lens',[-1,26,1],[1,5,1],'vein',[0,0,-12])
    r.box('lens',[1,26,1],[1,3,1],'antler',[0,0,17])
    steps={'frame.position':loop(26,[0,0,0],[0,.65,0]),'lens':loop(26,[0,-12,0],[0,12,0])}
    for side,n in [(-1,'left'),(1,'right')]:
        r.bone(n+'_leg',[side*2.75,13,0],'root')
        r.box(n+'_leg',[side*2.75-1.5,5,-1],[3,8,3],'slate')
        r.bone(n+'_shin',[side*2.75,6,0],n+'_leg')
        r.box(n+'_shin',[side*2.75-1,1,-1],[2,6,2],'joint')
        r.box(n+'_shin',[side*2.75-1.5,0,-3],[3,2,5],'shard')
        r.bone(n+'_arm',[side*5,18,0],'frame')
        r.box(n+'_arm',[side*5-1,9,-1],[2,10,3],'blue')
        r.box(n+'_arm',[side*5-1.5,8,-2],[3,4,4],'slate')
        steps[n+'_leg']=loop(26,[0,0,0],[side*25,0,0],[-side*25,0,0])
        steps[n+'_shin']=loop(26,[0,0,0],[max(0,side*19),0,0],[max(0,-side*19),0,0])
        steps[n+'_arm']=loop(26,[0,0,0],[-side*12,0,0],[side*12,0,0])
    r.clip('idle',64,{'lens':loop(64,[0,-18,0],[5,35,0])})
    r.clip('patrol',26,steps)
    r.clip('hit',12,{'right_arm':{0:[-56,0,0],4:[-21,0,0],12:[0,0,0]}},False)
    r.output()


def guard():
    r=Rig('court_guard',3.3,3.7,256)
    r.bone('root',[0,0,0])
    r.bone('core',[0,14,0],'root')
    r.box('core',[-6,13,-4],[12,12,8],'blue')
    r.box('core',[-5,15,-5],[10,9,2],'shard')
    r.box('core',[-2,18,-6],[4,4,2],'vein')
    r.bone('helm',[0,25,0],'core')
    r.box('helm',[-4,25,-4],[8,7,8],'slate')
    r.box('helm',[-3,27,-5],[6,1,1],'eye')
    r.box('helm',[-5,31,-4],[10,2,8],'blue')
    for i,size in [(-4,5),(0,4),(4,5)]:
        r.box('helm',[i-1,32,-3],[2,size,3],'antler')
    for side,n in [(-1,'left'),(1,'right')]:
        r.bone(n+'_leg',[side*3.5,14,0],'root')
        r.box(n+'_leg',[side*3.5-2,2,-2],[4,12,5],'slate')
        r.box(n+'_leg',[side*3.5-2.5,0,-4],[5,3,7],'shard')
        r.bone(n+'_arm',[side*7,23,0],'core')
        r.box(n+'_arm',[side*7-2,19,-3],[5,6,6],'shard')
        r.box(n+'_arm',[side*8-2,11,-2],[4,9,5],'blue')
        r.box(n+'_arm',[side*8-2,10,-3],[4,4,7],'vein')
    r.bone('maul',[8,12,-2],'right_arm')
    r.box('maul',[7,11,-12],[2,2,15],'joint')
    r.box('maul',[4,8,-16],[8,8,6],'slate')
    r.box('maul',[4,8,-17],[8,8,1],'vein')
    r.clip('idle',50,{'helm':loop(50,[0,-8,0],[1,9,0])})
    r.clip('march',28,{'left_leg':loop(28,[0,0,0],[19,0,0],[-19,0,0]),'right_leg':loop(28,[0,0,0],[-19,0,0],[19,0,0]),
                       'core.position':loop(28,[0,0,0],[0,.8,0])})
    # Preserve the original telegraph through tick 20. The final two
    # frames swing into the already-authored tick-zero impact pose.
    contact = {'right_arm':[43,0,2], 'maul':[28,0,0], 'core':[14,-11,0]}
    def windup(start, end, previous_tick):
        t = (20 - previous_tick) / (22 - previous_tick)
        return [a + (b-a)*t for a,b in zip(start,end)]
    r.clip('lift',22,{'right_arm':{0:[0,0,0],7:[-53,0,-7],20:windup([-53,0,-7],[-131,0,-14],7),22:contact['right_arm']},
                      'maul':{0:[0,0,0],7:[-14,0,0],20:windup([-14,0,0],[-29,0,0],7),22:contact['maul']},
                      'core':{0:[0,0,0],10:[-7,10,0],20:windup([-7,10,0],[-10,12,0],10),22:contact['core']}},False)
    r.clip('slam',32,{'right_arm':{0:contact['right_arm'],4:[50,0,4],16:[23,0,0],32:[0,0,0]},
                      'core':{0:contact['core'],8:[17,-7,0],32:[0,0,0]},
                      'maul':{0:contact['maul'],9:[15,0,0],32:[0,0,0]}},False)
    r.output()


def spawns():
    dest = ASSETS.parents[1] / 'data/riftstrata/forge/biome_modifier'
    dest.mkdir(parents=True,exist_ok=True)
    for name, biomes, weight, minimum, maximum in [
        ('star_deer',['far_rift_starlit_woods','far_rift_sky_isles'],9,1,2),
        ('crystal_butterfly',['far_rift_starlit_woods','far_rift_shattered_court'],7,1,2),
        ('floating_whale',['far_rift_sky_isles'],2,1,1),
        ('rock_shell',['far_rift_void_wastes','far_rift_shattered_court'],8,1,2),
        ('rift_hound',['far_rift_void_wastes','far_rift_starlit_woods'],7,1,2),
        ('void_eel',['far_rift_void_wastes'],5,1,1),
        ('lost_sentinel',['far_rift_shattered_court','far_rift_void_wastes'],6,1,1),
        ('court_guard',['far_rift_shattered_court'],3,1,1),
    ]:
        payload = dict(type='forge:add_spawns',biomes=[f'riftstrata:{x}' for x in biomes],
                       spawners=dict(type=f'riftstrata:{name}',weight=weight,minCount=minimum,maxCount=maximum))
        (dest / f'{name}_spawns.json').write_text(json.dumps(payload,indent=2)+'\n')


if __name__ == '__main__':
    deer()
    butterfly()
    whale()
    rock_shell()
    hound()
    eel()
    sentinel()
    guard()
    spawns()
