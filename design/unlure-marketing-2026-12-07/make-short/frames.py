import json, math, sys
from multiprocessing import Pool
from PIL import Image, ImageDraw, ImageFont, ImageFilter, ImageChops
W,H,FPS=1080,1920,30
R='/Users/x/Desktop/GitHub/AdultContentBlocker/android/app/src/main/res/'
_fc={}
def F(n,s):
    if (n,s) not in _fc: _fc[(n,s)]=ImageFont.truetype(R+'font/'+n,s)
    return _fc[(n,s)]
D=lambda s:F('unrot_display_bold.ttf',s); S=lambda s:F('unrot_sans_medium.ttf',s)
J=json.load(open('t.json')); T=J['T']; total=J['total']
INK=(236,240,234); GOLD=(222,178,96); DIM=(150,164,156)
jar=Image.open(R+'drawable-nodpi/unrot_glass_tree.webp').convert('RGBA')
jar=jar.resize((760,int(760*jar.height/jar.width)),Image.LANCZOS)
_m=Image.new('L',jar.size,0); ImageDraw.Draw(_m).ellipse([70,50,jar.width-70,jar.height-50],fill=255); _m=_m.filter(ImageFilter.GaussianBlur(70))
jar.putalpha(ImageChops.multiply(jar.getchannel('A'),_m))
def bg(t,warm):
    s=Image.new('RGB',(135,240),(10,15,13)); d=ImageDraw.Draw(s)
    for k,(col,r) in enumerate([((30,74,56),70),((70,56,24),55),((22,52,60),60)]):
        x=67+50*math.sin(t*0.11*(k+1)+k*2.1)+18*math.sin(t*0.07+k); y=120+85*math.sin(t*0.09*(k+1.3)+k*1.3)
        d.ellipse([x-r,y-r,x+r,y+r],fill=tuple(int(v*(1+warm*(1.2 if k==1 else 0))) for v in col))
    return s.filter(ImageFilter.GaussianBlur(26)).resize((W,H),Image.BILINEAR)
def ease(x): x=max(0,min(1,x)); return 1-(1-x)**3
def ap(t,t0,dur=.3): return ease((t-t0)/dur)
def gone(t,t1,dur=.25): return 1-ease((t-t1)/dur)
def text(d,s,y,font,col,a,dy=0):
    if a<=0.01: return
    yy=y+dy
    for ln in s.split('\n'):
        w=d.textlength(ln,font=font); d.text(((W-w)/2,yy),ln,font=font,fill=col+(int(255*a),)); yy+=font.size*1.18
def wy(x): return 1180-360*math.exp(-((x-540)/190)**2)
def frame(i):
    t=i/FPS
    im=bg(t,ap(t,T[10][0],.6)).convert('RGBA'); L=Image.new('RGBA',(W,H),(0,0,0,0)); d=ImageDraw.Draw(L)
    if t<T[3][0]-.15:
        out=gone(t,T[3][0]-.4); p=0.75+0.25*math.sin(t*2.2); a=ap(t,T[2][0])*out
        if a>0.01:
            g=Image.new('RGBA',(120,170),(0,0,0,0)); ImageDraw.Draw(g).rounded_rectangle([30,30,90,140],10,fill=(190,210,255,int(110*p*a)))
            L.alpha_composite(g.filter(ImageFilter.GaussianBlur(12)).resize((600,850),Image.BILINEAR),(240,905))
            d.rounded_rectangle([420,1070,660,1590],40,fill=(16,20,24,int(255*a)),outline=(120,140,170,int(255*a)),width=4)
            d.rounded_rectangle([436,1090,644,1570],28,fill=(170,195,245,int(120*p*a)))
        for k,s in enumerate(['1 am.','Alone.','Phone in hand.']):
            text(d,s,300+k*190,D(140),INK,ap(t,T[k][0])*out,int(30*(1-ap(t,T[k][0]))))
    elif t<T[6][0]-.15:
        out=gone(t,T[6][0]-.4)
        if t<T[4][0]-.1: text(d,'The urge feels\nlike an order.',330,D(118),INK,ap(t,T[3][0])*gone(t,T[4][0]-.35))
        else:
            text(d,"It isn't.",300,D(118),DIM,ap(t,T[4][0])*out); text(d,"It's a wave.",450,D(138),GOLD,ap(t,T[4][0]+.7)*out)
        p=ease((t-T[4][0]-.5)/1.6)
        if p>0:
            pts=[(x,wy(x)) for x in range(110,110+int(860*p),6)]
            if len(pts)>1: d.line(pts,fill=INK+(int(255*out),),width=10,joint='curve')
            q=(t-T[5][0])/(T[5][1]-T[5][0])
            if q>=0:
                x=150+780*min(1,q); y=wy(x)
                d.ellipse([x-46,y-46,x+46,y+46],fill=GOLD+(int(90*out),)); d.ellipse([x-24,y-24,x+24,y+24],fill=GOLD+(int(255*out),))
            for s,xx,yy,t0 in [('rises',210,1240,T[5][0]),('peaks',540,700,T[5][0]+.95),('falls',870,1240,T[5][0]+2.0)]:
                a=ap(t,t0)*out
                if a>0.01:
                    f=S(58); w=d.textlength(s,font=f); d.text((xx-w/2,yy),s,font=f,fill=DIM+(int(255*a),))
    elif t<T[10][0]-.15:
        out=gone(t,T[10][0]-.4); text(d,'Three moves.',250,D(128),INK,ap(t,T[6][0])*out); y=560
        for n,s,t0 in [('1','Stand up.',T[7][0]),('2','Phone face down,\nin another room.',T[8][0]),('3','Breathe out,\nlonger than in. ×10',T[9][0])]:
            a=ap(t,t0)*out
            if a>0.01:
                dx=int(40*(1-ap(t,t0))); d.ellipse([110+dx,y,210+dx,y+100],outline=GOLD+(int(255*a),),width=5)
                f=D(60); w=d.textlength(n,font=f); d.text((160+dx-w/2,y+12),n,font=f,fill=GOLD+(int(255*a),))
                d.multiline_text((250+dx,y+2),s,font=D(76),fill=INK+(int(255*a),),spacing=14)
            y+=150+(110 if '\n' in s else 0)
        a=ap(t,T[9][0]+.3)*out
        if a>0.01:
            r=90+70*(0.5-0.5*math.cos((t-T[9][0])*1.5)); d.ellipse([540-r,1560-r,540+r,1560+r],fill=GOLD+(int(60*a),),outline=GOLD+(int(220*a),),width=5)
    elif t<T[11][0]-.2:
        text(d,'You never had\nto obey it.',720,D(140),GOLD,ap(t,T[10][0],.5)*gone(t,T[11][0]-.45),int(24*(1-ap(t,T[10][0],.6))))
    else:
        a=ap(t,T[11][0],.6); j=jar.copy(); j.putalpha(j.getchannel('A').point(lambda v:int(v*a)))
        L.alpha_composite(j,((W-j.width)//2,330+int(30*(1-a)))); y0=330+j.height
        text(d,'Unlure',y0+30,D(150),INK,a); text(d,"Blocks it when you can't.",y0+230,S(62),DIM,ap(t,T[11][0]+.5)); text(d,'Free.',y0+330,D(96),GOLD,ap(t,T[11][0]+1.9))
    im.alpha_composite(L); im.convert('RGB').save(f'f/{i:05d}.jpg',quality=90); return i
if __name__=='__main__':
    n=int(total*FPS)
    with Pool(6) as p:
        for k in p.imap_unordered(frame,range(n),chunksize=20): pass
    print('frames',n)
