"""An original stereo cue and foley guide. All sounds are synthesized."""
from cut import WORK,DURATION
import numpy as np
from scipy import signal
from scipy.io.wavfile import write
R=48000
N=R*DURATION
rng=np.random.default_rng(39)
T=np.pi*2
bus=np.zeros((N,2),np.float32)
air=np.zeros_like(bus)
def put(at,a,pan=0,source=bus):
    start=round(at*R)
    t=a[:min(len(a),N-start)]
    if not len(t):return
    source[start:start+len(t),0]+=t*np.sqrt(.5-.5*pan)
    source[start:start+len(t),1]+=t*np.sqrt(.5+.5*pan)
def hz(m):return 440*2**((m-69)/12)
def x(d):return np.arange(int(d*R))/R
def window(t,att=0.01,rel=0.09):
    return np.sin(np.minimum(1,t/att)*np.pi/2)**2*np.sin(np.minimum(1,(t[-1]-t)/rel)*np.pi/2)**2
def hiss(t,low,high):
    y=signal.sosfilt(signal.butter(2,[low,high],btype='bandpass',fs=R,output='sos'),rng.standard_normal(len(t)))
    return y/np.std(y)
def key(at,n,vol=.14,length=5.8,pan=None,echo=False):
    f=hz(n)
    t=x(length)
    if pan is None:pan=max(-.68,min(.68,(n-63)/35))
    out=np.zeros_like(t)
    for k,g in enumerate([1,.43,.24,.085,.057,.032,.018,.009],1):
        p=f*k*(1+.00007*k*k)*T*t
        decay=(.48+.071*k)*2**((n-64)/34)
        out+=g*(.58*np.sin(p)+.25*np.sin(p*.99923)+.17*np.sin(p*1.00066))*np.exp(-decay*(1+(k-1)*.25)*t)
    out+=.06*hiss(t,450,2100)*np.exp(-69*t)
    put(at,vol*out*window(t,.007,.65),pan)
    if echo: put(at+.41,vol*out*.2*window(t,.02,.7),-pan)
def pad(at,ch,d,v):
    t=x(d)
    for i,n in enumerate(ch):
        f=hz(n)
        p=f*T*t+.04*np.sin(4*T*t)
        a=(np.sin(p)+.5*np.sin(p*1.003)+.36*np.sin(p*1.996)+.11*np.sin(p*3.001))
        a*=.9+.08*np.sin(t*(i+1)*1.25)
        put(at,v*a*window(t,d*.35,d*.52),(-1)**i*(.18+i*.105))
def chord(at,ch,d,v=.9):
    pad(at,ch,d,.021*v)
    for k,n in enumerate(ch[:2]): key(at+.055*k,n,.073*v,d+.35)
def bells(at,base=1050,v=.04,l=1.6,p=.2):
    t=x(l)
    w=base*T*t
    put(at,v*window(t,.004,.22)*np.exp(-3.9*t)*(np.sin(w)+.5*np.sin(w*2.52)*np.exp(-t*3)+.19*np.sin(w*4.44)*np.exp(-7*t)),p,air)
def impact(at,f=160,v=.1,spread=.14,pan=0):
    t=x(spread)
    w=np.sin(T*f*t*(1+.85*np.exp(-35*t)))
    a=(w+.7*hiss(t,320,2900)*np.exp(-100*t)+.18*hiss(t,50,900))
    put(at,v*window(t,.001,spread*.3)*a*np.exp(-5*t/spread),pan,air)
def rustle(at,d,v,low=320,high=3500,pan=0):
    t=x(d)
    put(at,hiss(t,low,high)*v*window(t,d*.33,d*.61),pan,air)
# The first two notes are open. Only the return to the bench fills in the third.
for at,n,vel in [(1.48,66,.128),(2.14,73,.088),(5.16,61,.111),(8.64,57,.114),(9.42,61,.09),(10.22,68,.055),
(14.25,66,.14),(15,73,.105),(16.64,76,.084),(17.36,73,.071),(19.44,69,.09),(22.58,64,.079),(24,68,.084),(26.53,64,.065),(27.5,61,.066),
(29,57,.081),(31.64,64,.064),(32.42,66,.051),(34,61,.061),(38.2,68,.063),(42.75,85,.045),(45.22,78,.053)]:key(at,n,vel,5.2,echo=at>=42)
for a,ch,d,v in [(3.84,[42,49,61],7.8,.7),(13.8,[38,45,57,64],6,.9),(19,[42,49,61],5.4,.85),(23.32,[40,47,59,68],6.1,.8),(28.2,[38,45,61],5.6,.74),(32.93,[37,44,56],6.83,.72),(42.45,[30,49,56],7.4,.62),(48.25,[38,45,61],6.8,.7),(53.6,[37,44,56,64],6,.88)]:chord(a,ch,d,v)
for i in range(25):
    at=45.5+13.2*(1-(1-i/25)**1.37)
    key(at,[66,73,68,61][i%4],.045+.015*np.sin(i*1.14),2.6,.32*np.sin(i*.65),True)
for at in [59.,61.,63.]:
    impact(at+.02,82,.178,.38)
    key(at,42,.08,1.9)
for a,ch,d,v in [(64.8,[38,45,61,64],5,.94),(68.8,[42,49,57],5.1,.72),(73,[40,47,56],6.65,.55),(85.14,[38,45,61,66],5.1,.86),(89,[45,52,61],5,.67),(93,[40,47,59],4.6,.5),(100,[38,45,57,64],6,.48),(105,[42,49,57],7.2,.5)]:chord(a,ch,d,v)
for a,n in [(65.6,66),(66.37,73),(69.88,61),(73.75,57),(76.5,59),(85.65,66),(86.55,73),(88.16,76),(89.1,73),(92.23,69),(95.1,64),(100.4,69),(104.02,73),(106.1,64),(109.4,68),(111.27,69)]: key(a,n,.078,4.4)
for a,ch,d,v in [(112,[38,45,61,64],7.2,.46),(118.4,[45,52,61],5.6,.53),(123,[40,47,59],5.6,.5),(127.75,[38,45,57],5.1,.5),(131.2,[45,52,61,66],7.8,.92),(137.9,[38,45,57,64],4.6,1.13),(141,[40,47,59,64],4.4,1.05),(144.3,[42,49,61,69],4.6,1.08),(147.8,[38,45,61],4.2,.63),(151,[40,47,59],3.7,.67),(154.04,[45,52,61,64],5.32,.81),(158.03,[38,45,61,66],6.53,1.0)]:chord(a,ch,d,v)
for a,n in [(113.2,61),(119.6,64),(124.3,59),(129.8,64),(131.8,66),(132.5,73),(133.33,76),(134.7,73),(136.75,69),(138,66),(138.7,73),(139.5,76),(140.24,78),(141.1,76),(141.8,71),(142.66,68),(143.43,64),(144.5,69),(145.27,73),(146.11,76),(146.86,81),(148,78),(149.1,76),(151.22,68),(153.6,64),(155.9,61),(158.35,66),(159.11,73),(160.63,69),(162.38,76)]:
    key(a,n,.11 if a>=131 else .046,5.3,echo=a>142)
for i in range(12):
    key(138+i*.795,[57,61,64,69,59,64,68,71,61,66,69,73][i],.055,3,-.24)
# Reflections and the location track
for k in range(2):
    irt=x(2.5)
    ir=rng.standard_normal(len(irt))*np.exp(-3.1*irt)
    ir=signal.sosfilt(signal.butter(2,[140,4500],fs=R,btype='bandpass',output='sos'),ir)
    ir[:1200]=0
    ir/=np.linalg.norm(ir)
    e=signal.oaconvolve(bus[:,k],ir)[:N]
    bus[:,k]+=.225*e
    for a,d,v in [(0,13,.006),(14,26,.004),(41,19,.003),(64,17,.005),(85,15,.003),(100,38,.003),(138,28,.006)]:
        t=x(d)
        sw=1+.1*np.sin(t*.8+k)+.14*np.sin(t*1.72)
        put(a,v*(hiss(t,65,620)+.31*hiss(t,1300,6200))*window(t,.6,1.1)*sw,2*k-1,air)
    for a,d in [(18.5,21.5),(70,10.6),(85,15.2),(105,32)]:
        t=x(d)
        put(a,.0036*hiss(t,800,4000)*window(t,1.5,2.4),2*k-1,air)
        for u in rng.uniform(.25,d-.25,int(d*9)):
            r=x(.024)
            put(a+u,rng.uniform(.005,.02)*np.sin(r*rng.uniform(2000,11000)*(1+8*r))*window(r,.0007,.009)*np.exp(-195*r),2*k-1,air)
for a in [.14,.59,158.19,158.29]:
    impact(a,283,.115,.145,.2 if a in [.14,158.19] else -.25)
    rustle(a,.25,.012,950,4100)
for a,lvl in [(5.33,.047),(70.1,.032),(145.1,.037)]:
    bells(a,1678,lvl,2.2,-.53)
    bells(a+.118,2190,lvl*.57,1.5,-.4)
for a,count in [(9.05,5),(140.1,2)]:
    for j in range(count):
        bells(a+.155*j,1128,.046,.122)
        bells(a+.155*j+.05,1301,.038,.102)
    impact(a+.155*count,118,.085,.2)
for a in [40,103]:
    impact(a,204,.14,.08)
    impact(a+.034,390,.05,.06)
for a in [32.93,59,61,63,99.93,103.75,112.3,135.36]:
    impact(a,154,.058,.17)
    if a==135.36:rustle(a,.46,.017)
for a in [10.03,85.65,86.55]:
    t=x(.146)
    put(a,window(t,.03,.046)*.055*(np.sin(2*np.pi*131*t)+.18*hiss(t,90,440)),.19,air)
for t in (86.57,105.06):
    impact(t,335,.105,.165)
    bells(t+.04,915,.031,.75)
    bells(t+.11,1344,.017,.56)
for t in [10.08,10.17,10.22,70.54,104.67,114.57,124.06,126.55,128.15]:
    impact(t,282,.059,.11)
for t in [97.52,97.68,97.8,98.05,98.16,98.35,98.43,98.81,99.03,99.15]:
    impact(t,301,.033,.059)
rustle(61.57,.82,.016,100,900)
rustle(110.65,2.9,.016,360,2400)
rustle(115,.98,.009,1200,6500)
rustle(123,.29,.014,260,1840)
for k in range(72):
    impact(131.25+rng.uniform(0,1.5),rng.uniform(170,510),rng.uniform(.005,.022),.07,rng.uniform(-.72,.72))
for a,d,l in [(13.89,2,.014),(23.16,4.0,.008),(43.32,2.22,.013),(53.54,1.2,.012),(64.87,2.15,.016),(100.01,1.3,.01),(104.25,1.1,.009),(107.4,3.8,.013),(123.51,1.8,.008),(137.25,1.71,.017),(144.3,2.67,.019)]:
    rustle(a,d,l,100 if d>1.5 else 540,1200 if a!=64.87 else 3900)
bells(102.28,659,.038);bells(107.55,987,.022)
rustle(114.1,.37,.025,90,1300);impact(119.4,260,.071,.18); bells(127.34,577,.038)
rustle(141.39,.51,.034,1600,4500)
for a in [143.1,143.63]+[144.5+i/3 for i in range(11)]:
    p=(a-146.1)*.34
    impact(a,101,.15 if a<144 else .09,.24,max(-.74,p))
    rustle(a,.22,.021,420,4600,max(-.74,p))
for a in [138.38,139.63,151.25,159.55,161.14]:
    for k in range(2):
        t=x(.17)
        put(a+k*.2,np.sin(T*(1845+128*k+103*np.sin(t*25))*t)*window(t,.05,.11)*.006,.41,air)
def save(file,track):
    write(str(WORK/file),R,(np.clip(track,-.98,.98)*32767).astype(np.int16))
bus[-R*3:]*=np.linspace(1.,0.,R*3)[:,None]
air[-R*3:]*=np.linspace(1.,0.,R*3)[:,None]
save('score.wav',bus)
save('sound.wav',air)
mix=(bus+air)
save('mix.wav',np.tanh(mix*1.95))

