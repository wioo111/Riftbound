"""Hand-built mining town. Coordinates in x,z,y order. Ground block = 34."""
import numpy as np, math, random, struct, json, os, sys, functools
from math import sin, cos, pi, hypot, floor, ceil
from scipy.ndimage import gaussian_filter
W,D,H=224,224,112
V=np.zeros((W,D,H),np.uint16)
Y=34
pal=['air']
@functools.lru_cache(None)
def mid(s):
 if not s:return 0
 if s not in pal:pal.append(s)
 return pal.index(s)
def p(x,z,y,m):
 if 0<=x<W and 0<=z<D and 0<=y<H:V[x,z,y]=mid(m)
def g(x,z,y):
 return pal[V[x,z,y]] if 0<=x<W and 0<=z<D and 0<=y<H else ''
def b(a,c,d,e,y,h,m):
 V[max(a,0):c+1,max(d,0):e+1,max(y,0):h+1]=mid(m)
def f(a,c,d,e,y,m):b(a,c,d,e,y,y,m)
def v(x,z,y,h,m):b(x,x,z,z,y,h,m)
def line(x,z,y,X,Z,U,m):
 L=max(abs(X-x),abs(Z-z),abs(U-y),1)
 for j in range(L+1):p(round(x+(X-x)*j/L),round(z+(Z-z)*j/L),round(y+(U-y)*j/L),m)
def fence(a,c,d,e,y,m='spruce_fence'):f(a,c,d,e,y,m)
def hang(x,z,top,length=1):
 v(x,z,top-length+1,top-1,'chain');p(x,z,top-length,'lantern:hanging=true')
def lamp(x,z,y):p(x,z,y,'lantern')
def bed(x,z,y,m='red'):
 p(x,z,y,m+'_bed:facing=north,part=foot');p(x,z-1,y,m+'_bed:facing=north,part=head')
def stair(m,face='north',rev=False):
 return m+'_stairs:facing='+face+(',half=top' if rev else '')
def slab(m):return m+'_slab'
def shutter(m,face):return m+'_trapdoor:open=true,facing='+face
def barrel(x,z,y):p(x,z,y,'barrel:facing=up')
def pot(x,z,y):p(x,z,y,'flower_pot')
def fl(x,z,y,m='oak_fence'):p(x,z,y,m)
def crate(x,z,y,w=2,h=2):
 for i in range(w):
  for j in range(h-i%2):barrel(x+i,z,y+j)
def post(x,z,y,h=5,di=1):
 v(x,z,y+1,y+h,B);line(x,z,y+h,x+di*2,z,y+h,LX);hang(x+di*2,z,y+h,2)
def frame(a,c,d,e,y,h,m):
 for z in [d,e]:b(a,c,z,z,y,h,m)
 for x in [a,c]:b(x,x,d,e,y,h,m)
def rail(a,c,z,y):
 f(a,c,z,z,y,B)
 for x in range(a,c+1):p(x,z,y+1,'rail:shape=east_west')
B='dark_oak_log';BX=B+':axis=x';BZ=B+':axis=z';L='stripped_spruce_log';LX=L+':axis=x';LZ=L+':axis=z'
SP='spruce_planks';DK='dark_oak_planks';O='oak_planks';SD='smooth_sandstone';CS='cut_sandstone';RS='red_sandstone';RR='smooth_red_sandstone';T='terracotta';RT='red_terracotta';WT='white_terracotta';GR='green_terracotta';G='cyan_terracotta';R='stripped_mangrove_log';BL='mud_bricks';BR='bricks';GL='light_blue_stained_glass_pane';ST='stone_bricks';DS='deepslate_tiles';CO='weathered_cut_copper';PA='oxidized_cut_copper';IR='iron_bars';F='spruce_fence';DB='dark_oak_fence';SS=slab('spruce');SL=slab('sandstone');MS=slab('mud_brick');DO=slab('dark_oak');SA='red_sand';RA='raw_copper_block';WALL='cobblestone_wall'
rd=random.Random(4321);choice=rd.choice
loot={}; mobs=[]
def supply(x,z,y,items,face='south'):
 p(x,z,y,'chest:facing='+face)
 loot[x,z,y]=items
def mob(kind,x,z,y):mobs.append([kind,x,z,y])
def wagon(x,z,y,cover=True):
 for a in [x-2,x+2]:
  for k in [z-2,z+2]:p(a,k,y+1,'spruce_log:axis=x')
  f(a,a,z-2,z+2,y+2,SP)
 for k in [z-2,z+2]:f(x-1,x+1,k,k,y+1,BX)
 f(x-1,x+1,z-2,z+2,y+2,DK)
 f(x-2,x+2,z-2,z-2,y+3,LX)
 for a in [x-2,x+2]:
  fence(a,a,z-1,z+2,y+3)
  if cover:
   for k in [z-2,z+2]:v(a,k,y+3,y+4,F)
   f(a,a,z-2,z+2,y+5,'white_wool')
 if cover:f(x-1,x+1,z-2,z+2,y+6,'white_wool')
 for a in [x-1,x+1]:fence(a,a,z+3,z+5,y+2)
 crate(x-1,z-1,y+3)
def tree(x,z,y,scale=1):
 s=scale;m='stripped_dark_oak_log'
 v(x,z,y+1,y+4*s,m)
 line(x,z,y+4*s,x+s,z,y+7*s,m)
 for i,j,k,h in [(-3,1,3,6),(2,2,3,5),(3,-2,5,8),(-2,-2,5,7),(0,1,6,9)]:
  line(x,z,y+k*s,x+i*s,z+j*s,y+(h-1)*s,m)
  v(x+i*s,z+j*s,y+(h-1)*s,y+h*s,DB)
  line(x+i*s,z+j*s,y+(h-1)*s,x+i*s+(1 if i>0 else -1),z+j*s,y+h*s,DB)
def brace(a,c,z,y,h,m=L):
 line(a,z,y,c,z,h,m);line(a,z,h,c,z,y,m)
def frontsteps(a,c,z,y,n,mat='sandstone'):
 for j in range(n):
  b(a,c,z+j,z+j,y-n,y-j-1,BL);f(a,c,z+j,z+j,y-j,stair(mat))
def ladder(x,z,lo,hi,face='south'):
 v(x,z,lo,hi,'ladder:facing='+face)
# Terrain. Broad dry basin with eroded sandstone fins and a sunken open pit.
rng=np.random.default_rng(18)
X,Z=np.mgrid[:W,:D]
def noise(k):
 n=gaussian_filter(rng.standard_normal((W,D)),k);return n/n.std()
rough=noise(1)*.023+noise(4)*.055+noise(.44)*.009
terr=34+np.zeros((W,D))
mesa=np.zeros_like(terr)
for cx,cz,rx,rz,h in [(20,45,27,47,48),(23,89,22,36,30),(2,142,35,54,42),(15,203,51,26,21),(53,19,43,14,50),(12,9,39,33,62),(89,2,20,16,34),(135,4,23,20,52),(155,0,28,26,37),(185,13,44,32,56),(208,46,37,32,42),(193,89,21,26,32),(222,115,34,66,53),(171,151,25,21,19),(201,187,55,32,38),(198,221,37,22,27),(142,204,14,16,28),(37,172,18,13,15),(69,170,9,13,11),(38,113,12,18,22),(165,182,22,19,21),(68,57,15,15,19),(174,24,8,26,42)]:
 r=np.hypot((X-cx)/rx,(Z-cz)/rz)+rough
 t=np.clip((1.13-r)*1.3,0,1)*.37+np.clip((.79-r)*6,0,1)*.27+np.clip((.58-r)*2.9,0,1)*.36
 mesa=np.maximum(mesa,t*h)
terr+=mesa
def plateau(x0,x1,z0,z1,y,fall):
 global terr
 t=np.maximum.reduce([x0-X,X-x1,z0-Z,Z-z1,np.zeros_like(X)])
 a=np.clip(1-t/fall,0,1);terr=terr*(1-a)+y*a
plateau(49,174,78,157,34,10)
plateau(94,120,152,180,34,9)
plateau(49,77,65,91,41,9)
plateau(123,149,88,109,37,5)
plateau(81,102,81,99,36,5)
plateau(81,169,57,74,38,6)
plateau(39,56,51,65,38,6)
plateau(159,177,46,66,38,7)
plateau(76,114,179,220,34,8)
pr=np.hypot((X-108)/50,(Z-40)/17)+rough*.67
for r,k in [(1.02,32),(.91,26),(.74,20),(.59,14)]:
 terr=np.where(pr<r,k,terr)
ht=np.floor(terr+.05).astype(int)
for y in range(98):
 mat='stone' if y<16 else [RS,RS,RR,'orange_terracotta',RS,T,'orange_terracotta',RS,RS,'brown_terracotta',RT,RT,T,'orange_terracotta',WT,'light_gray_terracotta',T,'orange_terracotta',RS,RR,RS,RS,'yellow_terracotta',T][(y-32)%24]
 V[:,:,y]=np.where(ht>=y,mid(mat),0)
for x in range(W):
 for z in range(D):
  h=ht[x,z]
  if h<30:
   p(x,z,h,choice(['andesite','gravel','tuff',RS,'stone']))
   continue
  p(x,z,h,choice([SA,SA,SA,RR,'orange_terracotta',RS]))
  if rd.random()<.024 and (not (49<=x<=175 and 59<=z<=161)) and h<75:
   p(x,z,h,SA)
   if rd.random()<.18 and ht[max(0,x-1):x+2,max(z-1,0):z+2].max()==h:v(x,z,h+1,h+rd.randint(1,4),'cactus')
   else:p(x,z,h+1,'dead_bush')
def road(points,w,base):
 for (x,z),(a,c) in zip(points,points[1:]):
  l=hypot(x-a,z-c)
  for i in range(min(x,a)-w-1,max(x,a)+w+2):
   for j in range(min(z,c)-w-1,max(z,c)+w+2):
    if not 0<=i<W or not 0<=j<D:continue
    t=max(0,min(1,((i-x)*(a-x)+(j-z)*(c-z))/l**2));d=hypot(i-x-t*(a-x),j-z-t*(c-z))
    if d>w+rd.uniform(-1,1) or abs(ht[i,j]-base)>1:continue
    m=choice(['coarse_dirt',BL,'packed_mud','dirt','coarse_dirt']) if abs(d-1.9)<.5 else choice(['packed_mud','packed_mud','coarse_dirt',RR,SA,'dirt',RR])
    p(i,j,base,m);p(i,j,base+1,None)
road([(79,222),(91,199),(89,188),(102,170),(103,151),(109,137),(114,121),(113,103),(110,88),(110,79)],5,34)
road([(52,163),(70,147),(94,141),(119,142),(153,152)],4,34)
road([(46,98),(77,104),(104,103),(120,111),(153,115)],3,34)
road([(79,143),(76,123),(76,105),(79,99)],2,34)
road([(113,83),(148,83),(170,99),(168,124)],4,34)
for x,z in [(79,173),(131,155),(45,141),(100,193),(62,103),(157,114),(87,151),(175,70),(117,171),(138,117),(49,130)]:tree(x,z,int(ht[x,z]))
# curved broken goods line on approach
for z in range(165,223):
 x=106 if z>184 else 112
 if 182<=z<=188 or z in (210,211,214):continue
 if z%2==0:f(x-1,x+1,z,z,34,LX)
 else:p(x,z,34,'gravel')
 p(x,z,35,'rail:shape=north_south')
wagon(84,185,34,False);supply(84,186,37,[('bread',4),('torch',12),('shield',1)])
for x,z in [(86,189),(87,188),(88,190),(84,191)]:barrel(x,z,35)
# stepped entry framing the street; east side barricade and broken west gate
for x in list(range(62,83))+list(range(89,98))+list(range(109,137)):
 z=159+(1 if x<97 else -1)
 cap=34+int(1.5+2.5*(.5+.5*sin(x*.43))+rd.random())
 v(x,z,34,cap,RS if x%5 else BL);p(x,z,cap,stair('red_sandstone','north') if x%4 else L)
 if x%6==0:v(x,z+1,34,cap+1,B)
for x,h in [(97,47),(109,46)]:
 for z in (156,159):
  v(x,z,34,h,B);v(x,z,34,36,BL);v(x,z,40,40,L);p(x,z,h+1,SS)
  d=1 if x==97 else -1
  line(x,z,40,x+4*d,z,44,L)
 f(x,x,156,159,45,BZ)
f(96,110,159,159,44,BX);f(98,108,156,156,44,LX)
for x in [98,101,105,108]:f(x,x,155,160,45,LZ)
f(99,107,160,160,44,DK);f(100,106,160,160,45,SP)
for x in (99,107):hang(x,159,44,3)
# watchtower, distinct suspended landing
for x in (114,120):
 for z in (150,156):v(x,z,34,52,B)
for y in (35,41,47):
 for z in (150,156):
  f(114,120,z,z,y,BX)
  if y<47:brace(114,120,z,y,y+6)
 for x in (114,120):
  f(x,x,150,156,y,BZ)
  if y<47:line(x,150,y,x,156,y+6,L)
f(113,121,149,157,47,SP);frame(113,121,149,157,48,48,F)
f(116,118,157,157,48,None);v(115,155,35,47,L);ladder(115,154,35,47,'north')
for z in range(149,159):f(113,121,z,z,54-(z-149)//4,stair('spruce','north') if (z-149)%4==3 else DK)
hang(118,156,53,2)
for x,z in [(97,149),(98,149),(99,149),(100,148),(101,148),(108,151),(109,151),(110,150),(111,150)]:
 v(x,z,35,35+(x%3==0),choice([BL,BX,'barrel','sandstone']))
wagon(118,131,34,False);crate(116,134,35);p(115,135,35,RA)
for x,z in [(90,178),(94,199),(83,144),(130,153),(78,138),(87,103),(119,89),(152,111),(114,78),(53,148)]:post(x,z,34,5,-1 if x>104 else 1)
def roof(a,c,d,e,y,m,axis='z',pitch=2,fill=SP):
 # ridge along z or x. Interior rafters on the ends
 lo,hi=(a,c) if axis=='z' else (d,e)
 for i in range(lo,hi+1):
  h=y+min(i-lo,hi-i)//pitch
  if axis=='z':
   f(i,i,d,e,h,m)
   for z in (d+1,e-1):v(i,z,y,h-1,fill)
   if i in (a,c):f(i,i,d,e,h-1,BZ)
  else:
   f(a,c,i,i,h,m)
   for x in (a+1,c-1):v(x,i,y,h-1,fill)
   if i in (d,e):f(a,c,i,i,h-1,BX)
def win(x,z,y,w=2,h=3,face='south',sh=True):
 dx,dz=(1,0) if face in ('north','south') else (0,1)
 ox,oz=dict(north=(0,-1),south=(0,1),east=(1,0),west=(-1,0))[face]
 for i in range(w):
  X=x+i*dx;Z=z+i*dz
  v(X,Z,y,y+h-1,GL);p(X+ox,Z+oz,y-1,DO);p(X+ox,Z+oz,y+h,SS)
 if sh:
  for i in [-1,w]:v(x+dx*i+ox,z+dz*i+oz,y,y+h-1,shutter('spruce',face))
def deck(a,c,z,y,h,posts,pl=SP):
 f(a,c,z,z+3,y,pl);f(a-1,c+1,z,z+4,y+h,SP)
 f(a-1,c+1,z+4,z+4,y+h,LX)
 for x in posts:
  v(x,z+3,y+1,y+h+4,B)
  p(x,z+3,y+1,'stripped_oak_log')
  for di,side in [(1,'west'),(-1,'east')]:p(x+di,z+3,y+h-1,stair('spruce',side,True))
 for x in range(a,c+1):
  if x not in posts:p(x,z+3,y+h+1,F)
def glyph(txt,x,z,y,mat):
 font={'S':'111100111001111','A':'010101111101101','L':'100100100100111','O':'111101101101111','N':'101111111101101','B':'110101110101110','K':'101101110101101','T':'111010010010010','E':'111100110100111'}
 for i,ch in enumerate(txt):
  for j,val in enumerate(font[ch]):
   if val=='1':p(x+4*i+j%3,z,y+4-j//3,mat)
# Saloon. Two offset roof volumes, tall painted stepped fascia with inset and relief.
f(79,106,106,131,34,SP)
for z in (106,125):b(79,103,z,z,35,46,'stripped_dark_oak_log' if z==106 else 'stripped_mangrove_log')
for x in (79,103):b(x,x,106,125,35,46,R)
for x in (79,85,89,94,99,103):
 for z in (106,125):v(x,z,35,46,B)
for z in (106,111,116,121,125):
 for x in [79,103]:v(x,z,35,46,B)
for h in (35,40,46):
 frame(79,103,106,125,h,h,L)
for x in (81,86,96,100):
 for h in (36,42):win(x,125,h,2,3,'south',h==36)
for z in (108,113,118,122):
 for h in (36,42):
  win(103,z,h,2,3,'east',h==36);win(79,z,h,2,3,'west')
for x in [82,91,98]:
 for h in (36,42):win(x,106,h,3,3,'north')
for h in (35,41):
 b(90,93,125,126,h,h+4,None)
 b(103,104,115,117,h,h+3,None)
b(81,81,125,126,37,38,None)
p(82,126,37,'spruce_trapdoor:open=true,facing=south')
# interior U-shaped gallery, stair and customer booths
f(80,102,107,124,40,SP);f(85,98,111,120,40,None)
for z in (110,121):fence(85,98,z,z,41);f(85,98,z,z,39,BX)
for x in (84,99):fence(x,x,110,121,41);f(x,x,110,121,39,BZ)
for x in (84,99):
 for z in (110,121):v(x,z,35,45,L);hang(x+(-1 if x==99 else 1),z,39,2)
for j in range(6):
 z=120-j
 b(100,102,z,z,35+j,42,None);f(100,102,z,z,35+j,stair('spruce'))
 v(100,z,35,34+j,SP)
f(100,102,114,114,40,SP)
for x in [85,91,97]:
 f(x,x,106,125,46,BZ)
 for z in [112,118]:hang(x,z,46,3)
for x in (87,95):
 v(x,115,42,46,'chain');f(x-1,x+1,115,115,41,DB);f(x,x,114,116,41,DB)
 for i,j in [(1,0),(-1,0),(0,1),(0,-1)]:lamp(x+i,115+j,42)
# counter, barrel rack, bottles and seating
f(84,96,111,111,35,DK);f(84,96,111,111,36,SS)
f(84,84,108,111,35,DK)
for x in (85,88,92,95):
 p(x,112,35,stair('dark_oak','south'));pot(x,111,36)
for x in [86,87,88,94,95,96]:
 for y in [35,36,37]:p(x,107,y,'barrel:facing=south')
f(89,93,107,107,36,O);f(89,93,107,107,38,O)
for x in (89,91,93):pot(x,107,37)
for x,z in [(84,116),(88,119),(96,117),(83,122),(96,122)]:
 p(x,z,35,F);p(x,z,36,'spruce_pressure_plate')
 p(x-1,z,35,stair('spruce','west'));p(x+1,z,35,stair('spruce','east'))
p(89,121,35,stair('spruce','east',True));p(87,121,35,'barrel')
p(90,118,35,'red_carpet');f(91,92,114,124,35,'red_carpet')
for x in [81,87,98]:
 bed(x,109,41);barrel(x+1,107,41)
for x in [84,90,96]:
 b(x,x,107,109,41,45,SP)
for x in (85,97):p(x,123,41,'bookshelf')
supply(85,108,35,[('cooked_beef',5),('shears',1),('torch',8)])
p(102,122,35,'jukebox');p(102,123,35,'note_block')
# kitchen lean-to, rear delivery and separate chimney
b(78,88,99,106,35,39,BL);b(79,87,100,105,35,39,None)
f(78,88,99,106,34,O)
b(80,82,106,106,35,38,None);b(82,83,99,99,35,37,None)
b(78,78,102,103,35,37,None)
for z in range(98,107):f(77,89,z,z,40+(z-98)//3,CO)
for x in range(84,88):p(x,100,35,'smoker:facing=south')
b(86,87,100,101,36,51,BR);f(85,88,99,102,51,MS)
for x in (86,87):p(x,100,52,'brick_wall')
p(85,101,35,'water_cauldron:level=3');crate(79,100,35,2,3)
for z in [101,104]:win(88,z,36,1,2,'east',False)
# roof planes with projecting brows, wooden trusses and stepped western front
roof(78,104,105,126,47,'dark_prismarine','z',3)
roof(94,105,108,118,47,CO,'x',2)
deck(78,104,126,34,6,[79,84,89,94,99,103])
f(104,107,106,129,40,SP);f(104,107,106,129,34,SP)
f(107,107,106,129,41,F)
for z in (106,111,116,121,125,129):
 v(107,z,35,45,B);p(107,z,35,L)
 for i in [-1,1]:p(107,z+i,39,stair('dark_oak','north' if i>0 else 'south',True))
for z in (109,114,119,124):hang(106,z,40,2)
for z in range(125,132):
 h=47-(z-125)//3
 f(77,108,z,z,h,CO if z%4 else PA)
 if z==131:f(77,108,z,z,h-1,slab('weathered_cut_copper'))
for x in range(104,109):f(x,x,105,130,47-(x-103)//2,CO)
for x in range(78,105):
 t=min(x-78,104-x);h=51+min(4,t)+max(0,(t-8)//2)
 v(x,126,46,h,R)
 p(x,126,h-1,'yellow_terracotta');p(x,126,h,CS)
 p(x,126,h+1,DO)
 if t in (0,1):v(x,127,46,h,L)
 if t>1:v(x,127,47,53,DK)
 if t>=2:p(x,128,47,slab('dark_oak'));p(x,128,53,SS)
glyph('SALOO',79,128,48,SD)
for j,row in enumerate(['10001','11001','10101','10011','10001']):
 for i,ch in enumerate(row):
  if ch=='1':p(99+i,128,52-j,SD)
for x in [81,86,96,101]:hang(x,128,40,2);hang(x,128,46,2)
for x in [84,89,94,99]:p(x,130,40,'stripped_oak_log');p(x,130,41,'spruce_fence')
for x in range(79,104):
 if x in (89,90,91,92,93,94):continue
 p(x,130,39,RT if x%4<2 else WT)
 if x%5!=0:p(x,131,38,RT if x%4<2 else WT)
f(103,111,124,124,45,BX);f(103,109,124,124,44,slab('spruce'))
for x in (108,111):v(x,124,42,44,'chain')
b(108,111,124,124,41,42,DK)
for x in (109,110):p(x,125,42,'yellow_terracotta')
for x in [80,86,97,102]:
 v(x,132,35,36,F);f(x,x+1,132,132,36,DB)
f(81,85,132,132,35,'water_cauldron:level=3')
crate(100,130,35,3,2)
# street at right, inn-facing guest rooms around a breached atrium
f(123,145,119,146,34,L)
frame(128,142,120,145,35,44,WT)
for z in (120,126,132,138,145):
 b(132,141,z,z,35,44,SP)
 for x in [128,142]:v(x,z,35,44,B)
for h in [35,40,44]:frame(128,142,120,145,h,h,L)
f(124,142,120,145,39,SP);f(124,130,120,145,44,SP)
for z in [123,129,135,142]:
 for y in [35,40]:
  b(128,128,z,z+1,y,y+2,None);b(132,132,z,z+1,y,y+2,None)
  win(128,z-2,y+1,1,2,'west',False);win(142,z,y+1,2,2,'east')
  bed(139,z+1,y,choice(['gray','yellow','cyan','white']))
  barrel(137,z-1,y);p(135,z+1,y,'bookshelf')
  hang(134,z,39 if y==35 else 44,1)
for x in (130,135,139):
 for y in (36,41):win(x,145,y,2,2)
b(130,131,120,120,35,37,None);b(142,142,128,129,35,37,None)
f(124,124,120,145,40,DB)
for z in (120,125,130,135,140,145):
 v(124,z,34,44,L);hang(125,z,39,1)
for k in range(5):
 b(124,126,144-k,144-k,35+k,41,None);f(124,126,144-k,144-k,35+k,stair('spruce'))
roof(127,143,119,146,45,stair('dark_oak','west') if False else DK,'z',2,SP)
for x in range(122,129):f(x,x,119,146,44+(x-121)//3,'cut_copper')
for z in range(121,146,4):
 f(123,123,z,z+1,44,DO)
for z in [128,129,130,131,132]:b(135,138,z,z,46,50,None)
b(137,138,141,142,45,51,BR)
f(128,142,137,137,35,JT:='oak_planks');b(130,131,137,137,35,35,None)
supply(135,132-1,40,[('golden_apple',1),('leather_boots',1)])
# shop and covered grocer shelves face the side square
f(53,72,121,138,34,L)
frame(55,71,122,134,35,40,GR)
for x in (55,60,66,71):v(x,134,35,42,L)
for x in (56,67):win(x,134,36,4,3,'south',False)
b(62,64,134,134,35,38,None);b(71,71,127,128,35,38,None);b(58,59,122,122,35,38,None)
for z in range(121,139):f(54,72,z,z,43-(z-121)//4,'mossy_stone_bricks' if z%5==0 else 'dark_prismarine')
for x in (55,60,66,71):v(x,138,35,39,B)
for x in range(54,73):
 p(x,137,40,WT if x%4<2 else 'yellow_terracotta');p(x,138,39,WT if x%4<2 else 'yellow_terracotta')
for z in [124,127,130]:crate(56,z,35,3,3)
f(60,68,126,126,35,SP);p(66,126,36,'brewing_stand')
supply(59,124,35,[('baked_potato',8),('wheat',6),('saddle',1)])
for x in [57,69]:hang(x,136,40,2)
# rear stable
f(53,78,151,162,34,'coarse_dirt')
b(54,76,160,160,35,38,SP)
for x in range(54,77,5):
 for z in (151,160):v(x,z,35,40,B)
 f(x,x,151,160,35,F)
for z in range(150,162):f(53,77,z,z,42-(z-150)//3,SP)
for x in [55,60,65,70]:
 f(x,x+2,158,159,35,'hay_block');p(x,158,36,'hay_block');p(x+1,152,35,'water_cauldron:level=3')
supply(72,154,35,[('lead',2),('leather',5)])
# Courthouse on stone terrace: irregular west-to-south arcade, side stair and office above cells.
b(123,148,89,109,33,37,BL)
f(123,148,89,109,37,CS)
frame(128,146,91,105,38,45,SD)
for x in (128,132,137,142,146):v(x,105,38,46,CS)
for z in (91,96,101,105):v(128,z,38,46,CS)
for x in (129,133,139,143):
 win(x,105,39,2,4,'south',False)
for z in (92,97,102):win(128,z,39,2,4,'west',False)
for x in (128,132,140,144):
 for z in (91,105):
  v(x,z,38,45,BR)
for x in (124,130,136,142,147):
 v(x,109,38,45,CS);f(x-1,x+1,109,109,44,SD)
 for k in [-1,1]:
  p(x+k,109,43,stair('sandstone','east' if k==-1 else 'west',True))
 p(x,109,38,BL)
for z in (91,97,103):
 v(124,z,38,45,CS);f(124,124,z-1,z+1,44,SD)
f(123,147,90,110,45,BX);f(123,147,90,110,46,CS)
frame(124,146,91,109,47,47,SD)
for x in range(125,147,4):p(x,109,48,SD)
for k in range(4):f(127+k,139-k,110,110,47+k,SD)
for x,z,y in [(133,111,49),(133,111,47),(132,111,48),(134,111,48),(133,111,48)]:p(x,z,y,'yellow_terracotta')
b(132,135,105,105,38,42,None);b(128,128,98,100,38,41,None);b(146,146,96,98,38,41,None)
for x in (127,133,139,145):hang(x,108,45,3)
frontsteps(130,135,110,37,3)
for i in range(3):
 f(122-i,122-i,96,101,37-i,stair('sandstone','east'))
b(130,143,95,95,38,39,SP);b(136,138,95,95,38,39,None)
b(139,143,95,95,40,41,IR)
for x in (130,133,140,144):v(x,92,38,40,'bookshelf')
p(140,100,38,'cartography_table');p(134,94,38,'lectern:facing=south')
supply(131,93,38,[('minecart',2),('iron_pickaxe',1),('bread',4)])
# saloon balcony to law office by descending open timber truss at rear
f(107,113,108,110,40,SP);f(107,107,108,110,41,None)
for x in range(114,117):
 f(x,x,108,110,40-(x-114),stair('spruce','west'))
f(117,125,108,110,37,SP)
for x,h in [(108,40),(110,40),(121,37),(123,37)]:
 for z in (108,110):
  v(x,z,34,h+1,B);p(x,z,h+2,SS)
  line(x,z,h-3,x+2,z,h-1,L)
for z in (108,110):
 f(109,111,z,z,41,F);f(118,121,z,z,38,F)
f(123,125,110,110,38,None);f(123,125,109,109,38,None)
# bank: faceted west vault and recessed loggia at the market
b(82,102,81,98,33,36,'stone_bricks')
frame(83,101,82,94,37,44,'bricks')
for h in (37,43,44):frame(82,102,81,95,h,h,CS)
f(82,102,81,96,45,SD);f(83,101,82,95,46,ST);f(84,100,83,94,47,slab('stone_brick'))
for x in (83,88,95,100):
 for z in [94,97]:
  v(x,z,37,44,CS);p(x,z,37,ST);p(x,z,42,ST)
for x in [84,96]:b(x,x+2,94,95,38,41,IR)
f(82,101,96,98,43,SD);f(82,101,96,98,44,BR)
frontsteps(89,94,99,36,2);b(89,94,94,95,37,41,None)
for x in (86,91,98):hang(x,97,43,2)
for z in [84,89]:win(101,z,38,3,3,'east',False)
b(85,99,90,90,37,38,L);b(86,89,90,90,39,41,IR);b(93,99,90,90,39,41,IR)
b(91,92,90,90,37,38,None)
frame(84,91,83,89,37,43,'polished_deepslate')
v(91,86,37,38,'iron_door:facing=east,half=lower');p(91,86,38,'iron_door:facing=east,half=upper')
for x in [90,92]:p(x,86,37,'stone_pressure_plate')
supply(86,85,37,[('diamond',3),('gold_ingot',8),('golden_apple',2),('emerald',10)])
supply(98,83,37,[('iron_ingot',9),('arrow',20)])
# court square well under a small tiled canopy
for i in range(-3,4):
 for j in range(-3,4):
  t=i*i+j*j
  if t<=10:v(111+i,94+j,31,35,ST if t>=5 else 'water')
  if t<5:p(111+i,94+j,35,None)
for x in (108,114):v(x,94,35,39,B)
f(108,114,94,94,40,LX);v(111,94,36,39,'chain')
roof(107,115,92,96,40,CO,'x')
for x,z in [(105,92),(118,102),(120,121),(102,88),(151,84),(79,96)]:crate(x,z,34 if x==79 else 35)
# elevated church yard. Face toward south and set bell tower off the nave.
b(49,77,65,91,34,40,RS)
f(49,77,65,91,41,'packed_mud')
frontsteps(63,69,92,41,7,'red_sandstone')
for x in [62,70]:
 for i in range(7):
  v(x,92+i,34,42-i,BL);p(x,92+i,43-i,MS)
 lamp(x,92,44)
for x in [49,50,56,61,71,75,76]:
 v(x,91,41,42,BL);p(x,91,43,WALL)
frame(60,72,66,87,42,52,WT);f(60,72,66,87,41,SP)
for x in [60,72]:
 for z in [66,71,76,81,87]:
  v(x,z,42,53,B);v(x+(-1 if x==60 else 1),z,42,47,BL)
 for z in [68,73,78,83]:v(x,z,44,49,'orange_stained_glass_pane')
for z in range(69,85,4):
 f(60,72,z,z,51,BX)
 line(60,z,51,66,z,57,B);line(66,z,57,72,z,51,B)
 hang(66,z,51,3)
roof(59,73,65,88,53,DS,'z',1,SD)
for k in range(6):
 for x in [60+k,72-k]:p(x,88,52+k,B)
for x in (62,70):v(x,87,43,50,'yellow_stained_glass_pane')
b(65,67,87,88,42,46,None)
v(66,88,49,55,B);f(64,68,88,88,53,BX)
for z in (73,76,79,82):
 for x in [62,63,64,68,69,70]:
  if (x,z) not in [(64,82),(63,82),(68,79)]:p(x,z,42,stair('spruce','south'))
f(64,68,68,69,42,SD);p(66,69,43,'lectern:facing=south')
b(60,60,74,76,42,45,None)
# tower and bell stage
frame(71,78,81,88,42,54,CS);frame(71,78,81,88,52,53,BR)
b(71,72,83,85,42,45,None);b(74,75,88,88,42,45,None)
f(70,79,80,89,55,L)
for x in (71,78):
 for z in (81,88):v(x,z,42,63,B)
for z in [81,88]:f(71,78,z,z,62,LX)
for x in (71,78):f(x,x,81,88,62,LZ)
for i in range(5):
 f(70+i,79-i,80+i,89-i,63+2*i,PA if i%2 else CO)
 f(71+i,78-i,81+i,88-i,64+2*i,CO)
v(74,84,71,75,B);f(73,75,84,84,74,L)
f(71,78,86,86,61,BX);b(74,75,85,86,59,60,'yellow_terracotta');f(73,76,85,86,58,'cut_copper')
p(74,86,57,'bell:attachment=ceiling,facing=south')
v(76,86,45,57,'chain');p(76,86,44,'bell:attachment=ceiling,facing=south')
ladder(77,83,42,55,'west');p(78,83,55,B);p(77,83,56,None)
for x,z in [(52,71),(55,71),(52,76),(55,76),(52,81),(56,81),(54,86),(58,85)]:
 f(x,x+1,z,z+2,41,'coarse_dirt');v(x,z,42,43,choice([ST,'tuff','mossy_cobblestone']));p(x,z,44,slab('stone_brick'))
tree(51,86,41);frame(49,58,67,89,42,42,'mossy_cobblestone_wall');f(58,58,73,76,42,None);f(53,54,89,89,42,None)
# timber water tower with octagonal stave tank, copper bands and supply pipe
for x in [151,161]:
 for z in (125,135):v(x,z,34,51,B)
for h in (35,42,49):
 for z in (125,135):
  f(151,161,z,z,h,BX)
  if h<49:brace(151,161,z,h,h+7)
 for x in (151,161):
  f(x,x,125,135,h,BZ)
  if h<49:line(x,125,h,x,135,h+7,L)
for i in range(-8,9):
 for j in range(-8,9):
  d=hypot(i,j)
  if d<=7.6:p(156+i,130+j,50,SP)
  if d<6.5:
   v(156+i,130+j,51,60,'stripped_oak_log' if (i+j)%3 else L)
   for y in (51,54,59):p(156+i,130+j,y,'waxed_weathered_cut_copper')
  if d<7.6:p(156+i,130+j,61+int((7.6-d)/1.8),DS)
v(151,136,35,49,B);ladder(151,137,35,50);p(151,136,50,L)
v(162,130,35,53,'cut_copper');f(162,162,103,130,36,'cut_copper');f(162,162,130,148,35,CO)
# Wind pump, off-axis sails and broken slats
for x,z in [(47,132),(53,132),(47,138),(53,138)]:
 v(x,z,34,50,B)
 line(x,z,35,100-x,z,47,L)
for y in (40,48):frame(47,53,132,138,y,y,B)
f(46,54,131,139,49,SP);frame(47,53,132,138,50,54,SP);roof(46,54,131,139,55,DK)
f(50,50,132,142,53,BZ)
for dx,dy in [(1,3),(3,-1),(-1,-3),(-3,1)]:
 for j in range(1,14 if dx!=-1 else 9):
  x=50+round(dx*j/3);y=53+round(dy*j/3)
  p(x,140,y,L)
  if j>3:
   for k in range(1,4):
    if j==9 and k==3:continue
    p(x+round(dy*k/3),140,y-round(dx*k/3),WT if j%5 else 'light_gray_terracotta')
p(50,143,53,CO)
# gunsmith, separate test range
frame(56,71,106,117,35,40,'stripped_oak_log')
roof(55,72,105,118,41,DS,'x')
b(71,71,111,113,35,38,None);b(56,56,108,110,35,38,None)
for x in (58,63,68):win(x,117,36,2,3)
f(57,68,107,107,35,DK);f(58,64,113,113,35,SP)
p(64,107,36,'grindstone');p(61,110,35,'fletching_table')
for x in (58,67):v(x,116,35,38,'barrel')
for z in (106,112):b(45,55,z,z,35,37,BL)
b(45,45,106,112,35,39,BL);p(46,109,36,'target')
supply(65,108,35,[('crossbow',1),('arrow',32),('iron_helmet',1)])
hang(61,111,43,3);hang(67,112,42,2)
# Set the staircase in sight of the doors and open one bay of the mezzanine.
b(99,99,120,121,35,41,None);f(99,99,120,121,40,SP)
b(96,98,121,123,35,36,None)
for k in range(6):
 z=120-k
 b(98,99,z,z,35+k,42,None)
 f(98,99,z,z,35+k,stair('spruce'))
 p(97,z,36+k,F);p(97,z,35+k,LZ)
 if k in [0,5]:lamp(97,z,37+k)
for x in [84,99]:v(x,122 if x==84 else 113,35,45,L)
for z in (108,110):
 f(111,113,z,z,39,BX)
 f(117,123,z,z,36,BX)
for z in (105,110):hang(110,z,40,2) if z==110 else None
for i in range(6):
 p(78+i,137,35,'hay_block' if i<2 else 'barrel') if i%3==0 else None
# open awnings spill into the street. Suspension ropes bow under lamps.
def strand(x,z,y,X,Z,U,drop,flags):
 n=max(abs(x-X),abs(z-Z))
 for i in range(n+1):
  t=i/n;xx=round(x+t*(X-x));zz=round(z+t*(Z-z));yy=round((1-t)*y+t*U-4*t*(1-t)*drop)
  if i:
   if zz!=lastz and xx!=lastx and not V[xx,lastz,lasty]:p(xx,lastz,lasty,DB)
   if yy!=lasty and not V[xx,zz,lasty]:p(xx,zz,lasty,DB)
  if not V[xx,zz,yy]:p(xx,zz,yy,DB)
  lastx,lastz,lasty=xx,zz,yy
  if 0<i<n and i%4==2 and not V[xx,zz,yy-1]:
   if flags:
    p(xx,zz,yy-1,choice([WT,'yellow_terracotta','red_wool',G]))
   else:hang(xx,zz,yy,1)
strand(107,129,46,124,135,44,2,True)
strand(107,114,46,125,121,45,2,False)
strand(103,96,44,124,92,44,3,True)
strand(71,133,41,79,125,45,3,False)
def stall(x,z,base,col):
 for a in [x,x+5]:
  for k in [z,z+3]:v(a,k,base+1,base+4,F)
 for i in range(6):
  f(x+i,x+i,z,z+3,base+5,WT if i%3==0 else col)
  p(x+i,z+4,base+4,WT if i%3==0 else col)
 f(x,x+5,z+3,z+3,base+1,SP)
 p(x+2,z+3,base+2,'melon');p(x+4,z+3,base+2,'pumpkin')
 barrel(x,z+1,base+1);hang(x+4,z+1,base+5,1)
stall(99,99,34,'yellow_terracotta')
stall(117,84,34,'red_wool')
stall(67,141,34,'cyan_wool')
# elongated forge, breezeway and vented forge stack
b(126,146,72,83,35,39,None);f(126,146,72,83,34,'stone_bricks')
for x in [126,133,140,146]:
 for z in (72,82):v(x,z,35,42,L)
b(126,146,72,73,35,39,BL);b(143,145,72,73,35,38,None)
for z in range(71,85):f(125,147,z,z,42+min(z-71,84-z)//2,DS)
for x in (125,133,141,146):f(x,x,71,84,41,BZ)
b(128,132,74,78,35,39,BR);b(129,131,75,78,36,37,'polished_blackstone')
for x in range(129,132):p(x,78,36,'magma_block')
p(130,78,37,'campfire');b(129,131,75,77,40,49,BR);f(128,132,74,78,49,'polished_blackstone_bricks')
v(130,76,40,49,None)
p(134,79,35,'anvil');p(135,79,35,'water_cauldron:level=3')
for x in [136,137,138,139]:p(x,74,37,'blast_furnace:facing=south');p(x,74,36,ST);p(x,74,35,ST)
p(140,79,35,'smithing_table');hang(137,80,43,3)
supply(141,75,35,[('iron_ingot',7),('coal',6),('iron_pickaxe',1)])
# transfer warehouse. transverse loading hall, clerestory, timber piers
f(150,173,76,100,34,'coarse_dirt')
f(151,171,77,97,35,SP)
frame(152,170,78,94,36,45,'stripped_spruce_log')
for z in [78,94]:
 for x in [152,157,164,170]:v(x,z,36,47,B)
 b(158,163,z,z,36,42,None);f(156,165,z,z,42,BX)
 for x in (154,166):win(x,z,38,2,3,'north' if z==78 else 'south')
for x in [152,170]:
 for z in [78,83,89,94]:v(x,z,36,46,B)
 b(x,x,84,87,36,40,None)
for x in [150,171]:
 f(x,x,84,87,35,stair('spruce','east' if x==150 else 'west'))
f(157,164,98,98,35,stair('spruce'))
f(157,164,76,76,35,stair('spruce','south'))
roof(151,171,77,95,46,'cut_copper','z',3)
b(158,164,80,92,49,51,SP);b(158,164,81,91,50,50,GL);roof(157,165,79,93,52,DK)
for z in (79,85,91):
 f(152,170,z,z,45,BX);hang(161,z,45,3)
for x in [153,166]:
 f(x,x+3,79,93,41,DK)
 for z in [80,89,92]:crate(x,z,36,4,3)
for x in [155,167]:ladder(x,84,36,41,'south');v(x,83,36,41,B)
f(161,161,90,99,45,BZ);v(161,97,40,44,'chain');p(161,97,39,'barrel')
supply(164,80,36,[('raw_iron',8),('copper_ingot',12),('rail',16)])
# station terminus. Street rises into high timber platform by stairs on the centre line.
for z in range(62,80):
 for x in range(94,126):
  h=38 if z<=74 else max(34,112-z)
  v(x,z,h+1,40,None);v(x,z,34,h,'red_sandstone');p(x,z,h,SP if z<75 else 'coarse_dirt')
frontsteps(105,115,75,38,4,'spruce')
for x in [96,103,117,124]:
 for z in (63,72):
  v(x,z,39,46,B);v(x,z,39,39,BL)
  line(x,z,42,x+(-2 if x%2 else 2),z,45,L)
 f(x,x,62,74,46,BZ)
for z in range(61,75):
 h=46+min(z-61,74-z)//2
 f(94,125,z,z,h,CO if z%5 else PA)
for x in range(95,126,5):
 f(x,x,62,74,45,BZ);hang(x,68,45,2)
frame(97,103,65,71,39,43,L);f(97,103,65,71,44,SP)
win(99,71,40,3,2,'south',False);b(103,103,67,68,39,41,None)
supply(98,66,39,[('minecart',2),('powered_rail',4),('redstone_torch',3)])
for x in range(117,124):p(x,70,39,stair('spruce','north'))
for x in (93,126):
 v(x,73,38,46,B);hang(x,72,46,3);f(x,x,72,74,46,LZ)
for x in range(74,168):
 for z in (60,):
  p(x,z,38,LZ if x%2 else 'gravel')
  if x%2:f(x,x,z-1,z+1,38,LZ)
  if x%11 in (0,1,2) or x in [75,76,165,166]:
   p(x,z,38,'redstone_block');p(x,z,39,'powered_rail:shape=east_west,powered=true')
  else:p(x,z,39,'rail:shape=east_west')
for x in (74,167):p(x,60,39,B)
for x in range(118,153):p(x,57,39,'rail:shape=east_west')
f(118,152,57,57,38,SP)
for z in (58,59):p(152,z,39,'rail:shape=north_south');p(152,z,38,LZ)
p(152,57,39,'rail:shape=south_west')
# industrial piles, smelter and twin stacks
for x,z,r in [(138,65,5),(148,68,4),(133,69,3),(158,56,4)]:
 for i in range(-r,r+1):
  for j in range(-r,r+1):
   h=round((r-hypot(i,j))*.93+rd.random()*.8)
   for k in range(h):p(x+i,z+j,39+k,choice([RA,'coal_ore','andesite','iron_ore','tuff','raw_iron_block']))
 f(x-r,x+r,z+r,z+r,39,LX)
for x,z,h in [(164,68,66),(171,65,58)]:
 b(x-4,x+4,z-4,z+4,38,42,'polished_blackstone_bricks')
 for y in range(43,h+1):
  r=3 if y<47 else 2 if y<51 else 1
  frame(x-r,x+r,z-r,z+r,y,y,BR if y%7 else DS)
 frame(x-2,x+2,z-2,z+2,h,h,DS)
 for a in [-2,0,2]:
  p(x+a,z+4,40,'blast_furnace:facing=south,lit=true');p(x+a,z+4,39,'magma_block')
 b(x-2,x+2,z+5,z+6,38,38,'magma_block')
f(155,174,61,62,46,DK)
for x in [155,159,166,173]:v(x,62,38,46,B)
ladder(155,63,39,46)
# stepped open cut with wooden trestle, crane, point of contact with the mine
for x in range(50,173):
 for z in range(24,57):
  if .60<pr[x,z]<1.08 and ht[x,z]>=20 and rd.random()<.06:
   p(x,z,ht[x,z],choice(['iron_ore','coal_ore','copper_ore']))
# industrial bridge
f(45,175,43,47,42,SP);rail(45,175,45,42)
for z in (43,47):
 f(45,175,z,z,41,BX);f(45,175,z,z,43,F)
for x in range(47,175,10):
 for z in [43,47]:
  y=max(13,min(40,ht[x,z]-1))
  for i in (x-1,x+1):
   v(i,z,min(14,y),42,B);p(i,z,43,L)
  for h in range(y,41,7):f(x-2,x+2,z,z,h,LX)
  if x<157:
   for h in [18,29]:
    if ht[x,z]<h+6 or ht[x+10,z]<h+6:brace(x+1,x+9,z,h,h+10)
  for i in range(5):
   if x+i<175:p(x+i,z,37+i,L)
   p(x-i,z,37+i,L)
  if x%20==7:lamp(x, z,44)
 f(x-1,x+1,42,48,41,BZ)
for x in range(45,176):
 b(x,x,43,47,44,48,None)
 if x%10 in (5,6,7) or x in (46,174):
  p(x,45,42,'redstone_block');p(x,45,43,'powered_rail:powered=true,shape=east_west')
for x in (45,175):p(x,45,43,B)
for x in [47,57,77,97,117,137,157,167]:
 for z in (43,47):p(x,z,43,B);lamp(x,z,44)
for x in [54,152]:
 f(x,x+5,47,52,42,SP);f(x,x+5,47,47,43,None)
 frontsteps(x,x+5,53,42,4,'spruce')
 f(x,x+5,57,58,38,SP)
 for i in (x,x+5):v(i,51,15,42,B)
f(53,81,57,58,38,SP)
for x in (54,60,66,72,78):v(x,57,14,38,L)
# three suspended galleries spanning east face. staircase route to open mine bottom.
def walkdeck(a,c,z,q,h):
 b(a,c,z,q,h,h+4,None);f(a,c,z,q,h,SP)
 for x in range(a,c+1,5):
  for j in (z,q):v(x,j,13,h-1,B)
  p(x,z,h+1,DB)
  if x%2:lamp(x,z,h+2)
walkdeck(122,151,53,56,38)
walkdeck(120,148,49,52,30)
walkdeck(113,141,43,46,22)
walkdeck(104,136,37,41,14)
for x,z,h,di in [(142,54,38,-1),(126,50,30,1),(135,44,22,-1)]:
 end=x+di*8
 for j in range(8):
  xx=x+di*j
  b(xx,xx,z,z+2,h-j-2,h-j+4,None)
  f(xx,xx,z,z+2,h-j,stair('spruce','east' if di==-1 else 'west'))
  f(xx,xx,z,z+2,h-j-1,LZ)
  for zz in (z-1,z+3):
   p(xx,zz,h-j,B);p(xx,zz,h-j+1,F)
 a,c=sorted([end,end+di])
 b(a,c,z-4,z+2,h-8,h-3,None)
 f(a,c,z-4,z+2,h-8,SP)
for a,c,z,q,y in [(126,133,51,54,38),(139,145,49,53,30),(116,120,42,45,22)]:
 for x in (a,c):
  for j in (z,q):v(x,j,y-3,y+8,B)
 f(a,c,z,q,y+8,SP);hang(a+2,q,y+8,3)
# pit headframe with diagonal braces, pulley and suspended bucket
for x in [118,126]:
 for z in [52,58]:
  v(x,z,14,63,B)
  line(x,z+5,38,x,z,60,L)
for y in (39,47,55,63):
 frame(118,126,52,58,y,y,L)
 if y<60:
  for x in (118,126):line(x,52,y,x,58,y+8,L)
f(117,127,50,59,63,SP)
for x in (118,126):
 f(x,x,47,58,62,BZ)
 line(x,53,55,x,47,62,B)
f(118,126,47,47,62,BX)
for i in range(40):
 t=i*.15708;p(122+round(cos(t)*3),49,65+round(sin(t)*3),DK)
f(119,125,49,49,65,BX);v(122,49,62,68,L)
v(122,47,48,62,'chain');frame(121,123,46,48,48,49,'iron_bars');f(121,123,46,48,47,'iron_block')
# ladder and service return at mine; protected from wall intrusions
b(113,117,52,55,15,41,None);f(113,117,52,55,14,SP)
v(114,54,14,41,B);ladder(115,54,15,39,'east')
f(116,117,52,55,38,SP);f(116,117,56,59,38,SP)
# Real cellar stair at the edge of the bar. No external access command is needed.
def stairs_down(x,w,z,h,n,m='spruce',back=0):
 for j in range(n):
  t=h-j
  b(x,x+w-1,z-j,z-j,t,t+4+back,None)
  f(x,x+w-1,z-j,z-j,t,stair(m,'south'))
  f(x,x+w-1,z-j,z-j,t-1,SP if m=='spruce' else ST)
def room(a,c,d,e,h,hi,side=ST,base=ST,top=ST):
 b(a,c,d,e,h+1,hi-1,None);frame(a,c,d,e,h,hi,side)
 f(a,c,d,e,h,base);f(a,c,d,e,hi,top)
room(77,91,100,113,24,31,BL,SP,BL)
for z in (102,107,111):
 for x in (78,90):v(x,z,25,30,L)
 f(78,90,z,z,30,BX);hang(85,z,30,2)
for z in [101,104,108,111]:crate(79,z,25,2,3)
for x in range(84,90):p(x,112,25,'barrel:facing=north')
supply(79,106,25,[('torch',12),('bread',5),('milk_bucket',1)],'east')
stairs_down(81,2,119,34,10)
for z in range(111,119):
 p(83,z,35,F);p(80,z,35,F)
for x in (80,83):lamp(x,118,36)
# Underground lock-up. Open sally port and one cell broken out through its back wall.
room(123,146,87,111,24,31,ST,'polished_andesite',BL)
for z in [88,94,100]:
 for x in (124,135):
  b(x,x+5,z,z,25,29,ST)
  if z==100:continue
  face=x+5 if x==124 else x
  b(face,face,z+1,z+5,25,29,IR)
  bed(x+2,z+3,25,'gray');p(x+3,z+4,25,'cauldron')
  if x==135 or z==88:b(face,face,z+2,z+3,25,27,None)
for z in [89,96,102,109]:
 for x in [130,134]:
  v(x,z,25,30,ST);p(x,z,25,DS);p(x,z,29,DS)
 f(124,145,z,z,30,BX);hang(132,z,30,2)
for x in [125,129,133,137,141]:
 v(x,104,25,30,B);f(x,x+3,104,104,29,LX)
b(124,129,104,104,25,28,IR);b(137,141,104,104,25,28,IR)
b(138,139,104,104,25,27,None)
for x in [127,131,135,139,143]:hang(x,108,31,3)
for x in [125,128,143]:crate(x,109,25)
supply(145,106,25,[('iron_sword',1),('shield',1),('bread',4)],'west')
stairs_down(143,2,103,37,13,'stone_brick')
for z in range(99,104):p(142,z,38,IR);p(145,z,38,IR)
# Earth passage between cellar and cells. The south edge hides a crawl-out behind stacked freight.
def adit(a,c,d,e,y):
 b(a,c,d,e,y+1,y+5,None);f(a,c,d,e,y,'andesite')
 for x in range(a,c+1):
  for z in range(d,e+1):
   if rd.random()<.23:p(x,z,y,choice(['coarse_dirt','tuff','gravel']))
adit(90,123,105,109,24)
for x in (92,98,105,111,116,122):
 for z in (105,109):v(x,z,25,29,L)
 f(x,x,105,109,29,BZ)
 if x!=105:hang(x,108 if x%2 else 106,29,2)
for x in [94,109,118]:crate(x,109,25,2,2)
# Angled shaft with rail on the left and safe stairs alongside it. Bed slopes to the north.
for z in range(80,106):
 h=14+min(10,max(0,(z-83)//2))
 adit(97,103,z,z,h)
 if z%2 and 85<=z<=103:f(100,102,z,z,h,stair('stone_brick','south'))
 p(98,z,h,LX);p(98,z,h+1,'rail:shape='+('ascending_south' if z%2==0 and 84<=z<=102 else 'north_south'))
 if z%5==3:
  for x in (97,103):
   v(x,z,h+1,h+5,B);p(x+(1 if x==97 else -1),z,h+4,L)
  f(97,103,z,z,h+5,LX);hang(102,z,h+4,1)
 if z in [81,87,93,99]:
  for x in [96,104]:
   for i in range(3):p(x,z+i,h+i+1,choice(['iron_ore','copper_ore','coal_ore']))
adit(97,112,73,80,14);adit(107,113,47,76,14)
for z in [74,79]:
 f(97,112,z,z,19,BX)
 for x in [97,104,112]:v(x,z,15,19,L)
 hang(101,z,19,2);hang(109,z,19,1)
for z in range(77,80):p(98,z,15,'rail:shape=north_south')
p(98,76,15,'rail:shape=south_east')
for x in range(99,109):p(x,76,15,'rail:shape=east_west')
p(109,76,15,'rail:shape=north_west')
for z in range(49,76):p(109,z,15,'rail:shape=north_south')
for z in [52,57,62,68,73]:
 for x in [107,113]:
  v(x,z,15,19,L);p(x,z,15,ST);p(x+(-1 if x==113 else 1),z,18,B)
 f(107,113,z,z,19,BX);hang(111,z,19,2)
# Side seam runs around the fallen rocks, rejoins behind the second timber.
adit(89,96,77,81,14);adit(88,93,64,78,14)
adit(91,106,63,67,14);adit(92,96,66,69,14)
for x in range(89,107):
 for j in range(4):
  z=62 if x>=92 else 63
  p(x,z,15+j,choice(['gold_ore','iron_ore','tuff','stone','stone','stone']))
for x,z in [(93,78),(89,70),(92,65),(100,66)]:
 v(x,z,15,20,L);hang(x+1,z,20,2)
for x,z in [(91,74),(92,74),(93,73),(92,72),(102,65)]:
 v(x,z,15,rd.randint(16,18),'tuff')
supply(90,68,15,[('raw_gold',7),('diamond_pickaxe',1),('torch',10)])
crate(101,73,15,2,2);crate(112,58,15)
# Pit landing, ladder and exit to the old stonework behind the mine.
adit(108,113,31,48,14)
b(113,117,52,55,15,41,None);f(113,117,52,55,14,SP)
v(114,54,14,41,B);ladder(115,54,15,38,'east')
f(116,117,52,59,38,SP);b(116,117,55,59,39,42,None)
f(111,115,46,51,14,SP)
# Submerged floor with two intact raised aisles, collapsed western gallery and open central dais.
room(93,126,6,26,6,20,'deepslate_bricks',DS,'polished_deepslate')
b(106,114,24,28,7,13,None);f(106,114,24,28,6,DS)
stairs_down(108,5,34,14,8,'deepslate_tile')
for z in (9,14,19,24):
 f(94,125,z,z,19,'deepslate_bricks')
 for x in (97,103,117,123):
  b(x-1,x+1,z-1,z+1,7,8,'deepslate_bricks')
  v(x,z,9,17,'polished_basalt')
  for h in (9,16):p(x,z,h,'chiseled_deepslate')
  b(x-1,x+1,z-1,z+1,17,18,DS)
  for i in [-1,1]:p(x+i,z,16,stair('deepslate_brick','west' if i==1 else 'east',True))
 for a in range(6):
  for x in (104+a,116-a):v(x,z,13+min(5,a*2),19,'deepslate_bricks')
 for x in (100,120):hang(x,z,19,6)
for x in [105,113]:
 f(x,x+2,10,23,5,'prismarine');f(x,x+2,10,23,6,'water')
 for z in (11,16,22):p(x+1,z,5,'sea_lantern')
for z in [13,21]:f(103,117,z,z+1,6,'polished_andesite')
for x in [108,112]:f(x,x,10,24,6,CO)
for x in (104,116):
 for z in (10,15,20,24):
  p(x,z,7,DS);lamp(x,z,8)
for j in range(3):
 f(104+j,116-j,7,11-j,7+j,DS)
 f(105+j,115-j,11-j,11-j,7+j,stair('deepslate_tile'))
for x in (106,114):
 v(x,8,9,14,PA);lamp(x,8,15)
for z in [10,16,20]:
 for x in range(94,99):v(x,z,7,rd.randint(8,12),'tuff')
for x in (108,112):v(x,7,10,16,'chiseled_deepslate');lamp(x,7,17)
for i in range(2):f(109+i,111-i,7,7,15+i,'gold_block')
supply(110,8,10,[('enchanted_golden_apple',1),('diamond',5),('gold_ingot',8),('ender_pearl',3)])
# Skylight opens from a narrow slot in the cliff, edged by a broken stone arch.
b(109,111,16,17,19,100,None)
for z in (27,32):
 y=z-20
 for x in (107,113):
  v(x,z,y,y+6,ST);p(x,z,y+1,DS)
 f(107,113,z,z,y+6,DS)
 for x in (108,112):hang(x,z,y+6,2)
# Retain 3 blocks of clear headroom through the first courthouse bay.
b(123,125,109,109,38,41,None);f(123,125,109,109,42,LX)
for z in (107,111):v(124,z,37,43,CS)
# Remove the blocked booth, give deliveries a cross-aisle between cellar and bar.
b(83,85,112,115,35,37,None);f(83,83,114,115,35,F)
b(114,114,152,154,35,37,None)
# footbridge around the upper stair cut and two landing turns
b(123,135,47,48,30,34,None);f(123,135,47,48,30,SP)
f(123,135,47,47,31,DB)
b(124,125,49,50,31,34,None);b(133,134,49,50,31,34,None)
b(134,137,47,49,23,26,None);f(134,137,47,49,22,SP)
b(136,137,44,46,23,26,None);f(136,137,44,46,22,SP)
b(152,154,56,58,39,43,None);f(152,154,56,58,38,SP)
frontsteps(152,154,53,42,4,'spruce')
b(152,154,53,53,43,46,None)
for j in range(4):b(152,154,53+j,53+j,43-j,46-j,None)
# Westward return passes *through* the mesa, with two bays daylighting its north side.
b(53,85,56,58,39,44,None);f(53,85,56,58,38,SP)
b(81,84,59,63,39,43,None);f(81,84,59,63,38,SP)
for x in [60,65,70,75,80]:
 for z in (55,59):v(x,z,37,44,L)
 f(x,x,55,59,44,BZ);hang(x,57,44,2)
for x in [61,72]:b(x,x+2,52,55,40,43,None)
b(124,125,49,52,31,33,None)
# Storefront has an octagonal copper lantern above a naturally lit banking hall.
for x in range(83,102):
 for z in range(82,96):
  d=max(abs(x-92),abs(z-88),ceil((abs(x-92)+abs(z-88))*.71))
  if d<=6:
   if d==6:v(x,z,46,48,CS)
   if d==5:v(x,z,46,50,L if x%3==0 or z%3==0 else 'yellow_stained_glass')
   if d<5:v(x,z,44,50,None)
   p(x,z,50+(6-d)//2,CO if d%2 else PA)
   if d in (2,4):p(x,z,49+(6-d)//2,PA)
for x in [87,97]:
 f(x,x,80,96,47,ST)
v(92,88,53,55,B);p(92,88,56,'gold_block')
for x in [82,102]:v(x,95,37,47,ST)
for i in range(4):f(85+i*2,99-i*2,98,98,45+i,CS)
f(89,95,99,99,46,BR);p(92,99,47,'gold_block')
# Court roof with raised stone gable above the main steps, shorter lateral ridge and flues.
roof(126,146,90,106,47,'deepslate_tiles','x',2,BR)
roof(126,140,99,110,48,'deepslate_tiles','z',2,CS)
for j in range(4):
 f(126+2*j,140-2*j,110,110,48+j,CS)
 for x in (126+2*j,140-2*j):p(x,111,48+j,slab('stone_brick'))
for x in [129,142]:
 b(x,x+1,93,94,47,53,BR);f(x-1,x+2,92,95,53,'polished_blackstone_brick_slab')
f(133,133,111,111,50,'yellow_terracotta')
for j in range(6):
 f(129+j,137-j,110,110,47+j,SD) if j<4 else None
# Stepped secondary tank landing connects to the water-tower ladder.
f(151,154,136,136,50,SP)
f(152,154,137,137,50,SP)
frontsteps(54,59,53,42,4,'spruce')
for j in range(4):b(54,59,53+j,53+j,43-j,46-j,None)
# West gate can only be released from the deep hall. Its lever powers the adjacent door frame.
for t in range(38):
 x=91-t;z=14+t;h=6+min(10,t//3)
 for a in range(-3,4):
  for j in range(-3,4):
   if a*a+j*j>10 or x+a>=93:continue
   i=x+a;k=z+j;u=6+max(0,min(10,(k-14)//3))
   v(i,k,u+1,u+6+(i+k)%2,None)
   p(i,k,u,stair('stone_brick','south') if (k-14)%3==0 and 16<k<=44 else choice([ST,'tuff','mossy_stone_bricks']))
for t in (2,9,16,22,29,35):
 x,z=91-t,14+t;y=6+min(10,t//3)
 v(x+2,z,y+1,y+7,DS);p(x+2,z,y+2,PA)
 f(x,x+2,z,z,y+5,DS);hang(x,z,y+5,2)
for x,z in [(94,11),(94,16)]:
 v(x,z,7,10,'polished_basalt');lamp(x,z,11)
for z in (13,15):v(93,z,7,11,CO)
for j,s in enumerate(['lower','upper']):p(93,14,7+j,'iron_door:facing=east,half='+s)
p(94,13,8,'lever:face=wall,facing=east')
b(91,92,13,15,7,10,None);f(91,92,13,15,6,DS)
f(93,93,14,14,6,DS);p(93,14,9,PA)
# A wedge of daylight from the broken pit wall cuts across the stair.
for x in range(68,72):
 for z in range(32,35):
  v(x,z,16,40,None)
  if z==32:f(x,x,32,32,15,IR)
# Underground landing crosses beneath the western rail junction.
b(49,56,48,54,17,22,None);f(49,56,48,54,16,ST)
for z in range(55,80):
 h=z-38
 b(50,51,z,z,h+1,h+5,None)
 f(50,51,z,z,h,stair('stone_brick','south'))
 for x in (49,52):
  v(x,z,h,h+3,ST if z%4==1 else BL)
  if z%5==0:p(x,z,h+2,'shroomlight')
b(50,51,80,81,42,45,None);f(50,51,80,81,41,ST)
for x in (49,52):
 v(x,79,41,45,ST)
 p(x,79,46,slab('stone_brick'))
f(49,52,79,79,45,ST)
for z in range(75,79):p(52,z,42,WALL)
for z in [52,53]:f(49,56,z,z,22,BX)
hang(50,53,22,2)
# Repair hangers, ore line and loose terrain; retain the vent above the inn.
for x,z,y in [(61,55,44),(62,52,44),(74,58,45)]:p(x,z,y,RS)
p(74,53,44,None)
for x,z in [(93,204),(101,193),(105,173)]:
 for y in range(35,41):
  if g(x,z,y)=='cactus':p(x,z,y,None)
for z in (123,129,135,142):f(129,141,z,z,44,BX)
for x in (57,157):p(x,47,44,None)
p(141,57,38,LX)
# Open the final turn of the entrance to the well, mark the line of fire with low cover.
for x,z in [(114,120),(109,133),(117,116),(119,118),(110,96)]:
 barrel(x,z,35)
 if z in [133,116]:barrel(x,z,36)
p(116,116,35,'hay_block');p(118,117,35,'hay_block')
# A real shearable alarm on the street. The hook powers the post holding the bell.
for x in [108,119]:v(x,121,35,35,L)
p(108,121,36,'bell:attachment=floor,facing=south')
p(109,121,35,'tripwire_hook:facing=east,attached=true')
p(118,121,35,'tripwire_hook:facing=west,attached=true')
f(110,117,121,121,35,'tripwire:attached=true,east=true,west=true')
# Additional chests use pre-existing loot tables in the local mod samples.
tables={}
def cache(x,z,h,table,face='south'):
 supply(x,z,h,[],face);tables[x,z,h]='riftstrata:chests/'+table
cache(118,151,48,'wilderness/tower')
cache(127,133,40,'wild_badlands/inn','west')
cache(75,85,56,'wilderness/chapel')
cache(58,87,42,'wilderness/grave')
cache(74,159,35,'wild_badlands/camp','north')
cache(166,91,36,'wild_badlands/wagon','west')
cache(102,79,15,'wild_badlands/mine','north')
cache(125,39,15,'wilderness/mine')
cache(143,101,25,'wilderness/hunter','west')
# Distinct combat zones share a single state per playthrough.
zones={}
def zone(key,bounds,*spawns):
 zones[key]=(bounds,spawns)
 for kind,x,z,y in spawns:mob(kind,x,z,y)
zone('gate',(93,142,34,111,161,39),('corpse_dog',114,141,35),('corpse_dog',117,137,35))
zone('alarm',(107,113,34,121,127,44),('ash_feather_hunter',125,127,40),('corpse_dog',116,111,35))
zone('saloon',(85,113,34,102,126,44),('ash_feather_hunter',101,109,41),('corpse_dog',95,114,35))
zone('court',(124,93,37,145,112,43),('ash_feather_hunter',136,96,38),('bone_stitcher',141,101,38))
zone('cells',(113,89,24,145,111,31),('red_clad_ghost',132,93,25),('corpse_dog',140,107,25))
zone('chapel',(60,73,41,77,90,53),('bell_keeper',66,71,42),('red_clad_ghost',58,74,42))
zone('station',(98,60,38,127,76,43),('ash_feather_hunter',122,65,39),('corpse_dog',109,62,39))
zone('pit',(121,41,14,148,56,33),('silent_miner',124,50,31),('acid_beetle',131,40,15))
zone('mine',(95,55,14,112,95,23),('silent_miner',106,78,15),('acid_beetle',109,59,15))
zone('hall',(96,9,6,125,25,14),('lampless_watchman',100,16,7),('stele_bearer',120,15,7),('red_clad_ghost',110,12,7))
# Backlit sanctuary. Two stepped recesses break up the formerly blank end wall.
for x in (61,62,70,71):
 v(x,67,42,48,'bookshelf' if x in (61,71) else B)
for x in (63,69):
 v(x,66,43,51,CS);v(x,67,42,44,ST);lamp(x,67,45)
for i in range(-2,3):
 for j in range(-3,4):
  if abs(i)+abs(j)>3:continue
  p(66+i,66,48+j,'orange_stained_glass' if abs(i)+abs(j)>1 else 'yellow_stained_glass')
  if abs(i)+abs(j)==3:p(66+i,67,48+j,CS)
for x in (64,68):
 v(x,68,43,44,L);lamp(x,68,45)
v(66,67,45,50,B);f(65,67,67,67,48,LX)
f(65,67,70,83,42,'red_carpet')
for x in (65,66,67):p(x,82,42,None)
for x in [61,71]:
 for z in [68,73,78,83]:hang(x,z,51,4)
# Bar mirror, shelf, crockery, service opening. Amber glass to pull the eye to the hatch.
f(89,93,107,107,39,LX);f(89,93,108,108,37,SS)
for x in [89,90,92,93]:p(x,108,38,'flower_pot')
for x in [86,94]:hang(x,109,40,2)
p(91,108,38,'brewing_stand')
# Locomotive workshop and flag stop. The short opposing flight provides a protected firing angle.
for x in [104,116]:
 v(x,75,35,40,B);p(x,75,41,L);lamp(x,75,42)
 for i in range(1,4):
  v(x,75+i,34,40-i,L);p(x,75+i,41-i,SS)
 p(x,76,40,DB)
for x in [107,113]:
 v(x,73,39,46,L);p(x,73,39,BL)
 for a in [-1,1]:p(x+a,73,44,stair('spruce','east' if a<0 else 'west',True))
f(106,114,73,73,45,BX)
for x in [108,112]:hang(x,73,45,2)
for x in (105,115):
 f(x,x,78,79,34,'coarse_dirt')
# A hanging cargo cage above the yard and sleepers next to a stopped minecart.
for x in [143,151]:v(x,67,39,47,B)
f(142,152,67,67,47,LX)
for x in [146,148]:v(x,67,44,46,'chain')
f(146,148,66,68,44,SP)
for x in (146,147,148):p(x,67,45,RA)
# Frame the gap between the two ends of the collapsed silver rail.
for x,z in [(105,187),(108,184),(111,183)]:
 f(x-1,x+1,z,z,35,slab('dark_oak'))
for x in [107]:
 p(x,150,35,'coarse_dirt' if x==100 else 'barrel')
# Lower broken store window, patched cornice, turned cart outside the smithy.
b(57,58,134,134,36,37,None);p(58,134,36,stair('spruce','east'))
for x in [63,64,65]:p(x,138,39,None)
p(65,137,40,LX);p(65,136,40,LZ)
for x in [148,149]:
 for z in [83,85]:p(x,z,35,'spruce_log:axis=x')
 f(x,x,82,85,36,SP)
barrel(149,84,37);p(148,84,37,RA)
# Light sandstone nosings and inset treads make the flight legible against the pale terrace in full sun.
for j in range(7):
 for x in (63,69):p(x,92+j,41-j,stair('sandstone'))
 if j in (1,4):f(64,68,92+j,92+j,41-j,stair('smooth_red_sandstone'))
 if j in (2,5):
  for x in (62,70):
   p(x,92+j,43-j,ST);lamp(x,92+j,44-j)
for x in [62,70]:p(x,92,43,ST)
# A second shears pickup before the main street. Step out of the inn onto a covered firing position.
supply(119,132,37,[('shears',1),('arrow',8),('bread',2)],'west')
# Both supply carts need a foothold, reachable before any equipment drops.
for x,z in [(84,189),(119,135)]:
 p(x,z,35,stair('spruce'))
 p(x,z-1,35,LX)
 p(x,z-1,36,stair('spruce'))
p(84,191,35,None);barrel(82,191,35)
f(119,119,135,136,36,None)

# Apply the final art pass before the shared volume goes to the template writer and cameras.
from pathlib import Path as _Path
exec(compile(_Path(__file__).with_name('weathering.py').read_text(), 'weathering.py','exec'))
