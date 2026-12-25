from pathlib import Path
p=Path('walk.py');s=Path('before/walk.py').read_text()
s=s.replace('tracks=[',"""tracks=[
 ('road',[(92,194,34),(92,177,34)],3.45,.98,[(0,101,159,41),(.58,100,159,41),(1,100,140,43)]),""")
s=s.replace(" ('cells',",""" ('chapel',[(66,98,36),(66,89,41),(66,80,41),(66,73,41)],3.3,.98,[(0,67,85,50),(.24,66,70,48),(.5,66,70,46),(.78,64,71,46),(1,66,67,46)]),
 ('cells',""")
s=s.replace('(.47,91,125,44),(.66,91,124,41),(.87,91,113,38)','(.47,92.5,127,43.5),(.72,92.5,127,43.0),(.88,91,113,38)')
s=s.replace('(.44,110,11,12),(.70,110,10,13),(.9,110,8,11),(1,110,7,11.5)','(.44,110.5,9,15),(.56,110.5,9,15.6),(.72,110.5,9,14.5),(.90,110.5,8.5,10.8),(1,110.5,8.3,10.5)')
s=s.replace(' idx=0',' idx=0;rows=[];labels=[]\n from pathlib import Path\n from atmosphere import frames_for,save_edits')
s=s.replace("  path=[]","  dusk=.98\n  path=[]")
s=s.replace('  for j,(eye,aim)',"""  if label=='gate':
   i=np.argmin(abs(pos[:,1]-145.8))
   pos=np.insert(pos,i,np.tile(pos[i],(25,1)),axis=0)
   focus=np.insert(focus,i,np.tile(focus[i],(25,1)),axis=0)
  if label=='hall':
   # Staged inventory change after arrival. Turn toward the relief to see the lights drop, then to exit.
   pos=np.vstack((pos,np.tile(pos[-1],(96,1))))
   t=np.arange(1,97)/24
   w=np.clip((t-1.7)/1.85,0,1);w=w*w*(3-2*w)
   a=-w*1.88
   up=np.interp(t,[0,.55,1.28,2.1,3.5,4],[10.5,10.5,14,13,11,11])
   focus=np.vstack((focus,np.column_stack((110.5+2.6*np.sin(a),9.5-2.6*np.cos(a),up))))
  for j,(eye,aim)""")
s=s.replace("   print(f'motion/f{idx:04d}',line)","   row=f'motion/f{idx:04d} '+line; print(row);rows.append(row);labels.append(label)")
s=s.replace('  print(label,n,frames,idx,file=sys.stderr)',"""  print(label,n,len(pos),idx,file=sys.stderr)
 hits=frames_for(rows,labels,zones)
 hits['cache']=idx-82
 Path('timeline.json').write_text(json.dumps(dict(hits=hits,labels=labels)))
 names=[r.split()[0] for r in rows]
 Path('motion.changes').write_text('\\n'.join(save_edits(hits,names,pal))+'\\n')
 print(hits,file=sys.stderr)""")
p.write_text(s)
