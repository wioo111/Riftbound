#!/usr/bin/env python3
"""Independent model of declared exterior approach, all four rotations/adverse grade cases.
Native collision, stair/ladder controls, outside water and terrain support remain runtime tests."""
from pathlib import Path
from collections import OrderedDict
R=Path(__file__).resolve().parents[1]
J=R/'src/main/java/dev/riftstrata/world/badlands/BadlandsAdaptiveApproach.java'
s=J.read_text()
for symbol in ('z=224;z<=227','x=78;x>=endX','Math.abs(delta)<=10','lo+1;y<=hi+2','Direction.WEST','endGrade,240','255:239'):
    assert symbol in s,symbol
def geometry(end,mode,x):
    rows={};floors=OrderedDict();nodes=[]
    def put(a,y,z,m,base=False):rows[a,y,z]=(m,base)
    def tread(a,y,z,m='floor'):
        floors[a,y,z]=None;put(a,y,z,m,True)
        for k in range(1,4):put(a,y+k,z,'air')
    def lane(a,y,z,m='floor'):
        for d in (-1,0,1):tread(a+d,y,z,m)
    last=254 if mode==3 else 238;exit=last+1
    for z in range(224,228):lane(78,34,z);nodes.append((78,35,z,'walk'))
    for a in range(78,x-1,-1):
        for d in (-1,0,1):tread(a,34,227+d)
        if a<78:nodes.append((a,35,227,'walk'))
    d=end-34;sgn=(d>0)-(d<0)
    if abs(d)<=10:
        prev=34
        for z in range(228,exit+1):
            y=34+sgn*min(abs(d),max(0,z-228))
            lane(x,y,z,'floor'if y==prev else 'stairs_south'if d>0 else 'stairs_north')
            nodes.append((x,y+1,z,'walk'));prev=y
    else:
        lane(x,34,228);lane(x,34,229);nodes.extend(((x,35,228,'walk'),(x,35,229,'walk')))
        lo,hi=sorted((34,end));lane(x,lo,230)
        for y in range(lo+1,hi+3):
            put(x+1,y,230,'floor');put(x-1,y,230,'floor');put(x,y,230,'ladder')
        for y in range(35,end+1+sgn,sgn):nodes.append((x,y,230,'ladder'))
        for z in range(231,exit+1):lane(x,end,z);nodes.append((x,end+1,z,'walk'))
    for a,y,z in list(floors):
        for u,v in ((1,0),(-1,0),(0,1),(0,-1)):
            q=a+u,y,z+v
            if not (64<=q[0]<=79 and 224<=q[2]<=exit):continue
            if any((q[0],y+v0,q[2])in floors for v0 in (-1,0,1)):continue
            if any((q[0],y+v0,q[2])in rows for v0 in (0,1,2)):continue
            put(*q,'floor',True);put(q[0],y+1,q[2],'fence')
    if mode in (3,4):
        for d in (-1,0,1):put(x+d,end+1,exit,'gate'if d==0 else 'fence')
    return rows,nodes,exit
def rotate(x,z,k):return ((x,z),(223-z,x),(223-x,223-z),(z,223-x))[k]
if __name__=="__main__":
    # Every end lane and all stair grades + adverse steep low/high/range edges.
    cases=0
    for end in [*range(24,45),-300,-160,-96,-16,0,8,20,48,64,128,256,300]:
     for mode in range(1,5):
      for x in range(66,78):
        rows,nodes,exit=geometry(end,mode,x)
        assert nodes[0]==(78,35,224,'walk') and nodes[-1]==(x,end+1,exit,'walk')
        for k,(a,y,z,kind) in enumerate(nodes):
            if kind=='ladder':
                assert rows[a,y,z][0]=='ladder' and rows[a+1,y,z][0]=='floor'
            else:
                assert rows[a,y-1,z][0]in ('floor','stairs_south','stairs_north')
                assert rows.get((a,y,z),('air',))[0]in ('air','gate')
                assert rows.get((a,y+1,z),('air',))[0]=='air'
            if k:
                u,h,v,previous=nodes[k-1]; assert abs(a-u)+abs(z-v)<=1
                if kind!='ladder' and previous!='ladder':assert abs(y-h)<=1
                if kind=='ladder'and previous=='ladder':assert abs(y-h)==1
        for (a,y,z),(m,foundation) in rows.items():
            assert 64<=a<=79 and 224<=z<=exit
            if m=='fence'and not (mode in (3,4) and z==exit and y==end+1):
                assert rows[a,y-1,z][0]=='floor' and rows[a,y-1,z][1]
            if foundation:assert m in ('floor','stairs_south','stairs_north')
        for rotation in range(4):
            if mode==3 and rotation not in (0,3) or mode==4 and rotation not in (1,2):continue
            for a,y,z in rows:
                wx,wz=rotate(a,z,rotation);assert -8<=(wx-112)//16<=8 and -8<=(wz-112)//16<=8
            cases+=1
    print('APPROACH_STATIC',cases,'rotation/grade/lane combinations; exact seam, supported guard/ladder geometry and owned +/-8; native motion/outside water not executed')
