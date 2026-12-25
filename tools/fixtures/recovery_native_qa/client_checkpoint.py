"""Bounded controls for a single local QA Minecraft window. A real frame must precede each action."""
import ctypes as c,hashlib,json,re,subprocess,time
from pathlib import Path
class Checkpoint:
    def __init__(self,out,display,env,capture):
        self.out=out;self.display=display;self.env=env;self.capture=capture;self.req=out/'gui-requests';self.req.mkdir();self.n=0;self.last=0.;self.record=None;self.processed=set();self.seq=0;self.confirmedExperimental=False
    def step(self,now):
        if now-self.last>=18 and self.n<64:
            self.n+=1;self.record=self.capture('progress-%03d.png'%self.n);self.last=now
            (self.out/'latest-frame.json').write_text(json.dumps(self.record,indent=2)+'\n')
            # Pixel-identical real screenshot reviewed on the private native Forge client.
            # This click only enters the synthetic world. Unknown prompts require manual visual review.
            if not self.confirmedExperimental and self.record['sha256']=='45b3d9b20eff547605d8fb46df34455849bc6d07050048202473338d2e271709':
                self.confirmedExperimental=True
                (self.req/'known-experimental.json').write_text(json.dumps(dict(frameSHA=self.record['sha256'],frame=self.record['name'],x=320,y=346,action='click')))
        for f in sorted(self.req.glob('*.json')):
            if f.name in self.processed:continue
            self.processed.add(f.name);v=json.loads(f.read_bytes());assert not f.is_symlink()and self.record and v['frameSHA']==self.record['sha256'] and v['frame']==self.record['name'],'only current observed frame accepted'
            tree=subprocess.check_output(['xwininfo','-root','-tree'],env=self.env,text=True)
            assert re.search(r'0x[0-9a-f]+ "Minecraft[^"]*".*?: \("Minecraft" "Minecraft"\)',tree,re.I)or re.search(r'0x[0-9a-f]+ "Minecraft[^"]*"[^\n]*\d+x\d+',tree,re.I),'no local game window'
            assert set(v)=={'frameSHA','frame','x','y','action'} and v['action']in ('click','hover') and type(v['x'])is int and type(v['y'])is int and 0<=v['x']<960 and 0<=v['y']<540
            self.click(v['x'],v['y'],v['action']=='click');self.seq+=1
            with (self.out/'manual-test-inputs.jsonl').open('a')as w:w.write(json.dumps(v)+'\n')
            self.last=now-14
    def click(self,x,y,button=True):
        P=c.c_void_p;X=c.CDLL('libX11.so.6');T=c.CDLL('libXtst.so.6');X.XOpenDisplay.argtypes=[c.c_char_p];X.XOpenDisplay.restype=P;d=X.XOpenDisplay(self.display.encode());assert d
        try:
            T.XTestFakeMotionEvent.argtypes=[P,c.c_int,c.c_int,c.c_int,c.c_ulong];T.XTestFakeButtonEvent.argtypes=[P,c.c_uint,c.c_int,c.c_ulong];X.XFlush.argtypes=[P];assert T.XTestFakeMotionEvent(d,0,x,y,0);X.XFlush(d);time.sleep(.15)
            for state in ((1,0)if button else ()):assert T.XTestFakeButtonEvent(d,1,state,0);X.XFlush(d);time.sleep(.10)
        finally:X.XCloseDisplay.argtypes=[P];X.XCloseDisplay(d)

    def look(self,dx):
        # Genuine relative mouse input on the isolated cloud X display after an actual client join.
        # Never mutate live player NBT, inject a camera, change a block, or open a second client.
        assert dx==600
        P=c.c_void_p;X=c.CDLL('libX11.so.6');T=c.CDLL('libXtst.so.6');X.XOpenDisplay.argtypes=[c.c_char_p];X.XOpenDisplay.restype=P;d=X.XOpenDisplay(self.display.encode());assert d
        try:
            T.XTestFakeRelativeMotionEvent.argtypes=[P,c.c_int,c.c_int,c.c_ulong];X.XFlush.argtypes=[P]
            for i in range(10):
                assert T.XTestFakeRelativeMotionEvent(d,60,0,0);X.XFlush(d);time.sleep(.07)
        finally:X.XCloseDisplay.argtypes=[P];X.XCloseDisplay(d)
        with (self.out/'manual-test-inputs.jsonl').open('a')as w:w.write(json.dumps(dict(action='relative-look',dx=dx,staged=True))+'\n')

    def journal(self):
        # Standard L key only in this private, joined test client. No command/chat, network, or external window.
        P=c.c_void_p;X=c.CDLL('libX11.so.6');T=c.CDLL('libXtst.so.6');X.XOpenDisplay.argtypes=[c.c_char_p];X.XOpenDisplay.restype=P;d=X.XOpenDisplay(self.display.encode());assert d
        try:
            X.XStringToKeysym.argtypes=[c.c_char_p];X.XStringToKeysym.restype=c.c_ulong;X.XKeysymToKeycode.argtypes=[P,c.c_ulong];X.XKeysymToKeycode.restype=c.c_uint
            key=X.XKeysymToKeycode(d,X.XStringToKeysym(b'l'));assert 1<=key<=255
            T.XTestFakeKeyEvent.argtypes=[P,c.c_uint,c.c_int,c.c_ulong];X.XFlush.argtypes=[P]
            for state in (1,0):assert T.XTestFakeKeyEvent(d,key,state,0);X.XFlush(d);time.sleep(.11)
        finally:X.XCloseDisplay.argtypes=[P];X.XCloseDisplay(d)
        with (self.out/'manual-test-inputs.jsonl').open('a')as w:w.write(json.dumps(dict(action='standard-bound-key',key='L',staged=True))+'\n')
