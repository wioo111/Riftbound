"""Predeclared genuine in-world command-assisted native art frames. Never a survival traversal."""
import ctypes as c,json,math,re,time
from pathlib import Path
from cold_readback import palette,read_chunk
VIEWS={
'saloon-front':((96.5,35.,151.5),(91.,44.,125.)),
'saloon-bar':((95.5,35.,120.5),(89.,38.,110.)),
'upper-gallery':((111.5,41.,109.5),(133.,40.,105.)),
'bank-approach':((92.5,37.,92.5),(91.5,38.5,86.5)),
'bank-door':((92.5,37.,86.5),(91.5,38.,86.5))}
AIR={'minecraft:air','minecraft:cave_air','minecraft:void_air'}
def itinerary(donor,world):
    ox,oy,oz=donor['origin'];rot=donor['rotation']
    def point(a,b,c):
        x,z={'NONE':(a,c),'CLOCKWISE_90':(224.-c,a),'CLOCKWISE_180':(224.-a,224.-c),'COUNTERCLOCKWISE_90':(c,224.-a)}[rot];return x+ox,b+oy,z+oz
    out=[]
    for name,(pos,look)in VIEWS.items():
        x,y,z=point(*pos);tx,ty,tz=point(*look);cx,cy,cz=map(math.floor,(x,y,z));chunk=read_chunk(world/'region',cx//16,cz//16);assert chunk['Status']=='minecraft:full'
        sec={i['Y']:i.get('block_states') for i in chunk['sections']}
        def sample(h):
            t=sec.get(h//16);return palette(t,(h%16)*256+(cz%16)*16+cx%16,4)['Name']if t else'minecraft:air'
        ground,feet,head=[sample(cy+i) for i in(-1,0,1)]
        assert ground not in AIR|{'minecraft:lava','minecraft:water'}and head in AIR
        if name=='bank-door':assert feet=='minecraft:stone_pressure_plate'and ground=='minecraft:stone_bricks'
        else:assert feet in AIR
        yaw=math.degrees(math.atan2(-(tx-x),tz-z));pitch=-math.degrees(math.atan2(ty-(y+1.62),math.hypot(tx-x,tz-z)))
        cmd='tp RiftstrataQA %.3f %.3f %.3f %.2f %.2f'%(x,y,z,yaw,pitch)
        out.append(dict(view=name,feet=[x,y,z],lookAt=[tx,ty,tz],states=[ground,feet,head],yaw=yaw,pitch=pitch,command=cmd))
    return out
def enter(check,record):
    command=record['command'];assert re.fullmatch(r'tp RiftstrataQA -?\d+\.\d{3} -?\d+\.\d{3} -?\d+\.\d{3} -?\d+\.\d{2} -?\d+\.\d{2}',command)and record['view'] in VIEWS
    X=c.CDLL('libX11.so.6');T=c.CDLL('libXtst.so.6');P=c.c_void_p
    X.XOpenDisplay.argtypes=[c.c_char_p];X.XOpenDisplay.restype=P;d=X.XOpenDisplay(check.display.encode());assert d
    try:
        X.XStringToKeysym.argtypes=[c.c_char_p];X.XStringToKeysym.restype=c.c_ulong
        X.XKeysymToKeycode.argtypes=[P,c.c_ulong];X.XKeysymToKeycode.restype=c.c_uint
        X.XFlush.argtypes=[P];T.XTestFakeKeyEvent.argtypes=[P,c.c_uint,c.c_int,c.c_ulong]
        def ev(sym,state):
            code=X.XKeysymToKeycode(d,X.XStringToKeysym(sym.encode()));assert 1<=code<=255 and T.XTestFakeKeyEvent(d,code,state,0);X.XFlush(d)
        def press(sym):
            ev(sym,1);time.sleep(.014);ev(sym,0);time.sleep(.012)
        press('slash');time.sleep(.3)
        for ch in command:
            if ch.isupper():ev('Shift_L',1)
            press({' ':'space','.':'period','-':'minus'}.get(ch,ch.lower()))
            if ch.isupper():ev('Shift_L',0)
        press('Return')
    finally:X.XCloseDisplay.argtypes=[P];X.XCloseDisplay(d)
    with (check.out/'manual-test-inputs.jsonl').open('a')as f:f.write(json.dumps(dict(action='command-assisted-staged-camera',**record))+'\n')
