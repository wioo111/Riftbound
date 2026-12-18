"""Turn longitudinal scans into bevelled plates, articulated mandibles and eyes."""
from rig import *
profile=json.loads((ROOT/'art/eater_of_worlds/profile.json').read_bytes())
colors.update(shell='59407c',violet='7852a0',rim='a57dc3',joint='30213f',socket='321739',
              light='cafa56',glint='fcffbe',pupil='302040',bone='f2d28e',root='a66455',gum='aa385a')
def block(node,x,y,z,w,h,d,mat,angle=0):
    box(node,[x,y+9,z],[w,h,d],mat,[angle,0,0] if angle else None)

def eye(side,y,z,r):
    node='eyes'
    for depth,size,col in [(0,8,'socket'),(.7,6,'violet'),(1.3,5,'light'),(1.8,3,'pupil')]:
        block(node,side*(r+depth),y,z,2,size,size if size!=3 else 2,col)
    block(node,side*(r+2.45),y+1,z-1,1,1,1,'glint')

for kind in ['head','body','tail','spit']:
    bones.clear()
    bone('aim',[0,9,0])
    bone('plate',[0,9,0],'aim')
    bone('eyes',[0,9,0],'plate')
    for sign,part in [(1,'upper'),(-1,'lower')]:
        bone(part,[0,9+sign*5,-6],'plate')
    if kind=='spit':
        block('plate',0,0,0,6,6,6,'light')
        block('plate',0,0,0,8,4,4,'violet')
        block('plate',0,0,0,4,8,4,'light')
    else:
        for i,(t,x,y) in enumerate(profile[kind]):
            if kind=='head' and t>0: continue
            z={'body':-t-2,'head':-t-5,'tail':t+2}[kind]
            w,h=round(x*3.2),round(y*2.35)
            mat=['joint','shell','violet','rim','violet','shell','joint'][i%7]
            for inset in (0,2):
                block('plate',0,0,z,max(2,w-2*inset),max(2,h-4+2*inset),2,mat)
        for s in (-1,1):
            eye(s,-1,0,round(profile['eyeball'][1][1]))
            for t in (-1,1):
                block('plate',s*6,t*4,3,3,3,3,'socket')
                block('eyes',s*7,t*4,3,2,2,2,'light')
        block('plate',0,9,2,5,3,6,'shell',-18)
        block('plate',0,10,4,3,2,5,'rim',-24)
        if kind=='head':
            block('plate',0,0,-6,11,12,3,'gum')
            block('plate',0,0,-7,9,9,2,'socket')
            block('eyes',0,0,-8,7,7,2,'light')
            block('eyes',0,0,-9,2,5,1,'pupil')
            block('eyes',-1,2,-9.6,2,1,1,'glint')
            for sign,part in [(1,'upper'),(-1,'lower')]:
                for t,x,y in profile['head']:
                    if t<=0:continue
                    size=max(1,round(x*2))
                    block(part,0,sign*(y*1.55-size*.35),-6-t,size+1,size,3,
                          'root' if t<=2 else 'bone',sign*(25 if t<5 else -28 if t>8 else 0))
                for s in (-1,1):
                    block(part,s*3.5,sign*4,-9,2,2,5,'bone',sign*12)
                    block(part,s*3.5,sign*3.6,-12,1,2,3,'bone',-sign*28)
        if kind=='tail':
            block('plate',0,0,16,3,3,6,'bone')
            for s in (-1,1):block('plate',0,s*4,11,3,2,8,'rim',s*28)
    save('geo/eater_'+kind+'.geo.json',{'format_version':'1.12.0','minecraft:geometry':[dict(
        description=dict(identifier='geometry.eater_'+kind,texture_width=N,texture_height=N,
                         visible_bounds_width=4,visible_bounds_height=4,visible_bounds_offset=[0,.5,0]),
        bones=list(bones.values()))]})
    print(kind,sum(len(b['cubes']) for b in bones.values()))
clip('swim',28,{'plate':{0:[0,0,-4],14:[0,0,4],28:[0,0,-4]},
    'upper':{0:zero,14:[7,0,0],28:zero},'lower':{0:zero,14:[-7,0,0],28:zero},
    'eyes.scale':{0:[1,1,1],22:[1,1,1],24:[1,.3,1],26:[1,1,1]}},True)
clip('bite',14,{'upper':{0:zero,6:[22,0,0],10:[-6,0,0],14:zero},
    'lower':{0:zero,6:[-22,0,0],10:[6,0,0],14:zero},
    'plate':{0:zero,6:[0,0,-12],10:[0,0,8],14:zero}},True)
clip('flinch',8,{'plate':{0:zero,2:[0,0,17],5:[0,0,-9],8:zero}})
save('animations/eater.animation.json',dict(format_version='1.8.0',animations=clips))
path=ASSETS/'textures/entity'
atlas.save(path/'eater.png')
glow=Image.new('RGBA',atlas.size)
for mat,rect in regions:
    if mat in ('light','glint'):glow.paste(atlas.crop(rect),rect)
glow.save(path/'eater_glowmask.png')
