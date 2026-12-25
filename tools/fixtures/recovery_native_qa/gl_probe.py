"""Private Linux X11/GLX offscreen smoke. No Minecraft, Java, real user display or game evidence."""
from pathlib import Path
from ctypes import CDLL,c_void_p as P,c_int as I,c_ulong as L,c_uint as U,c_char_p as S,POINTER,byref
import json,os,socket,struct,subprocess,tempfile,time
from restore_toolchain import WORK,digest
def fn(lib,name,res,*args):
    f=getattr(lib,name);f.restype=res;f.argtypes=args;return f
def main():
    x=WORK/'native-graphics/xserver/usr/bin/Xvfb';out=Path(tempfile.mkdtemp(dir=WORK/'native-graphics',prefix='gl-loopback-'));n=189;display=f'127.0.0.1:{n}'
    with socket.socket()as test:test.bind(('127.0.0.1',6000+n))
    assert not Path(f'/tmp/.X{n}-lock').exists()
    auth=out/'private-xauth';auth.touch(mode=0o600);key=os.urandom(16);chunk=lambda v:struct.pack('>H',len(v))+v
    auth.write_bytes(b''.join(struct.pack('>H',fam)+chunk(addr)+chunk(str(n).encode())+chunk(b'MIT-MAGIC-COOKIE-1')+chunk(key) for fam,addr in ((0,socket.inet_aton('127.0.0.1')),(256,socket.gethostname().encode()))))
    guard=out/'loopback-only.so';subprocess.run(['cc','-O2','-fPIC','-shared','-Wall','-Werror',str(Path(__file__).with_name('display_loopback_only.c')),'-o',str(guard)],check=True)
    env={**os.environ,'DISPLAY':display,'XAUTHORITY':str(auth),'LIBGL_ALWAYS_SOFTWARE':'1','LP_NUM_THREADS':'1'}
    os.environ.update({k:env[k]for k in ('DISPLAY','XAUTHORITY','LIBGL_ALWAYS_SOFTWARE','LP_NUM_THREADS')})
    with (out/'xvfb.log').open('xb')as stream:
        server=subprocess.Popen([str(x),f':{n}','-nolisten','local','-nolisten','unix','-listen','tcp','-auth',str(auth),'-screen','0','960x540x24','+extension','GLX','-noreset'],stdout=stream,stderr=stream,env={**env,'LD_PRELOAD':str(guard)})
        try:
            for _ in range(80):
                p=subprocess.run(['xdpyinfo'],capture_output=True,env=env)
                if p.returncode==0:break
                if server.poll() is not None:raise RuntimeError('own private Xvfb exited before ready')
                time.sleep(.1)
            listen=subprocess.check_output(['ss','-H','-ltn',f'sport = :{6000+n}'],text=True).splitlines();assert listen and all(any(v in row for v in ('127.0.0.1:', '[::1]:')) for row in listen),listen
            unauthorized=subprocess.run(['xdpyinfo'],env={**env,'XAUTHORITY':str(out/'nonexistent')},capture_output=True);assert unauthorized.returncode!=0,'display accepted unauthenticated client'
            assert p.returncode==0 and b'GLX' in p.stdout;(out/'xdpyinfo.txt').write_bytes(p.stdout)
            X=CDLL('libX11.so.6');G=CDLL('libGL.so.1');d=fn(X,'XOpenDisplay',P,S)(display.encode());assert d
            screen=fn(X,'XDefaultScreen',I,P)(d);arr=lambda *v:(I*len(v))(*v);n=I()
            cfg=fn(G,'glXChooseFBConfig',POINTER(P),P,I,POINTER(I),POINTER(I))(d,screen,arr(0x8010,4,0x8011,1,8,8,9,8,10,8,0),byref(n));assert n.value
            pb=fn(G,'glXCreatePbuffer',L,P,P,POINTER(I))(d,cfg[0],arr(0x8041,16,0x8040,16,0));assert pb
            ctx=fn(G,'glXCreateNewContext',P,P,P,I,P,I)(d,cfg[0],0x8014,None,1);assert ctx
            assert fn(G,'glXMakeContextCurrent',I,P,L,L,P)(d,pb,pb,ctx)
            gl=fn(G,'glGetString',S,U);rec={k:gl(v).decode() for k,v in dict(vendor=0x1f00,renderer=0x1f01,version=0x1f02,glsl=0x8b8c).items()}
            rec.update(dict(unauthenticatedDenied=True,loopbackOnlyListeners=listen,xvfbSHA=digest(x),screen='960x540x24',tested='real GLX context on private cloud software pbuffer; Minecraft not started'))
            (out/'graphics-receipt.json').write_text(json.dumps(rec,indent=2)+'\n');print(json.dumps(rec))
            fn(G,'glXMakeContextCurrent',I,P,L,L,P)(d,0,0,None);fn(G,'glXDestroyContext',None,P,P)(d,ctx);fn(G,'glXDestroyPbuffer',None,P,L)(d,pb);fn(X,'XCloseDisplay',I,P)(d)
        finally:
            server.terminate()
            try:server.wait(timeout=6)
            except subprocess.TimeoutExpired:server.kill();server.wait()
            auth.unlink(missing_ok=True)
if __name__=='__main__':main()
