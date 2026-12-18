"""Extract editable cross sections from the user's uncompressed, Y-axis lobes."""
import json,sys,struct,hashlib
from pathlib import Path
import numpy as np
raw=Path(sys.argv[1]).read_bytes()
length=struct.unpack_from('<I',raw,12)[0]
doc=json.loads(raw[20:20+length])
out={'sha256':hashlib.sha256(raw).hexdigest()}
for node in doc['nodes']:
    key=node['name']
    mesh=doc['meshes'][node['mesh']]['primitives'][0]
    a=doc['accessors'][mesh['attributes']['POSITION']]
    v=doc['bufferViews'][a['bufferView']]
    assert a['componentType']==5126 and not v.get('byteStride')
    p=np.frombuffer(raw,'<f4',a['count']*3,28+length+v.get('byteOffset',0)+a.get('byteOffset',0)).reshape(-1,3)
    out[key]=[]
    for y in range(-12,13,2):
        band=p[np.abs(p[:,1]-y)<1]
        if len(band):
            x,z=np.max(abs(band[:,[0,2]]),axis=0)
            out[key].append([y,round(float(x),2),round(float(z),2)])
path=Path(__file__).resolve().parents[1]/'art/eater_of_worlds/profile.json'
path.write_text(json.dumps(out,indent=2)+'\n')
