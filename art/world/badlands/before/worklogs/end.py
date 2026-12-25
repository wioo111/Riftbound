from pathlib import Path
p=Path('atmosphere.py')
s=p.read_text().replace("(30,'step',110,23,7),(45,'chain',94,14,9)","(44,'step',110,23,7),(65,'chain',104,23,9),(108,'step',99,17,7),(136,'chain',94,14,9)")
s=s.replace("('cache',9):","('cache',56):").replace("('cache',30):[((94,11,11),'candle:candles=3,lit=false','candle:candles=3,lit=true')]}","""**{('cache',t):[(q,'candle:candles=3,lit=false','candle:candles=3,lit=true')] for t,q in
 [(65,(104,23,9)),(94,(98,16,10)),(115,(96,13,9)),(136,(94,11,11))]}}""")
p.write_text(s)
p=Path('walk.py')
s=p.read_text()
s=s[:s.index("   # Staged")]+"""   # Hold at the chest. Move backwards along real supports, then face the side exit.
   cache_frame=idx+len(pos)+12
   back=[(110,9,9),(110,12,6),(110,19,6),(108,21,6),(106,22,6),(99,22,6),(99,12,6),(95,12,6),(95,14,6)]
   r=[]
   for u,v in zip(back,back[1:]):
    segment=route(u,v,limit=14);assert segment,(u,v)
    r.extend(segment[:-1])
   r.append(v)
   print('return route',r,file=sys.stderr)
   eye=np.array(r,dtype=float)+np.array([.5,.5,2.62])
   for j,q in enumerate(r):
    if 'stairs' in g(*q):eye[j,2]-=.24
   eye=gaussian_filter1d(eye,.47,axis=0,mode='nearest')
   dist=np.r_[np.zeros(20),np.linspace(0,len(r)-1,round((len(r)-1)*24/4.05)),np.full(22,len(r)-1)]
   ret=np.stack([np.interp(dist,np.arange(len(r)),eye[:,i]) for i in range(3)],axis=1)
   ref=np.array([(0,110.5,8.3,10.5),(.98,110.5,8.0,10.7),(3.2,110.5,9,14.7),(7.7,110.5,9,15.8),(10.4,110.5,9,15.8),(13,103,14,11),(15,100,20,9.8),(19,96,20,9.2),(23,99,13,10),(28,99,10,9.3),(31,95,11,9),(34,92,13.4,8.9),(37,92,13.7,8.4),(39,92,13.7,8.35)])
   look=np.stack([np.interp(dist,ref[:,0],ref[:,i]) for i in (1,2,3)],axis=1)
   pos=np.vstack((pos,ret));focus=np.vstack((focus,gaussian_filter1d(look,4,axis=0,mode='nearest')))
"""+s[s.index('  for j,(eye,aim)'):]
s=s.replace("hits['cache']=idx-82","hits['cache']=cache_frame")
p.write_text(s)
