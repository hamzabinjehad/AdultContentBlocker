# The trailer's bed: a low minor pad for the problem, warm chords once the fix starts, a soft bell at the end.
import math, wave, struct, array
R=44100; END=33.5; FIX=13.4; T_LOCK=20.8; T_TREE=23.6; N=int(R*END)
buf=array.array('d',[0.0])*N
hz=lambda m: 440*2**((m-69)/12)
def tri(p): 
    x=(p/(2*math.pi))%1.0; return 4*abs(x-0.5)-1
def note(f,at,dur,vol,kind='sine'):
    a=int(at*R); n=int(dur*R); att=min(1.2,dur*0.35); 
    w=2*math.pi*f/R
    for i in range(n):
        j=a+i
        if j>=N: break
        t=i/R
        env = t/att if t<att else (1.0 if t<dur*0.7 else max(0.0,(dur-t)/(dur*0.3)))
        s = math.sin(w*i) if kind=='sine' else tri(w*i)
        buf[j]+=s*vol*env
cues=[]
for at,ch in [(0,[45,52,57]),(3.4,[44,51,56]),(6.8,[43,50,55]),(10.2,[41,48,53])]:
    for m in ch: cues.append((at,hz(m),3.9,.05,'tri')); 
    cues.append((at,hz(ch[0]-12),3.9,.05,'sine'))
for at,ch in [(FIX,[48,55,60,64]),(FIX+4.0,[53,57,60,65]),(FIX+8.0,[55,59,62,67]),(FIX+12.0,[45,52,57,64]),(FIX+15.5,[48,52,55,60,64])]:
    dur=4.4 if at<FIX+15 else 4.6
    for m in ch: cues.append((at,hz(m),dur,.042,'sine')); cues.append((at,hz(m)*1.004,dur,.02,'tri'))
    cues.append((at,hz(ch[0]-12),dur,.045,'sine'))
for at,m in [(29.5,84),(30.1,79),(30.7,88),(31.5,91)]: cues.append((at,hz(m),2.6,.045,'sine'))
for c in cues: note(*c[:4],kind=c[4])
# the turn: a soft low swell under the gold sweep
a=int((FIX-0.15)*R)
for i in range(int(1.6*R)):
    t=i/R; env=math.sin(min(1,t/1.6)*math.pi)**2
    if a+i<N: buf[a+i]+=math.sin(2*math.pi*(55+18*t)*t)*0.11*env
# ---- sound effects (cut 5) ----
import random
random.seed(7)
def add(at, fn, dur):
    a=int(at*R)
    for i in range(int(dur*R)):
        j=a+i
        if 0<=j<N: buf[j]+=fn(i/R)
def tick(at, vol=.05):  # a dry click: short noise burst through a fast decay
    add(at, lambda t: (random.random()*2-1)*vol*math.exp(-t*260), .04)
def thud(at, f=58, vol=.32, dec=9):  # a low body hit with a falling pitch
    add(at, lambda t: math.sin(2*math.pi*(f*(1+1.4*math.exp(-t*30)))*t)*vol*math.exp(-t*dec), .7)
def bell(at, f, vol=.05, dec=2.2):
    add(at, lambda t: (math.sin(2*math.pi*f*t)+.4*math.sin(2*math.pi*f*2.76*t)*math.exp(-t*4))*vol*math.exp(-t*dec), 2.0)
def whoosh(at, dur, vol=.06):
    st=[0.0]
    def fn(t):
        st[0]+= .08*((random.random()*2-1)-st[0])
        return st[0]*vol*8*math.sin(math.pi*t/dur)**2
    add(at, fn, dur)
# the hook: the clock ticks over and every thumb flick clicks
for i in range(9): tick(.9+i*.1, .035)
t=0.0
while t<2.7:
    flick=.62-min(.3,t*.07); tick(t+.05,.028); t+=flick
# the shield lands
whoosh(2.55,.35,.05); thud(2.88,52,.42,6); bell(2.9,hz(81),.03,1.4)
# some nights: a slow heartbeat
for i in range(4): thud(4.6+i*.78,48,.2,14); thud(4.6+i*.78+.2,44,.13,16)
# the turn
whoosh(FIX-.5,.9,.05)
# the lock is pressed three times and holds
for tp in (1.0,1.45,1.9): thud(T_LOCK+tp,90,.22,18); tick(T_LOCK+tp,.06)
bell(T_LOCK+2.05,hz(76),.035,2.5)
# the tree grows: a rising chime per stage
for i,m in enumerate([72,74,76,79,84]): bell(T_TREE+.45+i*.55,hz(m),.04,2.4)
# gentle one-pole low-pass, then fades and normalise
y=0.0; k=0.18
for i in range(N):
    y+=k*(buf[i]-y); buf[i]=y
peak=max(abs(v) for v in buf) or 1
out=wave.open('audio.wav','wb'); out.setnchannels(2); out.setsampwidth(2); out.setframerate(R)
fr=bytearray()
for i in range(N):
    t=i/R; fade=min(1,t/0.4,(END-t)/0.9)
    v=int(max(-1,min(1,buf[i]/peak*0.62*max(0,fade)))*32767)
    fr+=struct.pack('<hh',v,v)
out.writeframes(bytes(fr)); out.close(); print('audio ok',N/R)
