from world import *
from scipy.ndimage import label,find_objects
def loose():
 a=np.array([s not in ['water','air','cobweb'] for s in pal])[V]
 l,n=label(a,np.ones((3,3,3)))
 for i,sl in enumerate(find_objects(l)):
  if i==0:continue
  xyz=tuple(np.argwhere(l[sl]==i+1)[0]+[s.start for s in sl])
  yield tuple(map(int,xyz)),np.count_nonzero(l[sl]==i+1),g(*xyz)
if __name__=='__main__':
 a=list(loose());print(len(a),sum(x[1] for x in a));print(a[:24])
