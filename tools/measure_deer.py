"""Local inspection only. Pass the original Phantom3D archive as argv[1]."""
import sys, zipfile
import numpy as np
from scipy.sparse import coo_matrix
from scipy.sparse.csgraph import connected_components
from PIL import Image

with zipfile.ZipFile(sys.argv[1]) as z:
    row = 0
    sheet = Image.new("RGB",(900,1800))
    for name in z.namelist():
        if not name.endswith(".stl"): continue
        data=z.read(name)
        n=int.from_bytes(data[80:84],"little")
        print(name,n)
        if name.endswith("Base.stl"): continue
        p=np.ndarray((n*1,3,3),"<f4",data,96,(50,12,4)).reshape(-1,3)
        groups=[p[::7]]
        if name.endswith(("Legs.stl","Harms.stl")):
            v,i=np.unique(p,axis=0,return_inverse=True)
            a,b,c=i.reshape(-1,3).T
            g=coo_matrix((np.ones(2*n),(np.r_[a,b],np.r_[b,c])),shape=(len(v),)*2)
            count,l=connected_components(g,directed=False)
            assert count==2,count
            groups=[v[l==k] for k in range(count)]
        for v in groups:
            print(v.min(0),v.max(0),v.mean(0))
            v=(v-v.min(0))*280/np.ptp(v,axis=0).max()
            for j,(x,y,z1) in enumerate([(0,2,1),(1,2,0),(0,1,2)]):
                a=np.zeros((300,300),np.uint8)
                np.maximum.at(a,(290-v[:,y].astype(int),v[:,x].astype(int)+10),(60+v[:,z1]*.67).astype("uint8"))
                sheet.paste(Image.fromarray(a),(300*j,300*row))
            row+=1
    sheet.save(".local/deer.png")
