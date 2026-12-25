"""Neutral-color source previews; no Minecraft texture or client image claim."""
from pathlib import Path
import numpy as np
from PIL import Image,ImageDraw
from check_forest_hunting_camp import audit,SIZE

OUT=Path(__file__).resolve().parents[2]/'docs/world/forest-hunting-camp'
COL={'spruce_log':(72,51,37),'stripped_spruce_log':(110,83,55),'spruce_planks':(105,78,49),'spruce_stairs':(81,60,43),'spruce_slab':(83,59,37),'coarse_dirt':(107,88,59),'dirt':(104,86,57),'gravel':(112,112,105),'podzol':(87,80,50),'cobblestone':(105,112,111),'mossy_cobblestone':(84,105,76),'bone_block':(199,191,155),'campfire':(71,45,29),'chest':(176,114,50),'crafting_table':(132,85,39),'brown_wool':(88,58,39),'brown_carpet':(102,75,53),'spruce_fence':(91,68,45),'chain':(106,111,116)}

def view(rows,eye,target,W=320,H=220):
    # Render the actually authored occupancy, including half-block stair,
    # slab, carpet and hearth silhouette. Source omission remains a neutral
    # unknown background, rather than pretending to preview real terrain.
    e=np.array(eye);d=np.array(target)-e;d/=np.linalg.norm(d);right=np.cross(d,[0,1,0]);right/=np.linalg.norm(right);up=np.cross(right,d)
    xx,yy=np.meshgrid(np.linspace(-1,1,W),np.linspace(1,-1,H));ray=d+xx[:,:,None]*right*.72+yy[:,:,None]*up*.50
    ray/=np.linalg.norm(ray,axis=2)[:,:,None];ray=ray.reshape(-1,3)
    states=sorted({(name,tuple(sorted(p.items())))for name,p,_ in rows.values()if name!='air'});ids={s:i+1 for i,s in enumerate(states)};grid=np.zeros(SIZE,np.uint16)
    for q,(name,prop,_) in rows.items():
        if name!='air':grid[q]=ids[(name,tuple(sorted(prop.items()))) ]
    color=np.array([(0,0,0)]+[COL[s[0]]for s in states]);bg=np.array([127,142,123]);img=np.tile(bg,(W*H,1));alive=np.arange(W*H);last=np.tile(np.floor(e).astype(int),(W*H,1))
    for t in np.arange(.08,36,.10):
        if not len(alive):break
        pos=e+ray[alive]*t;q=np.floor(pos).astype(int);frac=pos-q;inside=np.all((q>=0)&(q<np.array(SIZE)),axis=1);hit=np.zeros(len(alive),bool);idx=np.flatnonzero(inside)
        if len(idx):
            code=grid[tuple(q[idx].T)];selected=np.zeros(len(idx),bool)
            for i in np.unique(code):
                if i==0:continue
                w=np.flatnonzero(code==i);f=frac[idx[w]];name,pp=states[i-1];pp=dict(pp);ok=np.ones(len(w),bool)
                if name=='spruce_stairs':
                    front={'east':f[:,0]>.5,'west':f[:,0]<.5,'south':f[:,2]>.5,'north':f[:,2]<.5}[pp['facing']];ok=(f[:,1]<.5)|front
                elif name=='spruce_slab':ok=f[:,1]>=.5 if pp['type']=='top' else f[:,1]<.5
                elif name=='brown_carpet':ok=f[:,1]<.07
                elif name=='campfire':ok=(f[:,1]<.45)&(f[:,0]>.05)&(f[:,0]<.95)&(f[:,2]>.05)&(f[:,2]<.95)
                elif name=='chest':ok=(f[:,1]<.9)&(f[:,0]>.06)&(f[:,0]<.94)&(f[:,2]>.06)&(f[:,2]<.94)
                elif name in ('chain','spruce_fence'):ok=(abs(f[:,0]-.5)<.14)&(abs(f[:,2]-.5)<.14)
                selected[w[ok]]=True
            ix=idx[selected];hit[ix]=True
            face=q[ix]-last[alive[ix]];shade=np.where(face[:,1]!=0,1.,np.where(face[:,0]!=0,.77,.88));fog=min(.36,t/55)
            img[alive[ix]]=color[code[selected]]*shade[:,None]*(1-fog)+bg*fog
        last[alive]=q;alive=alive[~hit]
    return Image.fromarray(np.uint8(img.reshape(H,W,3)))

if __name__=='__main__':
    evidence,rows,walk,routes=audit();OUT.mkdir(parents=True,exist_ok=True)
    import json
    (OUT/'source-check.json').write_text(json.dumps(evidence,indent=2)+'\n')
    board=Image.new('RGB',(1120,710),(27,30,28));p=ImageDraw.Draw(board);p.text((20,15),'FOREST HUNTING CAMP | actual authored NBT, orthographic + neutral eye-level source preview',fill='white')
    p.text((20,40),'NORTH  | route A/B, hearth, shelter, floor and structural overhang (new source; no client image)',fill='#d8c7a6')
    ox,oz,sz=20,65,20
    for x in range(21):
        for z in range(23):
            q=(x,1,z);r=rows.get(q);c=(51,55,51) if r is None else COL.get(r[0],(120,102,90));
            if (x,z)in walk:c=tuple(min(v+22,250)for v in c)
            top=rows.get((x,2,z));
            if top and top[0]!='air':c=COL[top[0]]
            p.rectangle((ox+x*sz,oz+z*sz,ox+x*sz+sz-1,oz+z*sz+sz-1),fill=c)
    for key,style in [('north_south','#dcb66a'),('north_cache','#83c0b0'),('south_cache','#c58d70'),('north_fire','#c8d199')]:
        route=routes[key];p.line([(ox+x*sz+sz//2,oz+z*sz+sz//2)for x,z in route],fill=style,width=3)
    for label,(x,z) in [('N',(10,0)),('S',(10,22)),('CACHE',(4,16)),('FIRE',(15,7))]:p.text((ox+x*sz+2,oz+z*sz+2),label,fill='white',stroke_width=1,stroke_fill='black')
    p.text((20,542),'Elevation section z=14 through cabin porch and east route',fill='white')
    for x in range(21):
        for y in range(10):
            r=rows.get((x,y,14));c=(51,55,51) if r is None else ((125,142,123)if r[0]=='air' else COL[r[0]])
            p.rectangle((20+x*20,563+(9-y)*13,39+x*20,575+(9-y)*13),fill=c)
    cameras=[('North arrival: low path + roof',(10.5,3.62,1.5),(6.0,5.0,12.5)),('Cold hearth and shed approach',(13.5,3.62,7.5),(16.0,2.55,7.6)),('East porch: real entrance',(10.5,3.62,13.5),(5.0,3.0,14.0)),('Inside: reward, old board + exit',(5.5,3.62,13.5),(4.5,2.8,16.7)),('South retreat: rear roof damage',(10.5,3.62,21.5),(7.0,5.2,15.0)),('North second entrance',(5.5,3.62,9.5),(5.5,3.4,16.0))]
    for n,(label,eye,target) in enumerate(cameras):
        assert (int(eye[0]),int(eye[2])) in walk and rows[(int(eye[0]),int(eye[1]),int(eye[2]))][0]=='air',(label,eye)
        x=470+(n%2)*320;y=65+(n//2)*215;im=view(rows,eye,target,305,180);board.paste(im,(x,y));p.text((x,y+183),label,fill='white')
    board.save(OUT/'source-player-views.png')
