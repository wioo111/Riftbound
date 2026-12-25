"""Numeric camera and image checks; Forge may have a different FOV, lightmap or eye pose."""
from pathlib import Path
import numpy as np
import math,subprocess
from json import loads
actual=Path('devpack/data/badlands_test/functions/inspect')
names=set()
for row in Path('localcams').read_text().splitlines():
 name,*cs=row.split();names.add(name)
 x,z,y,tx,tz,ty,fov,dusk=map(float,cs)
 cmd=(actual/(name+'.mcfunction')).read_text()
 assert '@s[gamemode=spectator]' in cmd
 xx,yy,zz,yaw,pitch=map(float,cmd.split()[-5:])
 assert np.allclose([x,y,z],[xx,yy-64+1.62,zz])
 a,b=map(math.radians,[yaw,pitch])
 aim=np.array([-math.sin(a)*math.cos(b),-math.sin(b),math.cos(a)*math.cos(b)])
 d=np.array([tx-x,ty-y,tz-z]);d/=np.linalg.norm(d)
 assert np.linalg.norm(aim-d)<.00005,(name,aim,d)
 jpg=Path('views')/(name+'.jpg')
 assert jpg.stat().st_size>10000
assert names=={p.stem for p in actual.glob('*.mcfunction')}
print(len(names),'view positions and angles match')
if __name__=='__main__':
 m=loads(subprocess.check_output(['ffprobe','-loglevel','error','-show_streams','-of','json','views/walk.mp4']))['streams'][0]
 assert int(m['nb_frames'])==len(Path('motioncams').read_text().splitlines())
 assert m['r_frame_rate']=='24/1'
 print(m['nb_frames'],'frames at 24 fps,',m['duration'],'seconds')
 streams=loads(subprocess.check_output(['ffprobe','-loglevel','error','-show_streams','-of','json','views/walk.mp4']))['streams']
 assert len(streams)==2 and int(streams[1]['channels'])==2
 assert abs(float(streams[1]['duration'])-float(m['duration']))<.01
 print('stereo track within 10 ms of scene length')
