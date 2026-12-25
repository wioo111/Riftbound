"""Local-space art pass, executed once after the structural floorplan."""
weather=random.Random(197)
pick=weather.choice
char='coal_block';black='polished_blackstone_bricks';dark='stripped_dark_oak_log'
web='cobweb';crack='cracked_deepslate_bricks';grit='cobbled_deepslate';oxide='red_nether_bricks'
soul='soul_lantern';hanging='lantern:hanging=true';blue='soul_lantern:hanging=true'
def empty(x,z,y,m):
 if g(x,z,y)=='air':p(x,z,y,m)
def drape(x,z,top,depths,mat='red_wool',along_z=False):
 for k,d in enumerate(depths):
  a=x+(0 if along_z else k);c=z+(k if along_z else 0)
  if d:v(a,c,top-d+1,top,mat)
def small_flame(x,z,h,n=3):
 p(x,z,h,f'candle:candles={n},lit=true')
def yank(x,z,y):
 p(x,z,y,None)
 while g(x,z,y+1)=='chain':y+=1;p(x,z,y,None)
def extinguish(box,keep):
 a,c,d,e,y,h=box
 for x,z,u in np.argwhere(np.isin(V[a:c+1,d:e+1,y:h+1],[mid('lantern'),mid(hanging)])):
  xx,zz,yy=map(int,[x+a,z+d,u+y])
  if (xx,zz,yy) not in keep:yank(xx,zz,yy)
# Abandoned wash, spillway beams and the two ends of a split fence.
for z in range(163,215):
 x=round(113+4*sin(z/7)+.17*(z-164))
 for u in range(-4,5):
  a=x+u
  if ht[a,z]!=34 or g(a,z,35) not in ('air','dead_bush'):continue
  if abs(u)<3:
   dep=1+(abs(u)<2)+(abs(u)==0 and z%10<5)
   if z in (177,178,179,180):dep=0
   v(a,z,34-dep,35,None);p(a,z,34-dep,SP if not dep else pick(['gravel','packed_mud','coarse_dirt',RS]))
  elif weather.random()<.5:p(a,z,34,pick([SA,'coarse_dirt',T]))
for z in (177,180):
 f(109,122,z,z,34,LX)
 for x in (110,121):
  v(x,z,30,35,B);p(x,z,36,F)
for a,d,t,n in [(74,178,1,8),(122,167,1,13),(128,191,1,8),(59,153,-1,9),(135,166,1,8),(160,111,1,9)]:
 for j in range(n):
  x=a+j*t;z=d+j//4;h=int(ht[x,z])
  if j%4==0:v(x,z,h+1,h+2+(j%3==0),B)
  elif j%9 not in (5,6):empty(x,z,h+1,F)
# Roadside dead trees with actual broken branch junctions and hanging dry roots.
def snag(x,z,h,flip=1):
 y=int(ht[x,z])
 for k in range(1,h+1):
  a=x+flip*(k//5);p(a,z,k+y,dark)
  if k%5==0:p(a-flip,z,k+y,BX)
  if k<h//3:v(a,z+1,y+1,k+y,B)
 for i,(u,w,l) in enumerate([(-1,0,6),(1,-1,4),(0,1,4),(-1,1,3),(1,0,4)]):
  t=h//2+i*(h//9);x0=x+flip*(t//5);z0=z
  for j in range(l):
   a=x0+flip*u;c=z0+w*(j%2)
   p(a,z0,t+y,dark if j<3 else DB);p(a,c,t+y,dark if j<2 else DB)
   if j%2==0 or i==3:
    t+=1;p(a,c,t+y,dark if j<3 else DB)
   if j==2 and i in (0,2):v(a,c,t+y-3,t+y-2,'chain')
   if j==3:v(a,c,t+y+1,t+y+2,DB)
   x0,z0=a,c
 for dx,dz in [(1,0),(-1,0),(0,-1),(0,2)]:p(x+dx,z+dz,y+1,stair('dark_oak','north' if dz==2 else 'south'))
for x,z,h,flip in [(93,165,13,-1),(123,173,16,1),(76,181,9,1),(132,156,12,1),(156,104,11,1),(165,146,14,1),(55,90,10,-1),(86,213,12,1),(45,122,13,1),(182,117,18,1)]:
 snag(x,z,h,flip)
# Severed telegraph line, last two poles collapsed toward the dry wash.
for x,z,h in [(102,209,12),(102,195,11),(104,181,8),(115,167,9)]:
 v(x,z,35,34+h,B);f(x-3,x+3,z,z,33+h,LX)
 for a in (-2,0,2):p(x+a,z,34+h,WALL)
for z in range(195,209):
 for x in (100,104):
  h=45+round((z-195)/14-3*sin(pi*(z-195)/14))
  p(x,z,h,DB)
  if z>195 and h!=old:p(x,z,old,DB)
 old=h
for x in (102,106):v(x,181,39,41,'chain')
line(107,174,35,110,181,36,BZ)
for x,z in [(112,189),(102,183),(103,184),(101,174),(113,161),(100,164),(95,161)]:p(x,z,35,DO)
# Collapse one leaf of the gate. Frayed red cloth is repeated only along interrupted routes.
b(96,100,156,159,45,49,None);f(96,99,159,159,44,BX)
line(97,159,43,93,159,40,B);v(94,159,39,41,DB)
drape(97,160,43,[4,2,2,0,1,1]);drape(106,160,43,[1,4,3,6])
p(95,159,41,web);p(97,157,38,web)
yank(99,159,41)
f(100,102,160,160,44,DK)
p(100,159,43,'chain');v(106,159,38,43,'chain');p(106,159,37,'bell:attachment=ceiling,facing=south')
for x,z in [(96,159),(98,160),(96,161),(109,162),(108,161),(94,158)]:
 p(x,z,35,pick([BL,'dark_oak_slab',B]))
# Stalled second wagon, exposed ribs with part of the canvas trailing into the dirt.
wagon(129,178,int(ht[129,178]),True)
b(127,129,176,180,39,42,None)
for z in range(176,181):
 for x in (128,129):empty(x,z,37+(z%2),WT)
for i in range(6):
 x=126-i;z=181+i;p(x,z,35,pick(['barrel',SS,'hay_block','spruce_log:axis=z']))
# Fine dragged ruts in gravel, passing beneath the gate and veering to the service alley.
for z in range(133,184):
 x=round(101-3*cos((z-138)/13))
 for a in (x-1,x+2):
  if g(a,z,35)=='air' and g(a,z,34) in [SA,'dirt','packed_mud',RR,BL,'coarse_dirt'] and weather.random()<.77:
   p(a,z,34,pick(['mud','coarse_dirt','packed_mud']))
# The street side of the saloon lost its east corner. Leave the sign readable.
extinguish((78,107,106,132,35,48),{(81,128,38),(96,128,38),(86,128,44),(97,120,37),(83,118,36),(94,109,38),(85,110,37),(86,115,42),(87,114,42),(106,109,38)})
for x in range(97,109):
 for z in range(108,132):
  if ((x-105)**2+(z-123)**2)*.052<1.75+weather.random():
   for y in range(45,54 if z<125 else 48):
    if g(x,z,y)!='air':p(x,z,y,None if x%4!=0 else char)
for x in [99,103,107]:
 for z in range(115,131):
  h=46-max(0,z-123)//3
  if z<125 or x>103:p(x,z,h,pick([dark,char,BZ]))
for x,z in [(101,124),(102,121),(106,116),(106,122),(100,127),(104,129)]:
 y=46 if z<125 else 45
 p(x,z,y,dark);v(x,z,y-3,y-1,'chain')
for x in [78,79,80,101,102,103,104]:
 for z in [130,131]:
  for y in (38,39):
   if g(x,z,y) in [RT,WT] and (x%3 or z==131):p(x,z,y,None)
for x in range(79,105):
 if x in (79,80,83,101,102,103):p(x,129,41,None)
 if x not in (89,90,91,92,93,94) and x%4==3:p(x,131,38,None)
 if x in (81,86,96,101):
  for i in (x,x+1):
   if i in (81,86,101,102):v(i,125,36,38,None)
for x,z,y in [(80,126,38),(87,126,38),(97,125,37),(101,126,37),(102,126,36),(87,125,43),(81,125,43)]:
 p(x,z,y,dark+':axis=x' if x%2 else SP)
for x,z,y in [(99,127,39),(87,125,38),(102,125,38),(103,125,44),(108,123,43),(80,126,39),(84,126,44),(88,126,36),(96,125,43),(107,117,44)]:p(x,z,y,web)
drape(81,130,39,[1,3,2,1]);drape(98,130,39,[1,2,4,0,1])
# Splintered shutters and a figure cut out against light in the left window.
b(81,82,125,126,42,44,None)
b(80,83,123,123,41,44,'orange_stained_glass')
f(81,82,123,123,45,BX);f(81,82,124,124,45,BX)
hang(81,124,45,2)
p(82,125,41,'black_wool');p(82,125,42,'black_wool')
p(82,125,43,'skeleton_skull:rotation=0')
# Broken service window and partial blockage in the bar. A trail leads to the cellar.
for x,z in [(86,121),(86,120),(87,120),(88,120),(96,114),(92,116),(91,117),(91,120),(92,121)]:
 if g(x,z,35)=='red_carpet':p(x,z,35,None)
 if g(x,z,34)==SP:p(x,z,34,pick(['mangrove_planks',dark]))
for x,z in [(95,116),(94,116),(94,117),(96,118),(87,118),(83,120),(85,119)]:p(x,z,34,'mangrove_planks')
for x,z,y in [(88,118,35),(89,118,35),(86,117,35),(90,112,35),(86,111,37),(93,111,37),(93,114,41),(97,117,40),(99,121,42),(84,121,40),(83,111,37),(87,116,42)]:empty(x,z,y,web)
# Buckled inner balcony, bypass stays open down the lit eastern staircase.
for x in range(86,93):
 for z in [121,122]:
  h=40-min(3,max(0,3-abs(x-89)))*(z==121)
  if z==121:
   v(x,z,39,41,None);p(x,z,h,DK)
   if x%3:p(x,z,h+1,F)
v(87,116,38,41,'chain');p(87,116,37,'iron_bars')
for x,z in [(85,113),(94,113),(96,116)]:p(x,z,35,stair('dark_oak','west'))
p(94,113,36,'flower_pot')
p(90,111,36,DK);small_flame(90,111,37)
for x,z,h in [(83,116,36),(94,116,36),(96,119,36),(96,122,36)]:empty(x,z,h,'flower_pot')
# Break the side canopy and leave the footprint of an interrupted meal.
for x in range(121,129):
 for z in range(125,135):
  if (x-123)**2+(z-130)**2<12+weather.randrange(6):
   for y in range(43,47):p(x,z,y,None)
for z in (125,129,133):
 f(122,129,z,z,44,BX)
for x in range(129,139):
 for z in range(125,135):
  if (x-133)**2+(z-130)**2<13+weather.randrange(7):
   for y in range(44,51):p(x,z,y,char if x%4==0 and y==46 else None)
for z in (126,132):
 for x in range(126,140):p(x,z,45+min(x-126,140-x)//2,B)
for z in (125,130,135,140):
 drape(123,z-1,43,[4,2,1] if z==125 else [1,2,0],'red_wool',True)
for x,z,y in [(125,125,38),(125,130,38),(125,135,38),(125,140,38),(134,129,43)]:yank(x,z,y)
for z in (121,125,133,141):
 p(128,z,41,web);p(128,z,42,BZ)
# Standing telephone poles and cut cables caught on broken storefronts.
for x,z in [(108,134),(119,111)]:
 v(x,z,35,46,B);f(x-2,x+2,z,z,45,LX)
 for i in (-2,0,2):p(x+i,z,46,WALL)
 v(x-1,z,42,44,'chain')
v(110,134,39,44,'chain');p(110,134,38,IR)
for x,z,h in [(114,133,35),(114,134,35),(115,134,35),(112,125,35),(117,119,35)]:
 if g(x,z,h)=='air':p(x,z,h-1,'mangrove_planks')
v(126,176,35,38,None)
for x,z in [(94,116),(96,119),(96,122)]:p(x,z,36,None)
# Rusted water-tower outfall with a broken raised flume and settling tank.
for x in [161,163]:
 for z in range(138,151):
  p(x,z,36,LZ)
  if z%4==2:v(x,z,34,36,B)
  if z<146:p(x,z,37,shutter('spruce','west' if x==161 else 'east'))
v(162,146,35,37,None);v(162,147,35,37,None)
b(157,165,148,154,34,35,BL);b(158,164,149,153,35,35,'water')
for x,z in [(158,150),(164,152),(161,153)]:p(x,z,35,'mud')
for x,z in [(157,151),(161,148),(163,154)]:v(x,z,35,36,B)
# Rear wing of the inn. A partially detached laundry run with an intact service stair.
f(143,147,120,136,39,SP);f(147,147,120,136,40,DB)
for z in [120,127,135]:
 v(147,z,34,44,B);line(147,z,36,144,z,39,L)
 f(142,148,z,z,44,LX)
for x in range(143,149):
 for z in range(119,137):
  if (x-146)**2+(z-125)**2>4:p(x,z,46-(x-143)//2,CO if x%2 else DK)
b(142,143,122,123,40,42,None);b(142,143,134,135,40,42,None)
b(142,143,122,123,35,37,None);frontsteps(144,146,137,39,5,'spruce')
for z in (121,130,133):barrel(146,z,35)
for z in (123,133):hang(146,z,39,2)
strand(147,120,44,151,125,44,2,False)
for z in (120,131,135):drape(148,z,43,[2,3,2,0] if z==120 else [2,1,0],WT if z!=135 else 'red_wool',True)
# Barnyard lean-to and a battered wagon hoist on the warehouse's blind elevation.
for x,z in [(174,79),(178,79),(178,94),(174,94)]:v(x,z,34,44,B)
for x in (172,178):f(x,x,78,95,43,BZ)
for z in (79,83,89,94):f(170,179,z,z,44,LX)
for x in range(171,180):
 for z in range(78,96):
  if (x-178)**2+(z-91)**2>5:
   p(x,z,45-(x-171)//3,pick([SP,SP,DK,LZ]))
f(171,178,84,88,35,SP);frontsteps(173,176,89,35,1,'spruce')
for x,z in [(174,81),(176,80),(174,91),(172,93)]:crate(x,z,35,2,3)
for z in (79,94):brace(172,178,z,36,42)
v(175,83,39,43,'chain');p(175,83,38,'barrel');hang(174,89,44,3)
# Kitchen/service alley. Split shelves, coal, soot and a blocked window.
for z in [107,112,117,121]:
 v(78,z,35,39,L);p(78,z,40,BZ)
for z in range(106,122):
 f(77,78,z,z,40,SP if z%3 else DK)
 if 111<=z<=115:p(77,z,35,'barrel')
for z in (110,119):p(78,z,37,web)
for x in (80,84,87):p(x,98,35,'composter:level=3')
v(86,98,35,37,char);p(85,98,35,'cauldron')
for x,z in [(131,91),(137,91),(144,91)]:win(x,z,40,2,3,'north')
for x in [131,139,143]:p(x,90,40,IR)
# Replace the barricade-like uniformity at the street corner with the burnt outer staircase and loose hatch.
for z in range(127,136):
 if z in (130,131,132):continue
 p(122,z,40,DB);p(122,z,39,BZ)
for k in range(4):v(121,128+k,35,35+k,char if k==2 else B)
line(122,128,36,122,131,39,SP)
drape(118,126,43,[3,5,4,0,2],'red_wool')
f(117,123,126,126,44,BX);v(117,126,35,44,B)
p(117,126,36,L);p(117,126,38,IR)
v(117,124,40,43,'chain');p(117,124,44,LZ);p(117,125,44,LZ);p(117,124,39,'bell:attachment=ceiling,facing=south')
# Ice-cold interior window and hinged shutters. From the gate it reads as a narrow lit opening.
b(81,82,123,126,41,44,None);f(81,82,125,125,41,R)
b(81,82,125,125,42,44,GL)
b(91,92,123,123,41,44,None)
f(90,93,124,124,45,LX);f(90,93,125,125,45,LX)
p(91,124,44,'shroomlight')
p(92,125,41,'nether_brick_wall');p(92,125,42,'black_wool');p(92,125,43,'skeleton_skull:rotation=0')
# The chapel lost the west end of its roof. The aisle is kept clear through the fallen pews.
extinguish((60,72,66,87,42,53),{(64,68,45),(71,83,47),(61,73,47)})
for x in range(59,69):
 for z in range(68,81):
  if (x-63)**2/15+(z-75)**2/25<.76+weather.random()*.49:
   v(x,z,51,61,None)
for z in (69,73,77,81,85):
 for x in [61,71]:
  v(x,z,43,50,B);p(x,z,43,ST)
  di=1 if x==61 else -1
  if z not in (73,77) or x==71:
   for i in range(1,5):p(x+di*i,z,48+i,B)
for j in range(7):
 p(60+j,76,44+j,dark);p(60+j,76,45+j,B)
v(66,76,45,50,'chain');p(66,76,44,'bell:attachment=ceiling,facing=south')
f(65,67,76,76,51,LX);v(67,76,51,55,B)
for x,z in [(63,77),(64,77),(64,78),(63,79),(62,80),(62,75)]:
 v(x,z,42,pick([42,43,44]),pick([grit,BL,BZ,ST]));empty(x,z,44,web)
for x,z in [(67,82),(66,81),(65,78),(65,77),(65,76),(66,72),(67,74),(65,70)]:
 if g(x,z,42)=='red_carpet':p(x,z,42,None)
for x,z in [(64,82),(68,81),(67,79),(64,71),(68,71),(62,72),(65,68)]:
 p(x,z,42,ST);small_flame(x,z,43)
for x,z,h in [(62,74,45),(67,77,49),(63,81,45),(68,68,49),(70,68,46),(61,81,48),(68,84,42),(70,80,42)]:empty(x,z,h,web)
for z in (78,83):
 b(60,60,z,z,44,48,None);p(60,z,45,SP);p(60,z,48,web)
for x in (62,69):drape(x,69,49,[4,1],'red_wool')
v(67,67,49,50,'orange_stained_glass');p(66,67,50,dark)
for x in (63,69):v(x,66,46,49,'red_stained_glass')
# Worn and boarded exterior. Lightning damage breaks the cupola outline.
for x in (73,75,76):v(x,89,46,52,BR)
v(74,88,46,51,'red_stained_glass');v(74,89,46,50,IR)
b(70,72,85,89,63,69,None);line(71,86,62,68,86,59,B)
drape(72,89,60,[5,7,3],'red_wool')
for z in range(90,94):p(59,z,42 if z==90 else 41,'mossy_cobblestone')
v(73,89,55,60,B)
# Cut the high vault open above the deep chamber and keep just one complete aisle.
extinguish((94,123,7,25,7,19),{(94,11,11),(100,19,13),(104,24,8)})
b(99,121,7,21,12,23,None)
for x in range(99,122):
 for z in range(7,22):
  y=22+min(3,(x-99)//2,(121-x)//2)
  if 108<=x<=112 and 15<=z<=17:v(x,z,19,27,None)
  else:v(x,z,y,26,pick([DS,'deepslate_bricks','deepslate_bricks',crack]))
for z in (9,15,21):
 for x in (99,121):
  if x==121 and z!=9:continue
  d=1 if x==99 else -1
  for k in range(7):
   v(x+k*d,z,13+round(10*math.sqrt(k/7)),24,DS)
# Deep recessed carved face over the ruined arch. One socket is torn open into the seam above.
for x in range(101,120):
 for y in range(7,25):
  v(x,7,y,y,pick([black,DS,'polished_blackstone',crack]))
pattern=[
'      #######      ',
'    ###########    ',
'   #############   ',
'  ###############  ',
' ################# ',
' ################# ',
' ###...#####...### ',
' ##.....###.....## ',
' ##.....###.....## ',
'  ##...##.##...##  ',
'  ######...######  ',
'   #####...#####   ',
'      #######      ',
'     #.#.#.#.#     ',
'     #.......#     ',
'                   ']
bone=['tuff','smooth_basalt','andesite','andesite','andesite','calcite','polished_andesite']
for j,row in enumerate(pattern):
 for i,s in enumerate(row):
  x=101+i;y=24-j
  if s==' ':continue
  if y<=10 and x in [109,110,111]:continue
  if s=='#':
   mat=pick(bone) if j<11 else pick(['bone_block','calcite','andesite'])
   depth=(1 if j<2 else 2)+(j in (4,5,10))+(j>=12)
   b(x,x,7,7+depth,y,y,mat)
  else:
   v(x,7,y,y,'coal_block');b(x,x,8,10,y,y,None)
# Leave the original stair and the cache in its dark lower recess.
for x in (106,114):
 v(x,8,9,12,DS);p(x,10,10,crack)
b(108,112,8,11,10,10,None)
supply(110,8,10,[('enchanted_golden_apple',1),('diamond',5),('gold_ingot',8),('ender_pearl',3)])
p(110,7,10,'shroomlight')
p(110,8,11,None);p(110,8,12,None)
for x in (105,114):
 p(x,8,18,'deepslate_bricks');p(x,8,17,blue)
for x,z in [(109,12),(112,12)]:
 p(x,z,7,crack);small_flame(x,z,8)
# Buried eastern channel. Broken arch rib sweeps down into the floor, leaving a low route behind it.
for x in range(113,126):
 for z in range(9,24):
  r=math.hypot((x-120)*.77,z-17)
  if r>5 or 119<=x<=121 and z<=15:continue
  high=round(max(0,4.6-r+weather.uniform(-1.6,1.2)))
  if high:
   v(x,z,6,6+high,pick([grit,DS,crack,'tuff','sculk','basalt']));p(x,z,7+high,pick(['stone_brick_slab','polished_blackstone_brick_slab',None]))
for i in range(10):
 x,z,h=116+i//2,19-i//3,8+i
 b(x,x+1,z,z+1,h,h+1,pick([DS,black,crack]))
 if i in (1,5,9):b(x-1,x+2,z-1,z+2,h,h,crack)
for x,z,lo in [(114,19,10),(115,20,14),(118,14,15),(103,19,12),(107,16,14),(102,11,10)]:
 v(x,z,lo,24,'chain')
 if x in (114,103):p(x,z,lo-1,blue)
for x,z in [(116,16),(117,19),(118,19),(120,21),(114,22),(113,15),(113,14)]:
 p(x,z,6,'sculk')
for x,z in [(116,21),(119,17),(114,18),(115,17),(120,16),(121,17),(119,22),(117,16)]:
 h=next((u for u in range(14,5,-1) if V[x,z,u] and not g(x,z,u).endswith('_slab')),6)
 p(x,z,h,'sculk');p(x,z,h+1,web)
for x,z in [(104,18),(104,12),(106,19),(111,21),(113,21),(108,15)]:p(x,z,6,crack)
for x,z,y in [(105,22,12),(114,12,15),(107,14,20),(108,9,17),(103,21,10),(114,19,17),(117,17,11)]:empty(x,z,y,web)
# A line of light along the side route, placed under the broken lip of the water channel.
for x,z in [(106,11),(106,22),(114,11),(114,16),(114,22)]:p(x,z,5,DS)
for z in (13,18,21):p(105,z,6,'water');p(105,z,5,'sea_lantern')
# Lamp code runs out on the way down. Return uses the far side.
for x,z,y in [(102,93,22),(102,83,17),(111,68,17),(111,57,17),(100,24,13),(112,27,11)]:
 if 'lantern' in g(x,z,y):yank(x,z,y)
for z in (95,101,86):
 for x in (97,103):
  y=14+min(10,max(0,(z-83)//2));empty(x,z,y+3,web)
for x,z in [(108,46),(109,46),(111,49),(111,53),(110,87)]:empty(x,z,19,web)
# Two blocks of headroom over the stairs, and a passage behind the fallen rib.
b(109,111,8,10,11,12,None)
b(119,121,11,15,7,10,None)
f(119,121,11,15,6,DS)
b(115,120,11,12,7,9,None)
f(115,120,11,12,6,DS)
# Tie loose timber, chandelier and two roof remnants to the primary structure.
v(59,75,52,53,None)
v(67,112,42,43,'chain')
v(87,115,47,49,'chain');p(87,115,50,LX)
v(122,133,35,39,B)
p(94,113,35,DK)
# Recessed amber background. Three sides of the light well shield the sources.
p(91,124,44,None)
b(89,95,122,122,41,44,'smooth_sandstone')
for x in (89,95):b(x,x,123,125,41,44,dark)
for x in (90,94):p(x,123,44,'shroomlight');v(x,125,41,44,L)
p(92,125,41,'black_wool');p(92,125,42,'black_wool')
p(92,125,43,'wither_skeleton_skull:rotation=0')
p(92,125,44,None)
for x in (91,93):p(x,125,44,BX)
# A marker on the side exit starts unlit and burns after the cache is disturbed.
p(94,11,11,'candle:candles=3,lit=false')
# Fix asymmetric light grazing the high stone rim.
for x,z,y in [(105,12,18),(114,12,19)]:
 v(x,z,y+1,24,'chain');p(x,z,y,blue)
# Keep the backlight below the cornice so the head remains visible from street level.
v(92,125,41,43,None);v(92,127,41,42,'black_wool');p(92,127,43,'wither_skeleton_skull:rotation=0')
for x in (90,94):p(x,123,44,None);p(x,123,42,'shroomlight')
v(92,129,41,41,None);p(91,129,41,None)
# Cell corridor. The two remaining light sources fall through the grilles from opposite sides.
extinguish((124,144,88,110,25,30),{(132,89,28),(139,108,28),(127,108,28)})
for x,z,height,mat in [(128,98,27,blue),(138,92,26,hanging),(128,105,27,hanging)]:
 v(x,z,height+1,30,'chain');p(x,z,height,mat)
for x,z,height in [(131,96,28),(133,102,27),(135,95,27),(125,91,26),(130,101,28),(132,105,28),(129,107,27),(138,96,26),(131,89,27)]:empty(x,z,height,web)
for x,z,h in [(134,98,27),(130,103,26),(131,92,28),(136,98,26),(125,98,26),(134,103,27)]:v(x,z,h,30,'chain')
for x,z in [(137,96),(137,97),(135,96),(135,97),(134,97),(134,98),(133,98),(133,99),(132,99),(131,101),(130,101),(127,92),(127,93),(128,94),(129,95),(130,95)]:
 p(x,z,24,pick([R,'red_nether_bricks','cracked_stone_bricks']))
for x,z in [(134,97),(135,98),(133,99),(132,101),(132,103),(130,103),(132,104),(131,104),(130,106),(130,107)]:p(x,z,24,'red_nether_bricks')
for x,z in [(127,95),(128,95),(127,99),(128,99),(136,92)]:empty(x,z,25,'skeleton_skull:rotation=4')
for x,z in [(125,90),(136,99),(139,98)]:p(x,z,25,ST);small_flame(x,z,26,2)
for x,z in [(102,98),(102,103),(111,108)]:
 for y in range(18,30):
  if g(x,z,y)==hanging:yank(x,z,y)
v(102,98,24,25,'chain');p(102,98,23,blue)
b(91,93,124,124,41,44,'smooth_sandstone')
p(92,125,44,'smooth_sandstone')
for x in (90,94):p(x,123,42,None);p(x,125,43,'shroomlight');p(x,126,43,B)
# Compact the two skull sockets into one readable pair of lights.
for x,z,y in [(105,12,18),(114,12,19)]:v(x,z,y,24,None)
for x,z,y in [(105,12,18),(114,12,19)]:
 p(x,z,24,DS);v(x,z,y+1,23,'chain');p(x,z,y,'iron_bars')
# Match the existing exit candle along the dry crossings, well off the walking surface.
for q in ((104,23,9),(98,16,10),(96,13,9)):
 assert g(*q)=='air' and g(q[0],q[1],q[2]-1) in ('deepslate_bricks','tuff'),q
 p(*q,'candle:candles=3,lit=false')
# The brass frame carries a hanging light. Overhead chains keep light sources off the floor.
p(94,13,11,LX);p(95,13,11,LX)
v(94,13,9,10,'chain')
for x,z in [(100,17),(99,11)]:
 hi=next(h for h in range(11,26) if V[x,z,h])
 v(x,z,10,hi-1,'chain')
