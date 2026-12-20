"""Rig-specific GLB surface sampler. +Z of the input faces -Z in Bedrock space."""
import struct,json,math
from rig import ROOT,ASSETS,save,bones,bone,clips,clip,Image
base=ROOT/'art/eye_of_cthulhu'
b=(base/'rig.glb').read_bytes()
j=json.loads(b[20:20+struct.unpack_from('<I',b,12)[0]])
import numpy as np
data=b[28+struct.unpack_from('<I',b,12)[0]:]
def get(i):
 a=j['accessors'][i];v=j['bufferViews'][a['bufferView']]
 dim=dict(SCALAR=1,VEC2=2,VEC3=3,VEC4=4)[a['type']]
 dt=np.dtype({5126:'<f4',5123:'<u2',5125:'<u4',5121:'u1'}[a['componentType']])
 return np.ndarray((a['count'],dim),dt,data,v.get('byteOffset',0)+a.get('byteOffset',0),(v.get('byteStride',dt.itemsize*dim),dt.itemsize))

def skin(suffix):
    return np.asarray(Image.open(base/f'boss_eye_cthulhu{suffix}_v2.png').convert('RGB'))

white,red,stalk=map(skin,['','_phase2','_stalk'])
pages=[Image.new('RGB',(1024,1024)) for _ in range(2)]
glow=[Image.new('RGBA',(1024,1024)) for _ in pages]
u=v=row=0

def cube(part,xyz,size,col,hot=None,rot=None,pivot=None):
    global u,v,row
    x,y,z=size
    w,h=2*(x+z),y+z
    if u+w+2>=1024: u,v,row=0,v+row+2,0
    assert v+h<1024
    for i,img in enumerate(pages):
        rgb=tuple(int(min(255,max(0,k))) for k in col[i])
        img.paste(rgb,(u,v,u+w,v+h))
        if hot==i: glow[i].paste((*rgb,255),(u,v,u+w,v+h))
    q=dict(origin=[float(t-s/2) for t,s in zip(xyz,size)],size=size,uv=[u,v])
    if rot:q.update(rotation=rot,pivot=pivot or xyz)
    bones[part]['cubes'].append(q)
    u+=w+2
    row=max(row,h)

bone('root',[0,20,0])
bone('aim',[0,20,0],'root')
bone('core',[0,20,0],'aim')
bone('iris',[0,20,-17],'core')
bone('maw',[0,20,-14],'core')
for side in ('upper','lower'):bone(side,[0,20,-11],'maw')

def mesh(index):
    obj=j['meshes'][index]['primitives'][0]
    a=obj['attributes']
    return (get(a['POSITION'])*[.09,.09,-.09],get(a['TEXCOORD_0']),
            get(a['JOINTS_0'])[range(len(get(a['POSITION']))),get(a['WEIGHTS_0']).argmax(1)],
            get(obj['indices']).reshape(-1,3))

def samples(index):
    pos,uv,ids,tris=mesh(index)
    # Supersample triangular faces in model space and transfer their UV coordinates.
    for tri in tris:
        P=pos[tri]
        n=max(1,int(np.linalg.norm(np.ptp(P,axis=0))*1.35))
        a,b=np.triu_indices(n+1)
        weights=np.stack((a,b-a,n-b),axis=1)/n
        yield weights@P,weights@uv[tri],ids[tri][weights.argmax(1)]

def tex(img,uv):
    x,y=(uv*1023).round().clip(0,1023).astype(int)
    return img[y,x].astype(float)

# Voxelize real high-LOD shell and rear vascular strands with a 2-unit lattice.
shell={}
for index in [7,1]:
    for pts,uvs,ids in samples(index):
        for point,uv,joint in zip(np.rint(pts/2).astype(int),uvs,ids):
            x,y,z=map(int,point)
            if joint>=4 or (z<0 and x*x+y*y<29): continue
            key=(x,y,z)
            if index==1 and z<1 and key in shell: continue
            if index==7:
                # The FBX image origin is the lower left, unlike Pillow's pixel origin.
                c=tex(white,np.array([uv[0],1-uv[1]]))
                a=math.atan2(y,x)
                vein=math.sin(7*a+z*.23+.42*math.sin(z*1.3+a))
                if abs(vein)<.15 and z<3:c=c*[.87,.34,.39]
                elif abs(vein)<.31:c=c*[1,.77,.78]
                if max(c)<85:c=np.array([155,53,63])
                if x*x+y*y<48 and z<0:c=c*[1,.69,.69]
                c2=c*[1,.85,.79]
            else:
                c=tex(stalk,np.array([uv[0],1-uv[1]]))
                c=np.maximum(c,[100,9,22])
                c2=c*[1.17,.73,.66]
            shell[key]=(c,c2)
for (x,y,z),c in sorted(shell.items()):
    cube('core',[x*2,20+2*y,z*2],[2,2,2],c)

# Full-depth front cap, shaded iris from the supplied UV island.
for x in range(-12,13):
    for y in range(-12,13):
        r=math.hypot(x,y)
        if r>12.25: continue
        h=max(2,round(5.5-r*r/26))
        c=white[int(243-18*y),int(242+18*x)].astype(float)
        if r<4.35: c=[8,4,29]
        elif r>11.1:c=[75,24,49]
        else:c=c*[1.05,1.4,1.6]
        if (x+3)**2+(y-4)**2<4.2 or (x-4)**2+(y+2)**2<1.3:c=[221,254,255]
        cube('iris',[x,20+y,-16-h/2],[1,1,h],[c,c],0 if 3.8<=r<5 or c[0]>210 else None)
        flesh=tex(red,np.array([.52+x*.014,.846-y*.014]))
        if r<4:flesh=[17,0,10]
        else:flesh=np.maximum(flesh*[1.5,.72,.64],[72,4,14])
        depth=2+round(r*.42)
        cube('maw',[x,20+y,-9-depth/2],[1,1,depth],[flesh,flesh])

# Hinged radial rows of tapered fangs. All are real solids, including the throat.
for i in range(20):
    theta=18*i+9
    a=math.radians(theta)
    part='upper' if math.cos(a)>0 else 'lower'
    pivot=[0,20,-16]
    rot=[0,0,theta]
    gum=tex(red,np.array([.5+.019*(i-10),.12]))
    gum=np.maximum(gum*[1,.38,.4],[125,12,29])
    for dy,z,size,c in [(11,-17,[4,4,6],gum),(10,-20,[3,4,4],[165,45,51]),
                        (8,-21,[2,4,3],[241,195,137]),(6.7,-22,[1,3+(i%2),2],[255,244,191])]:
        cube(part,[0,20+dy,z],size,[c,c],1 if dy==6.7 else None,rot,pivot)

# Derive the individual pivots and lengths from dominant skin weights.
positions,_,joint,_=mesh(1)
for i in range(5):
    parent='core'
    for k in range(3):
        pts=positions[joint==4+i*4+k]
        x,y,_=pts.mean(axis=0)
        z0,z1=round(pts[:,2].min()),round(pts[:,2].max())
        z0=[19,31,40][k]
        z1=[32,41,max(47,z1)][k]
        key=f'vein{i}_{k}'
        bone(key,[round(x,2),round(20+y,2),z0],parent)
        w=4-k
        for off,width,height,color in [(0,w,w,[143,16,33]),(.5,w-1,w,[215,35,46])]:
            cube(key,[x+off,20+y+off,(z0+z1)/2],[width,height,z1-z0],[color,color])
        parent=key
desc=dict(identifier='geometry.riftstrata.eye_of_cthulhu',texture_width=1024,texture_height=1024,
          visible_bounds_width=10,visible_bounds_height=10,visible_bounds_offset=[0,1,0])
save('geo/eye_of_cthulhu.geo.json',{'format_version':'1.12.0','minecraft:geometry':[dict(description=desc,bones=list(bones.values()))]})
for i,suffix in enumerate(['','_maw']):
    file=ASSETS/f'textures/entity/eye_of_cthulhu{suffix}'
    pages[i].save(str(file)+'.png')
    assert glow[i].getbbox(), 'empty emissive layer'
    glow[i].save(str(file)+'_glowmask.png')
print(len(bones),'eye bones',sum(len(q['cubes']) for q in bones.values()),'cubes')

for name,length,loop in [('idle',48,True),('flight',24,True),('windup',24,False),
                         ('rush',10,False),('brake',10,False),('recover',36,True),
                         ('transform',54,False),('hurt',9,False),('death',20,False)]:
    tracks={}
    def key(part,t,values):
        tracks.setdefault(part,{})[t]=[round(float(a),3) for a in values]
    for i in range(9):
        t=round(length*i/8)
        f=t/length
        phase=math.tau*f
        roll=math.sin(phase)*5
        pitch=math.sin(phase)*3
        z=0
        y=math.sin(phase)*.9
        scale=1
        spread=11+4*math.sin(phase)
        bend=10
        if name=='flight':pitch+=8;bend=17
        if name=='windup':
            z=3.5*math.sin(math.pi*f);scale=1-.17*math.sin(math.pi*f)
            spread=8+28*f;roll=8*math.sin(phase*2);bend=20
        if name=='rush':
            pitch=0;roll=0;y=0;scale=1+.12*math.sin(math.pi*f);spread=26-20*f;bend=3
        if name=='brake':pitch=-19*math.sin(math.pi*f);bend=30
        if name=='recover':pitch=9+4*math.sin(phase);bend=5
        if name=='transform':
            roll=720*f*f*(3-2*f);scale=1+.18*math.sin(phase*2)
            spread=32*math.sin(math.pi*f);bend=34
        if name=='hurt':pitch=-14*math.sin(math.pi*f);z=3*math.sin(math.pi*f)
        if name=='death':
            roll=156*f;pitch=52*f;scale=max(.015,1-f**3);y=-10*f;spread=32*f
        key('core',t,[pitch,0,roll])
        key('core.position',t,[0,y,z])
        key('core.scale',t,[scale,scale,scale])
        key('iris.scale',t,[1-.07*math.sin(phase),1-.07*math.sin(phase),1])
        key('upper',t,[-spread,0,0]);key('lower',t,[spread,0,0])
        for m in range(5):
            a=math.tau*m/5
            for k in range(3):
                wave=math.sin(phase-k*.88+a)
                key(f'vein{m}_{k}',t,[bend*wave*math.cos(a),bend*math.sin(phase-k*.88+a),0])
    clip(name,length,tracks,loop)
save('animations/eye_of_cthulhu.animation.json',dict(format_version='1.8.0',animations=clips))

# A stronger red rim and glowing ivory tips distinguish the final hard-mode rush.
rgb=np.asarray(pages[1]).astype(float)
blood=(rgb[:,:,0]>rgb[:,:,1]*1.28)&(rgb[:,:,0]>65)
rgb[blood]*=[1.6,.57,.46]
Image.fromarray(np.clip(rgb,0,255).astype('uint8')).save(ASSETS/'textures/entity/eye_of_cthulhu_frenzy.png')
mask=np.array(glow[1])
mask[blood & (rgb[:,:,0]>222)]=[255,62,19,255]
Image.fromarray(mask).save(ASSETS/'textures/entity/eye_of_cthulhu_frenzy_glowmask.png')
