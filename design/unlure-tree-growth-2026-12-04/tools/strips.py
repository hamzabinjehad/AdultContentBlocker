# strips.py: renders "the day in five jars" for each kind into b/strip_<kind>.webp, using the owner's
# exact jar (b/jarO_base + b/jarO_dome) and the plants in b/ (p_*.webp + p.json).
from PIL import Image, ImageChops, ImageDraw, ImageFilter
import json
P=json.load(open('b/p.json'))
base=Image.open('b/jarO_base.webp').convert('RGBA'); dome=Image.open('b/jarO_dome.webp').convert('RGBA')
dome.putalpha(dome.split()[3].point(lambda v:int(v*.6)))
W=1024; ROOT=.665; PLANT=1.0; MAXW=.40
def warm(im):
    r,g,b,a=im.split()                       # the jar's light is golden: warm the plant a little, lift it a touch
    r=r.point(lambda v:min(255,int(v*1.06+4))); g=g.point(lambda v:min(255,int(v*1.0+2))); b=b.point(lambda v:int(v*.86))
    return Image.merge('RGBA',(r,g,b,a))
def jar(name,grow=1.0):
    w,h,pw,cx,yc=P[name]; k=min(PLANT,MAXW*W/w)*grow
    pl=warm(Image.open(f'b/p_{name}.webp').convert('RGBA')).resize((max(1,int(w*k)),max(1,int(h*k))),Image.LANCZOS)
    c=base.copy()
    sh=Image.new('L',(W,W),0); sw=max(60,w*k*.42)       # soft shadow where it meets the moss
    ImageDraw.Draw(sh).ellipse((W/2-sw,ROOT*W-sw*.22,W/2+sw,ROOT*W+sw*.30),fill=120)
    sh=sh.filter(ImageFilter.GaussianBlur(14)); c.paste((10,7,3,255),(0,0),sh)
    c.alpha_composite(pl,(int(W/2-cx*k),int(ROOT*W-yc*k)))
    c.alpha_composite(dome); return c.convert('RGB').crop((202,70,822,876))
if __name__=='__main__':
    for kind in ['oak','pine','olive','cherry','maple','lemon','willow']:
        tiles=[jar(f'{kind}_{s}') for s in ['seed','sprout','seedling','sapling','tree']]
        st=Image.new('RGB',(5*360,468))
        for i,t in enumerate(tiles): st.paste(t.resize((360,468),Image.LANCZOS),(i*360,0))
        st.save(f'b/strip_{kind}.webp',quality=88,method=4)
    x=[jar('x_'+n) for n in ['soil','dry','wilted','stump','winter','great']]
    st=Image.new('RGB',(6*360,468))
    for i,t in enumerate(x): st.paste(t.resize((360,468),Image.LANCZOS),(i*360,0))
    st.save('b/strip_x.webp',quality=88,method=4)
    print('ok')
