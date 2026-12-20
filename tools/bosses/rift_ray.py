"""Rift Ray. Local Z points toward the paired streamers. One unit = 1/16 block."""
from rig import *
from math import sin,cos,tau

colors.update(shell='18223e',scale='304567',ridge='516087',skin='205674',ventral='5591a5',
              pale='98cccd',membrane='236c89',rim='367d97',ink='111429',stripe='29e4d9',
              star='bcfff2',edgegold='ffab55',violet='635797')
bone('root',[0,12,0])
bone('bank',[0,12,0],'root')
bone('body',[0,12,0],'bank')
B='body'
# Rounded diamond cross-sections built from interlocking stepped plates.
for y,w,h,d,z,m in [(11,34,10,32,-1,'skin'),(12,40,7,22,-3,'scale'),(12,26,12,37,-1,'skin'),
                    (13,17,10,40,0,'shell'),(7,26,6,28,-1,'ventral'),(5,19,5,22,-2,'pale'),
                    (16,28,6,26,-2,'shell'),(18,18,6,27,0,'scale'),(21,9,4,19,-2,'shell')]:
    box(B,[0,y,z],[w,h,d],m)
for i in range(5):
    z=-12+i*6
    box(B,[0,21+(2 if i==2 else 0),z],[6,3,6],'ridge',[-12,0,0])
    box(B,[0,23+(2 if i==2 else 0),z],[2,1,4],'stripe',[-12,0,0])
# Brow and mouth. Narrow luminous chevrons read from below at 12 blocks.
box(B,[0,12,-19],[20,6,4],'shell')
box(B,[0,9,-19],[16,2,3],'ink')
box(B,[0,8,-18],[12,1,4],'pale')
box(B,[0,14,-21],[4,4,1],'stripe',[0,0,45])
bone('lantern',[0,2,0],B)
for y,w,d,m in [(3,13,13,'ink'),(2,10,10,'stripe'),(1.5,7,7,'shell'),(1,4,4,'star')]:
    box('lantern',[0,y,-1],[w,1,d],m,[0,45,0])
for side,k in [('left',1),('right',-1)]:
    def part(j,x,y,z,w,h,d,m,rx=0,ry=0,rz=0):
        box(j,[k*x,y,z],[w,h,d],m,[rx,ry*k,rz*k] if rx or ry or rz else None)
    part(B,11,14,-17,10,7,8,'scale',0,-17,-9)
    part(B,11,13,-21,8,4,2,'ink',0,-14,10)
    part(B,11,13,-22,6,2,1,'edgegold',0,-14,10)
    part(B,10,13,-22.6,2,2,1,'star',0,-14,10)
    part(B,10,16,-19,12,2,5,'shell',0,-12,10)
    # Two swept sensory fins curl around the face.
    part(B,16,10,-20,5,5,12,'skin',-12,18,0)
    part(B,14,8,-27,4,3,8,'membrane',-3,14,0)
    part(B,13,8,-31,3,2,4,'stripe',10,14,0)
    part(B,17,11,-19,2,2,13,'stripe',-12,18,0)
    for i in range(4):
        part(B,10+i*.7,18-i*.32,-10+6*i,10-i,4,8,'shell',-11,-24,-20)
        part(B,11+i*.7,20-i*.32,-11+6*i,7-i,1,4,'ridge',-11,-24,-20)
        part(B,12,5,-10+5*i,7,2,3,'ink',0,-30,19)
        part(B,12,4,-10+5*i,6,1,1,'stripe',0,-30,19)
    part(B,15,7,6,10,3,13,'ventral',0,-24,16)
    part(B,16,8,13,5,2,13,'membrane',0,-15,15)
    part(B,15,8,19,2,1,6,'stripe',0,-15,15)
    parent=B
    for label,x in [('sweep',15),('root',15),('mid',25),('tip',34)]:
        j=side+'_'+label
        bone(j,[k*x,12,(x-15)*.22],parent)
        parent=j
        if label=='sweep': continue
        for i in range(3):
            u=x+i*3
            z=(u-15)*.35
            length=round(32-(u-15)*.88)
            height=5 if x==15 else 3 if x==25 else 2
            part(j,u+1.5,12,z,5,height,length,'membrane' if i!=1 else 'skin',0,0,0)
            part(j,u+1.5,12,z-length/2,5,height+1,4,'scale',0,-13,0)
            part(j,u+1.5,12,z-length/2-2,4,2,1,'stripe',0,-13,0)
            part(j,u+1.5,12,z+length/2,4,2,4,'rim',0,14,0)
        for sign in [-1,1]:
            part(j,x+5,12+sign*(height/2+.16),(x-15)*.35-3,10,1,2,'stripe',0,-22,0)
            part(j,x+4,12+sign*(height/2+.18),(x-15)*.35+3,5,1,1,'pale',0,28,0)
            part(j,x+7,12+sign*(height/2+.22),(x-15)*.35+5,2,1,2,'star',0,45,0)
    bone(side+'_beacon',[k*41,12,10],side+'_tip')
    part(side+'_beacon',42,12,10,3,3,7,'star',0,-14,0)
    # Alternating dorsal and ventral markings on each articulated ribbon.
    parent=B
    for i in range(5):
        j=side+'_tail'+str(i)
        bone(j,[k*6,12,14+i*10],parent)
        parent=j
        w=[6,5,4,3,5][i]
        part(j,6,12,19+i*10,w,3 if i<2 else 2,12,'shell' if i!=4 else 'membrane')
        for h in [-1,1]:part(j,6,12+h*1.25,19+i*10,2,1,11,'stripe')
        if i==4:
            part(j,6,12,66,3,2,6,'star')
            part(j,8,12,61,2,1,7,'stripe',0,-25,0)

desc=dict(identifier='geometry.riftstrata.rift_ray',texture_width=N,texture_height=N,
          visible_bounds_width=14,visible_bounds_height=10,visible_bounds_offset=[0,1,0])
save('geo/rift_ray.geo.json',{'format_version':'1.12.0','minecraft:geometry':[dict(description=desc,bones=list(bones.values()))]})
for gold in [False,True]:
    skin=atlas.copy()
    mask=Image.new('RGBA',atlas.size,(0,0,0,0))
    for mat,rect in regions:
        tile=atlas.crop(rect)
        r,g,b=tile.split()
        if gold:
            if mat in ('star','stripe'): tile=Image.merge('RGB',(g,g.point(lambda x:x*.58),r.point(lambda x:x*.48)))
            elif mat in ('skin','membrane','rim','ventral','pale'): tile=Image.merge('RGB',(g,r,b))
            elif mat=='ridge': tile=Image.merge('RGB',(b,r,g))
            skin.paste(tile,rect)
        if mat in ('star','stripe','edgegold'): mask.paste(tile.convert('RGBA'),rect)
    name='rift_ray'+('_gold' if gold else '')
    skin.save(ASSETS/f'textures/entity/{name}.png')
    mask.save(ASSETS/f'textures/entity/{name}_glowmask.png')
print(len(bones),'ray bones,',sum(len(b['cubes']) for b in bones.values()),'cubes')
save('models/item/rift_ray_spawn_egg.json',dict(parent='minecraft:item/template_spawn_egg'))


# Key poses: pitch, body lift, shoulder, middle, tip, backwards rake, tail bend.
def motion(name,length,keys,loop=False):
    tracks={}
    def key(channel,t,value):
        tracks.setdefault(channel,{})[t]=[round(x,3) for x in value]
    for t,(pitch,lift,root,mid,tip,rake,bend) in keys.items():
        key('body',t,[pitch,0,0])
        key('body.position',t,[0,lift,0])
        key('lantern.scale',t,[1+abs(lift)*.045,1,1+abs(lift)*.045])
        for side,k in [('left',1),('right',-1)]:
            for j,(part,angle) in enumerate(zip(['root','mid','tip'],[root,mid,tip])):
                key(side+'_'+part,t,[pitch*.08,k*rake*(.35 if j==0 else .18),k*angle])
            pulse=1.8 if name=='call' and t in (18,30) else 1
            key(side+'_beacon.scale',t,[pulse]*3)
            for i in range(5):
                wave=tau*t/length-i*.85
                key(side+'_tail'+str(i),t,[bend*(1-i*.13)+sin(wave)*5,
                    k*((10 if i==0 else 0)+3*cos(wave))+sin(wave)*(13 if name=='weave' else 3),0])
    clip(name,length,tracks,loop)

for name,length,amp in [('hover',40,1),('turn',18,1.4)]:
    keys={}
    for i in range(9):
        a=tau*i/8
        keys[round(i*length/8)]=(3*cos(a),1.3*sin(a),amp*14*sin(a),amp*17*sin(a-.7),
            amp*19*sin(a-1.25),3,2*cos(a))
    motion(name,length,keys,True)
neutral=(0,0,0,0,0,0,0)
fold=(-9,2,44,32,18,32,-8)
tuck=(16,0,13,9,3,51,-3)
flare=(-9,1,-18,-12,18,0,6)
motion('weave',36,{0:neutral,6:(-10,1,34,16,8,16,4),12:(8,0,-14,-9,8,22,11),
    18:(5,-1,-3,11,16,28,6),24:(-8,1,28,8,0,18,-2),30:flare,36:neutral},True)
motion('call',36,{0:neutral,8:(-10,1,29,18,15,0,-4),14:neutral,18:flare,
    24:(-11,1,34,18,19,0,-4),30:flare,36:neutral})
for name,end,lock in [('windup',24,14),('windup_fast',16,8)]:
    motion(name,end,{0:neutral,lock-3:(-13,2,27,14,8,12,-6),lock:fold,
        end-3:(7,1,46,26,15,38,-4),end:tuck})
motion('dive',14,{0:tuck,4:(25,-1,8,5,4,60,-3),9:(16,0,10,4,2,54,2),14:(3,0,2,0,0,24,4)})
motion('brake',40,{0:neutral,4:flare,10:(-4,1,25,9,7,2,7),18:(1,-1,2,-15,-7,0,0),
                   24:(-2,1,-6,0,6,0,-3),31:neutral,40:(-7,1,16,8,0,0,3)})
motion('molt',50,{0:neutral,9:(12,-2,-27,-20,0,10,6),19:fold,24:(-12,3,58,44,26,17,-9),
    25:(-10,3,54,39,22,14,-8),31:flare,39:(-3,0,11,18,14,0,3),50:neutral})
motion('hurt',10,{0:neutral,3:(-11,2,20,15,-3,5,4),7:(4,-1,-4,-3,1,0,-3),10:neutral})
motion('death',20,{0:neutral,5:(-16,2,20,23,17,4,-9),12:(34,-4,-22,-20,-7,26,10),
    19:(62,-12,-40,-24,-9,38,21),20:(68,-14,-42,-25,-8,38,23)})
clips['death']['bones']['root']={'rotation':{'0.0':zero,'0.45':[0,0,20],'1.0':[0,0,87]}}
save('animations/rift_ray.animation.json',dict(format_version='1.8.0',animations=clips))
