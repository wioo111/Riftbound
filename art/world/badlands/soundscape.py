"""Original non-musical effects. Mono sources in the resource pack.
For the offline camera, equal-power positioning, short room tails and step sounds
are derived from source and listener coordinates. No sampled game audio.
"""
import numpy as np, json, subprocess as sp
from scipy.signal import butter,sosfilt,fftconvolve
from scipy.io.wavfile import write
from pathlib import Path
from atmosphere import CUES
R=44100
rng=np.random.default_rng(4418)
def times(sec):return np.arange(round(sec*R))/R
def norm(v):return v/(np.max(abs(v))+1e-10)
def noise(t,lo,hi):
 n=sosfilt(butter(3,[lo,hi],fs=R,btype='bandpass',output='sos'),rng.normal(size=len(t)))
 return n/np.std(n)
def strikes(dur,bands,taps,rumble,decay=.1):
 t=times(dur);out=t*0
 for dt,gain,f in taps:
  st=round(dt*R);u=t[:len(t)-st]
  a=noise(u,*rumble)*np.exp(-u/decay)*.56+noise(u,1500,6100)*np.exp(-u/.016)*.28
  for hz,vol,ring in bands:
   a+=vol*np.sin(np.pi*2*hz*f*u)*np.exp(-u/ring)
  out[st:]+=a*gain*(1-np.exp(-u/.0017))
 return norm(out)*np.clip((dur-t)/.05,0,1)
def air(sec):
 t=times(sec);a=(noise(t,48,155)*.74+noise(t,180,560)*.36+noise(t,600,1170)*.10)
 env=np.interp(t,np.arange(0,sec+.8,.72),rng.uniform(.17,.95,len(np.arange(0,sec+.8,.72))))
 return norm(a*env)
def make():
 bank={}
 bank['latch']=strikes(1.27,[(71,1,.18),(113,.69,.14),(231,.45,.08),(1012,.14,.13)],[(0,.22,1.3),(.079,1,1),(.153,.32,.89),(.267,.16,1.09)],(70,1400),.035)
 bank['step']=strikes(.55,[(99,.9,.074),(173,.54,.08),(324,.41,.048)],[(0,.94,1),(.091,.48,.69)],(100,530),.043)
 bank['chain']=strikes(1.72,[(401,.24,.24),(821,.5,.23),(1432,.43,.26),(2264,.32,.17),(3643,.22,.11)],[(.023,.5,.86),(.104,.86,1.04),(.19,.42,.87),(.246,.65,.94),(.47,.38,.87),(.74,.26,1.01)],(1100,6600),.025)
 bank['bell']=strikes(5.1,[(96,1.0,1.17),(196,.44,.76),(207,.48,1.03),(318,.46,1.21),(477,.34,.84),(599,.77,.81),(602.5,.48,.87),(994,.19,.23),(1666,.21,.18)],[(0,1,1),(.36,.12,.998)],(93,1090),.039)
 bank['stone']=strikes(2.74,[(67,.58,.23),(105,.47,.11),(354,.29,.068)],[(0,.62,.78),(.211,1,.85),(.237,.45,.93)]+[(rng.uniform(.26,1.69),rng.uniform(.13,.45),rng.uniform(.8,3.8)) for _ in range(27)],(170,2200),.047)
 t=times(2.74);bank['stone']=norm(bank['stone']+.23*noise(t,33,95)*np.exp(-((t-.6)/.57)**2)*np.clip(t/.13,0,1))
 t=times(.94);bank['drip']=norm((np.sin(2*np.pi*(596*t+471*t*t))+.37*np.sin(2*np.pi*(1181*t+670*t*t))+.66*noise(t,340,2600)*np.exp(-t/.009))*np.exp(-t/.078)*(1-np.exp(-t/.0013)))
 t=times(1.83);speed=143+58*np.sin(2.5*t)+19*np.sin(8*t)+np.interp(t,np.arange(0,2,.056),rng.uniform(-14,14,len(np.arange(0,2,.056))))
 ph=np.cumsum(speed*2*np.pi/R);a=np.sin(ph)+np.sin(ph*2.07)*.5+np.sin(ph*4.34)*.26+.38*noise(t,170,1880)
 bank['creak']=norm(a*(.34+.66*np.sin(19*t+np.sin(t*34))**2)*np.interp(t,[0,.07,.29,.41,.62,.88,1,1.3,1.46,1.82],[0,.21,.47,.07,.8,.33,.09,.36,.1,0]))
 t=times(5.8);bank['wind']=air(5.8)*np.sin(t*np.pi/5.8)**1.65
 return bank
def resource(bank):
 top=Path('devresources');path=top/'assets'/'badlands_test';(path/'sounds').mkdir(exist_ok=True,parents=True)
 (top/'pack.mcmeta').write_text(json.dumps({'pack':{'pack_format':15,'description':'Local badlands positional sound effects'}}))
 data={}
 for n,v in bank.items():
  data[n]={'sounds':[{'name':'badlands_test:'+n,'stream':False,'attenuation_distance':16}]}
  sp.run(['ffmpeg','-v','error','-y','-f','f32le','-ar',str(R),'-ac','1','-i','-','-codec:a','libvorbis','-q:a','6',str(path/'sounds'/(n+'.ogg'))],input=(v*.81).astype('<f4').tobytes(),check=True)
 (path/'sounds.json').write_text(json.dumps(data,indent=2))
def mix(bank):
 ev=json.loads(Path('timeline.json').read_text());hits=ev['hits'];labels=ev['labels']
 coords=np.loadtxt('motioncams',usecols=range(1,7));dur=len(coords)/24;buf=np.zeros((round(R*dur),2))
 start=[0]+[i for i in range(1,len(labels)) if labels[i]!=labels[i-1] and labels[i]!='saloon']+[len(labels)]
 levels=dict(latch=.76,chain=.41,creak=.37,step=.51,stone=.52,bell=.30,drip=.28,wind=.36)
 notes=[]
 for lo,hi in zip(start,start[1:]):
  label=labels[lo];a=round(lo*R/24);b=round(hi*R/24);c=buf[a:b];n=len(c)
  outside=label in ['road','gate','rail'];room=label in ['chapel','hall']
  t=np.arange(n)/R
  # Low moving bed with a wide stereo image and no melodic material.
  for ch in (0,1):
   c[:,ch]+=air((b-a)/R)*(.062 if outside else .025)+noise(t,42,99)*.004
  def put(i,v,level,pan):
   pos=round((i-lo)/24*R)
   if not 0<=pos<n:return
   count=min(n-pos,len(v));lr=np.sqrt([.5-.46*pan,.5+.46*pan])
   c[pos:pos+count]+=np.outer(v[:count]*level,lr)
  for k,frame in hits.items():
   for offset,name,x,z,y in CUES[k]:
    idx=frame+round(offset*24/20)
    if not lo<=idx<hi or not lo<=frame<hi:continue
    p=coords[idx,:3];d=coords[idx,3:]-p;rel=np.array([x,z,y])+.5-p
    distance=np.linalg.norm(rel)
    pan=np.dot([-d[1],d[0]],rel[:2])/max(np.linalg.norm(d[:2])*np.linalg.norm(rel[:2]),.0001)
    atten=1/(1+.034*distance)
    put(idx,bank[name],levels[name]*atten,pan)
    notes.append([round(idx/24,3),k,name,round(float(pan),2),round(float(distance),2)])
  # Footfalls follow travelled distance and stop during holds.
  dist=np.cumsum(np.linalg.norm(np.diff(coords[lo:hi,:3],axis=0),axis=1))
  for j,num in enumerate(np.arange(.58,dist[-1],1.93)):
   i=lo+np.searchsorted(dist,num)
   rock=label in ('cells','hall','mine','road')
   v=bank['step'];v=np.interp(np.arange(len(v))*rng.uniform(.89,1.21),np.arange(len(v)),v,right=0)
   if rock:v=.72*v+.25*bank['stone'][:len(v)]
   put(i,v,rng.uniform(.063,.10),.18*(-1)**j)
  dry=c.copy()
  for ch in (0,1):
   length=(2.4 if room else .89 if not outside else .52)
   s=times(length);ir=noise(s,96,3200)*np.exp(-s*6/length)*np.clip((s-.021)/.032,0,1)
   ir*= (.39 if room else .21 if not outside else .10)/np.linalg.norm(ir)
   for dt,lv in [(.052,.22),(.113,.11),(.187,.063)]:
    ir[round((dt+.009*ch)*R)]+=lv*(.5 if outside else 1)
   c[:,ch]+=fftconvolve(.72*dry[:,ch]+.28*dry[:,1-ch],ir)[:n]
  c*=np.minimum(np.clip(t/.06,0,1),np.clip((n/R-t)/.17,0,1))[:,None]
 buf=np.tanh(buf*2.25);buf=norm(buf)*.875
 write('listen.wav',R,np.int16(buf*32767))
 Path('spatial.json').write_text(json.dumps(notes,indent=1))
 print('seconds',dur,'spot cues',len(notes),'rms',20*np.log10(np.std(buf,axis=0)),'peak',np.max(abs(buf)))
if __name__=='__main__':
 bank=make();resource(bank);mix(bank)
