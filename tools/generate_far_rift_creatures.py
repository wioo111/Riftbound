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
                 'right_tip':hurt([0,0,-17],[0,0,9]),'head':hurt([10,0,0],[-4,0,0]),
                 'left_hind':hurt([0,0,34],[0,0,-17]),'right_hind':hurt([0,0,-40],[0,0,12]),
                 'left_hind_tip':hurt([0,0,-20],[0,0,8]),'right_hind_tip':hurt([0,0,24],[0,0,-6])},
                {'root':fall([6,0,12],[16,0,46],[35,0,68]),'root.position':fall([0,-1,0],[0,-.1,0],[0,-.5,0]),
                 'left':fall([0,0,40],[0,0,70],[0,0,83]),'right':fall([0,0,-17],[0,0,-65],[0,0,-81]),
                 'left_tip':fall([0,0,-22],[0,0,-45],[0,0,-58]),'right_tip':fall([0,0,8],[0,0,35],[0,0,48]),
                 'abdomen':fall([10,0,0],[21,0,0],[33,0,0]),
                 'left_hind':fall([0,0,15],[0,0,38],[0,0,62]),'right_hind':fall([0,0,-9],[0,0,-35],[0,0,-72]),
                 'left_hind_tip':fall([0,0,-10],[0,0,-19],[0,0,-33]),'right_hind_tip':fall([0,0,8],[0,0,26],[0,0,35])}),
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
    r = Rig('crystal_butterfly',2.4,1.8,256)
    r.bone('root',[0,3,0])
    r.box('root',[-1,2,-3],[2,2,5],'chitin')
    r.bone('head',[0,3,-3],'root')
    r.box('head',[-1,2,-5],[2,2,2],'crystal')
    r.bone('abdomen',[0,3,1],'root')
    r.box('abdomen',[-1,2,1],[2,2,6],'blue')
    r.box('abdomen',[-.5,2,7],[1,1,1],'tip')
    tracks={'root.position':loop(12,[0,0,0],[0,.65,0]),'abdomen':loop(12,[0,0,0],[5,0,0])}
    perch={'abdomen':loop(40,[0,0,0],[2,0,0]),'head':loop(40,[0,0,0],[3,0,0])}
    unfold={}
    for side,n in [(-1,'left'),(1,'right')]:
        r.bone(n+'_antenna',[side*.6,4,-4],'head')
        r.box(n+'_antenna',[side*.6-.5,4,-8],[1,1,4],'vein',[18,side*22,side*14])
        r.box(n+'_antenna',[side*.6-.5,4,-9],[1,1,1],'tip',[18,side*22,side*14])
        tracks[n+'_antenna']=loop(12,[0,0,0],[2,0,side*7],[0,0,-side*5])
        perch[n+'_antenna']=loop(40,[0,0,0],[0,0,side*4])
        # Fine bent legs are visible in profile; no extra body or joint bulk.
        for j,z in enumerate([-2,0,2]):
            r.box('root',[min(side,side*3),1,z],[2,1,1],'joint',[0,0,-side*(27+j*5)],[side,2,z])
        def wing(bone,x0,y,z,w,h,d,pigment,angle=0):
            r.box(bone,[min(side*x0,side*(x0+w)),y,z],[w,h,d],pigment,[0,side*angle,0])
            u,v=r.bones[bone]['cubes'][-1]['uv']
            for xx in range(2*(w+d)):
                for yy in range(h+d):
                    q=(u+xx,v+yy);pix=r.texture.getpixel(q)
                    if not pix[3]:continue
                    # Gradient from denser dark root to luminous fractured rim.
                    glow=max(0,min(1,(x0+xx%max(1,w))/15))
                    rib=abs(((xx+yy*2)%11)-5)<1
                    tint=(round(18*glow),round(35*glow),round(39*glow))
                    alpha=205 if rib else round(116+62*glow)
                    r.texture.putpixel(q,tuple(min(255,c+t) for c,t in zip(pix[:3],tint))+(alpha,))
                    if rib and glow>.55:r.glow.putpixel(q,(130,190,245,120))
        # Four primary independent lobes: large forward, long slender hindwings,
        # each with separate trailing tip and irregular crystalline facets.
        r.bone(n,[side,3,-1],'root')
        wing(n,1,3,-8,8,1,10,'crystal',-14)
        wing(n,7,3,-9,6,1,8,'blue',-24)
        r.bone(n+'_tip',[side*9,3,-4],n)
        wing(n+'_tip',9,3,-8,5,1,6,'tip',-27)
        wing(n+'_tip',12,3,-6,3,2,2,'vein',-40)
        wing(n+'_tip',10,3,-10,2,2,2,'crystal',-36)
        r.bone(n+'_hind',[side,3,2],'root')
        wing(n+'_hind',1,3,2,6,1,8,'blue',23)
        wing(n+'_hind',6,3,5,5,1,8,'crystal',30)
        r.bone(n+'_hind_tip',[side*7,3,7],n+'_hind')
        wing(n+'_hind_tip',7,3,8,4,1,7,'tip',37)
        wing(n+'_hind_tip',9,3,12,2,2,4,'vein',45)
        tracks[n]=loop(12,[0,0,side*7],[0,0,-side*58],[0,0,side*45])
        tracks[n+'_tip']=loop(12,[0,0,0],[0,0,-side*14],[0,0,side*11])
        tracks[n+'_hind']={0:[0,0,-side*8],3:[0,0,-side*40],6:[0,0,-side*22],9:[0,0,side*34],12:[0,0,-side*8]}
        tracks[n+'_hind_tip']=loop(12,[0,0,side*6],[0,0,-side*11],[0,0,side*15])
        for bone,angle in [(n,82),(n+'_hind',75),(n+'_tip',6),(n+'_hind_tip',9)]:
            perch[bone]=loop(40,[0,0,side*angle],[0,0,side*(angle-2)])
            delay=0 if bone==n else 3 if bone==n+'_hind' else 2
            unfold[bone]={0:[0,0,side*angle],4+delay:[0,0,side*35 if bone==n or bone==n+'_hind' else 0],10:[0,0,side*7 if bone==n else 0],12:[0,0,side*7 if bone==n else 0]}
    r.clip('fly',12,tracks)
    r.clip('perch',40,perch)
    r.clip('unfold',12,unfold,False)
    r.output()
    # Stable alternative translucent wing pigment only; body, highlights, geometry,
    # and UV layout remain identical. All variants get matching glow resources.
    for suffix,mix in [('violet',(1.14,.83,1.00)),('teal',(.78,1.18,1.05))]:
        other=r.texture.copy()
        for yy in range(r.atlas_size):
            for xx in range(r.atlas_size):
                p=other.getpixel((xx,yy))
                if 0<p[3]<255:other.putpixel((xx,yy),tuple(min(255,round(c*f)) for c,f in zip(p[:3],mix))+(p[3],))
        other.save(ASSETS/f'textures/entity/crystal_butterfly_{suffix}.png')
        r.glow.save(ASSETS/f'textures/entity/crystal_butterfly_{suffix}_glowmask.png')

def whale():
    # Model-space 16 units per block. An adult has a 14-block longitudinal
    # silhouette; the core stays inside a separately tested passive hull.
    r = Rig('floating_whale',16,7,1024)
    r.bone('root',[0,49,0])
    r.bone('mantle',[0,49,0],'root')
    # Cross-sections use a stepped ellipse, not a pile of rectangular dorsal
    # plates. Seven contiguous height bands trace a rounded whale cross-section.
    # Longitudinal stations make the rostrum blunt/round, swell at the shoulder,
    # then taper steadily into the peduncle. Pigment is evaluated in model space.
    import math
    def organic_box(bone, origin, size, color='blue', rotation=None):
        r.box(bone,origin,size,color,rotation)
        cube=r.bones[bone]['cubes'][-1];u,v=cube['uv']
        ox,oy,oz=origin;w,h,d=size
        faces=[
            (d,0,w,d,lambda i,j:(ox+i,oy+h,oz+j)),
            (d+w,0,w,d,lambda i,j:(ox+i,oy,oz+j)),
            (0,d,d,h,lambda i,j:(ox,oy+h-j,oz+i)),
            (d,d,w,h,lambda i,j:(ox+i,oy+h-j,oz)),
            (d+w,d,d,h,lambda i,j:(ox+w,oy+h-j,oz+d-i)),
            (2*d+w,d,w,h,lambda i,j:(ox+w-i,oy+h-j,oz+d))]
        for fx,fy,fw,fh,xyz in faces:
            for j in range(fh):
                for i in range(fw):
                    x,y,z=xyz(i,j)
                    # A gradual deep-indigo dorsal / silver-teal belly transition.
                    belly=max(0,min(1,(46-y)/29))
                    base=tuple(a+(b-a)*belly for a,b in zip((42,66,110),(108,147,164)))
                    # A few coherent softly bounded nebula patches and fine filaments,
                    # continuous over adjacent body stations; no per-box random speckle.
                    side=1 if x>=0 else -1
                    cloud=0.
                    for cz,cy,cx,sig in [(-54,60,26,24),(-4,49,40,19),(28,64,-23,17),(-35,75,-4,12)]:
                        cloud=max(cloud, math.exp(-((z-cz)**2+(y-cy)**2*2.3+(x-cx)**2*.6)/(sig*sig)))
                    wave=math.sin(z*.12+x*.19)+math.sin(y*.23-z*.074+side)
                    filament=cloud*max(0,1-abs(wave-.25)*2.9)
                    grain=((int(x)*17+int(y)*11+int(z)*13)%11)-5
                    # Rare coherent bright nodes along the cloud filaments, not uniform dust.
                    star = cloud>.47 and belly<.35 and ((int(x)*17+int(y)*13+int(z)*29)%173==0)
                    tint=(64*cloud+35*filament+38*star,22*cloud+47*filament+45*star,
                          80*cloud+54*filament+36*star)
                    # Ventral pleats run lengthwise because phase depends on x, not z.
                    pleat=0
                    if y<35 and -89<z<40:
                        pleat=18*max(0,1-abs(math.sin((x+.035*z)*.62))*4)*belly
                    pixel=tuple(max(0,min(255,round(c+t+grain-pleat))) for c,t in zip(base,tint))+(255,)
                    r.texture.putpixel((u+fx+i,v+fy+j),pixel)
                    if star or (filament>.64 and belly<.35 and (int(z)+int(y))%7==0):
                        r.glow.putpixel((u+fx+i,v+fy+j),tuple(min(255,c+38) for c in pixel[:3])+(165 if star else 110,))
    def ellipse(bone,z,depth,width,height,center):
        # Fractions represent height bands of a faceted horizontal ellipse.
        bounds=[-1,-.79,-.50,-.18,.18,.50,.79,1]
        ys=[round(center+height*.5*t) for t in bounds]
        for k in range(7):
            mid=(bounds[k]+bounds[k+1])*.5
            w=max(4,int(width*math.sqrt(1-mid*mid)))//2*2
            organic_box(bone,[-w//2,ys[k],z],[w,ys[k+1]-ys[k],depth])
    for z,d,w,h,cy in [(-100,9,24,24,48),(-91,13,42,34,47),(-78,15,61,47,47),
                       (-63,19,73,55,46),(-44,24,78,60,46),(-20,26,77,60,47),
                       (6,22,70,53,48),(28,19,57,44,49),(47,9,43,33,49)]:
        ellipse('mantle',z,d,w,h,cy)
    # Few irregular dorsal growths, integrated at the true shoulder contour.
    for z,x,y,h,angle in [(-26,-13,74,10,-24),(-19,-8,75,14,17),(15,12,70,11,31)]:
        r.box('mantle',[x-2,y,z],[4,h,5],'crystal',[8,0,angle],[x,y,z])
        r.box('mantle',[x-1,y+h-2,z+1],[2,3,2],'tip',[8,0,angle],[x,y,z])
    r.bone('peduncle',[0,49,52],'mantle')
    ellipse('peduncle',52,12,37,29,49)
    ellipse('peduncle',64,10,28,23,49)
    r.bone('tail',[0,49,72],'peduncle')
    ellipse('tail',72,12,22,18,49)
    ellipse('tail',84,9,16,15,49)
    r.bone('fluke',[0,49,90],'tail')
    organic_box('fluke',[-12,44,88],[24,10,19])
    tracks={'root.position':loop(156,[0,0,0],[0,2.8,0]),
            'mantle':loop(156,[0,0,0],[-3,0,0],[3,0,0]),
            'peduncle':loop(156,[0,0,0],[12,0,0],[-12,0,0]),
            'tail':{0:[-6,0,0],39:[12,0,0],78:[6,0,0],117:[-13,0,0],156:[-6,0,0]},
            'fluke':{0:[-15,0,0],39:[6,0,0],78:[14,0,0],117:[-8,0,0],156:[-15,0,0]}}
    breath={'mantle':loop(32,[0,0,0],[-2,0,0]),
            'peduncle':loop(32,[0,0,0],[4,0,0]),'tail':loop(32,[-6,0,0],[-3,0,0]),
            'fluke':loop(32,[-15,0,0],[-9,0,0])}
    for side,n in [(-1,'left'),(1,'right')]:
        # Paired windows in the rounded head sit on opposite side surfaces.
        r.box('mantle',[min(side*33,side*37),47,-56],[4,4,5],'eye')
        r.bone(n+'_flipper',[side*35,37,-37],'mantle')
        organic_box(n+'_flipper',[min(side*35,side*54),31,-39],[19,12,29],rotation=[0,side*15,0])
        organic_box(n+'_flipper',[min(side*52,side*65),33,-30],[13,9,23],rotation=[0,side*22,0])
        r.bone(n+'_flipper_tip',[side*58,37,-24],n+'_flipper')
        organic_box(n+'_flipper_tip',[min(side*58,side*73),34,-23],[15,7,18],rotation=[0,side*28,0])
        organic_box(n+'_flipper_tip',[min(side*71,side*79),35,-15],[8,5,11],rotation=[0,side*35,0])
        # Thick crescent fluke lobes: deep proximal chord, taper and sweep at tips,
        # with open trailing central notch rather than a straight thin board.
        organic_box('fluke',[min(side*7,side*24),43,91],[17,11,24],rotation=[0,-side*11,0])
        organic_box('fluke',[min(side*21,side*40),44,93],[19,9,24],rotation=[0,-side*20,0])
        organic_box('fluke',[min(side*38,side*51),45,97],[13,7,20],rotation=[0,-side*28,0])
        organic_box('fluke',[min(side*49,side*56),46,102],[7,5,13],rotation=[0,-side*32,0])
        tracks[n+'_flipper']=loop(156,[0,0,side*5],[0,0,-side*12],[0,0,side*14])
        tracks[n+'_flipper_tip']=loop(156,[0,0,-side*8],[0,0,side*8],[0,0,-side*12])
        breath[n+'_flipper']=loop(32,[0,0,side*5],[0,0,side*13])
        breath[n+'_flipper_tip']=loop(32,[0,0,0],[0,0,side*5])
        for i,z in enumerate([-42,-12,17]):
            name=n+'_barbel_'+str(i); end=name+'_tip'
            x=side*(18-i*3); top=(23,25,26)[i];joint=(12,16,18)[i];tip=(3,6,11)[i]
            r.bone(name,[x,top,z],'mantle')
            r.box(name,[x-1,joint,z-1],[2,top-joint,2],'vein',[10+i*3,0,side*(7+i*3)])
            r.bone(end,[x,joint,z],name)
            r.box(end,[x-1,tip+1,z-1],[2,joint-tip-1,2],'vein',[13+i*3,0,side*(12+i)])
            r.box(end,[x-1,tip,z-1],[2,2,2],'tip')
            # Seat the two distal staggered barbels into the angled parent rod.
            if i in (1,2):
                distal=r.bones[end]
                distal['pivot']=[x,joint,z+.5]
                for cube in distal['cubes']:
                    cube['origin'][2]+=.5
                    if 'pivot' in cube:
                        old=cube['pivot']
                        cube['pivot']=[old[0],old[1],old[2]+.5]
                if i==1:distal['cubes'][1]['origin'][2]+=.5
            tracks[name]=loop(156,[0,0,side*(4+i)],[11+i,0,-side*4],[-7-i,0,side*8])
            tracks[end]=loop(156,[-7,0,0],[8+i,0,side*8],[4+i,0,-side*8])
            breath[name]=loop(32,[0,0,0],[4+i,0,side*3])
            breath[end]=loop(32,[0,0,0],[3,0,-side*3])
    r.clip('cruise',156,tracks)
    r.clip('breathe',32,breath)
    r.output()

def rock_shell():
    r=Rig('rock_shell',2.2,1.7,256)
    r.bone('root',[0,0,0])
    r.bone('carapace',[0,4,0],'root')
    mineral=[];lichen=[];dense=[]
    def marked(bone,origin,size,color,group,rotation=None):
        r.box(bone,origin,size,color,rotation)
        u,v=r.bones[bone]['cubes'][-1]['uv']; w,h,d=size
        group.append((u,v,2*(w+d),h+d))
    # Actual low rock hull: irregular overlapping slabs, displaced edges,
    # chunky fracture on the right and sloping broad dorsal mantle.
    r.box('carapace',[-7,3,-9],[14,6,18],'slate')
    r.box('carapace',[-7,7,-8],[10,4,12],'shard',[0,-7,-5],[0,7,0])
    r.box('carapace',[-3,8,-4],[10,4,12],'slate',[0,11,7],[0,8,0])
    r.box('carapace',[-5,10,-7],[9,3,9],'slate',[5,13,-8],[0,10,0])
    r.box('carapace',[1,10,1],[6,3,7],'shard',[-11,-12,9],[1,10,1])
    # Chunk-like overhanging lips conceal the tucked head and legs.
    r.box('carapace',[-7,3,-10],[14,3,4],'slate')
    r.box('carapace',[-8,4,-5],[3,4,12],'slate',[0,0,-8])
    r.box('carapace',[5,4,-7],[3,4,14],'shard',[0,0,7])
    r.box('carapace',[-7,3,6],[14,3,4],'slate')
    # Thin fracture seams interrupt the stony plates without turning them into armor stripes.
    marked('carapace',[3,10,-3],[1,2,5],'vein',mineral,[0,-15,24])
    marked('carapace',[5,7,2],[2,3,2],'tip',mineral,[7,20,8])
    marked('carapace',[-1,10,5],[1,2,3],'vein',mineral,[14,0,-18])
    r.bone('moss_growth',[-4,11,1],'carapace')
    marked('moss_growth',[-6,10,-2],[4,2,5],'slate',lichen,[0,-8,0])
    marked('moss_growth',[-6,11,3],[4,2,4],'slate',dense,[0,15,-6])
    marked('moss_growth',[-5,12,1],[1,3,1],'slate',lichen,[0,0,-12])
    marked('moss_growth',[-4,13,1],[3,1,2],'slate',lichen,[0,20,18])
    marked('moss_growth',[-3,12,4],[1,3,1],'slate',dense,[0,0,17])
    marked('moss_growth',[-4,14,4],[3,1,1],'slate',dense,[0,-12,-24])
    # Skin is finer, darker and flexible; no stone plates on the face.
    r.bone('beak',[0,5,-6],'root')
    r.box('beak',[-2,3,-10],[4,4,5],'chitin')
    r.box('beak',[-3,4,-13],[6,4,5],'joint')
    r.box('beak',[-2,3,-14],[4,2,3],'hide')
    for side in (-1,1):r.box('beak',[min(side*2,side*3),6,-12],[1,1,2],'eye')
    r.bone('tail',[0,5,7],'root')
    r.box('tail',[-2,3,7],[4,3,4],'chitin')
    r.box('tail',[-1,3,11],[2,2,2],'hide')
    walk={'carapace.position':loop(24,[0,0,0],[0,.55,0]),'tail':loop(24,[0,0,0],[0,10,0],[0,-10,0]),
          'moss_growth':loop(24,[0,0,0],[2,0,3],[-2,0,-3]),'beak':loop(24,[0,0,0],[2,4,0],[-2,-4,0])}
    # Keep every articulated part inside the solid lowered hull during the
    # finished pose, using the same names as the existing hurt/death motions.
    guard={'carapace.position':loop(12,[0,-2.7,0],[0,-2.7,0]),
           'beak.position':loop(12,[0,-1.2,6.2],[0,-1.2,6.2]),
           'tail.position':loop(12,[0,-1.2,-5.4],[0,-1.2,-5.4]),
           'moss_growth':loop(12,[0,0,0],[1,0,-1])}
    tuck={'carapace.position':{0:[0,0,0],3:[0,-.9,0],8:[0,-2.7,0]},
          'beak.position':{0:[0,0,0],3:[0,-.5,4.7],8:[0,-1.2,6.2]},
          'tail.position':{0:[0,0,0],3:[0,-.4,-3],8:[0,-1.2,-5.4]}}
    rise={'carapace.position':{0:[0,-2.7,0],3:[0,-.6,0],7:[0,.7,0],12:[0,0,0]},
          'beak.position':{0:[0,-1.2,6.2],3:[0,-1.2,6.2],7:[0,-.6,4],12:[0,0,0]},
          'tail.position':{0:[0,-1.2,-5.4],4:[0,-1.2,-5.4],8:[0,-.3,-2],12:[0,0,0]},
          'moss_growth':{0:[0,0,0],3:[0,0,7],6:[0,0,-7],9:[0,0,4],12:[0,0,0]}}
    for side,n in [(-1,'left'),(1,'right')]:
        for z,ln in [(-5,'front'),(5,'back')]:
            name=n+'_'+ln
            r.bone(name,[side*5,5,z],'root')
            r.box(name,[side*5-2,2,z-2],[4,3,4],'chitin')
            r.box(name,[side*5-2,0,z-2],[4,2,4],'joint')
            r.box(name,[side*5-2,3,z-2],[4,2,3],'hide')
            amp=15*side if z>0 else -15*side
            walk[name]=loop(24,[0,0,0],[amp,0,0],[-amp,0,0])
            rest=[-side*2,.45,0]
            guard[name+'.position']=loop(12,rest,rest)
            tuck[name+'.position']={0:[0,0,0],3:[-side,.15,0],8:rest}
            rise[name+'.position']={0:rest,4:[-side*1.5,1.5,0],8:[-side*.5,.5,0],12:[0,0,0]}
    r.clip('idle',54,{'beak':loop(54,[0,0,0],[5,6,0]),'tail':loop(54,[0,0,0],[0,-7,0]),
                      'carapace.position':loop(54,[0,0,0],[0,.16,0])})
    r.clip('walk',24,walk)
    r.clip('tuck',8,tuck,False)
    r.clip('guard',12,guard)
    r.clip('rise',12,rise,False)
    # Source-painted mineral and moss masks, with independent tint/coverage bits.
    from itertools import product
    def recolor(image,regions,base,clear=False):
        for u,v,w,h in regions:
            for j in range(h):
                for i in range(w):
                    p=image.getpixel((u+i,v+j))
                    if not p[3]:continue
                    delta=((i*11+j*7+i*j)%17)-8
                    if clear:image.putpixel((u+i,v+j),(0,0,0,0))
                    else:image.putpixel((u+i,v+j),tuple(max(0,min(255,c+delta)) for c in base)+(p[3],))
    # Base: cool crystal and patchy low moss. Dense flora is hidden only by
    # cutout alpha, preserving the stable geometry, UV, and physical dimensions.
    original=r.texture.copy(); glow=r.glow.copy()
    for amber,high in product((False,True),repeat=2):
        im=original.copy(); mask=glow.copy()
        recolor(im,mineral,(212,155,75) if amber else (106,168,193))
        recolor(mask,mineral,(248,186,100) if amber else (130,210,239))
        recolor(im,lichen,(84,116,66))
        recolor(im,dense,(68,105,70),clear=not high)
        suffix=('_amber' if amber else '')+('_moss' if high else '')
        if not suffix:r.texture=im;r.glow=mask
        else:
            im.save(ASSETS/f'textures/entity/rock_shell{suffix}.png')
            mask.save(ASSETS/f'textures/entity/rock_shell{suffix}_glowmask.png')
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
    import generate_court_guard_immersion  # independent, authored layer after base guard
    import generate_lost_sentinel_immersion  # independent authored layer after base sentinel
    import immersion_star_deer
    immersion_star_deer.deer()
    import immersion_rift_hound
    immersion_rift_hound.hound()
    import immersion_void_eel
    immersion_void_eel.eel()
