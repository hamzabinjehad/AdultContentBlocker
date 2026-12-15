import math, os, shutil, json
from PIL import Image, ImageDraw
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
REPO='/Users/x/Desktop/GitHub/AdultContentBlocker'
D=REPO+'/design/unlure-logo-2026-12-08'
RIV='/private/tmp/claude-501/s/986474084599/scratchpad/rivals'
names={'forest':'out_v2/h1_eye_forest','onyx':'out_v2/h2_eye_onyx','green-leaf':'out_v2/h3_eye_greenleaf','cream':'out_v2/h7_eye_cream','shield-forest':'out/t1_rays_forest','shield-onyx':'out/t5_rays_dark_onyx','shield-green-onyx':'out/t2_rays_onyx','v1-shield':'out_v3/x1_shield_forest','v2-shield':'out_v5/s1_shield2_forest','phone-forest':'out_v3/x2_phone_forest','phone-green-leaf':'out_v3/x2b_phone_greenleaf','gem-hook':'out_v4/o6_hook_pearl','gem-shield':'out_v4/o3_shield_pearl','gem-seed':'out_v4/o5_seed_pearl','serif-u':'out_v1/c1_letter_gold','v1-forest':'out_v1/a4s_hook_satin_green'}
for old in ('ivory','onyx-mirror'):
    for fn in (f'{D}/icons/unlure-icon-{old}-1024.png',f'{D}/img/{old}.webp'):
        if os.path.exists(fn): os.remove(fn)
for k,v in names.items():
    im=Image.open(f'{v}.png').convert('RGB')
    if not k.startswith(('v1-','v2-')): im.save(f'{D}/icons/unlure-icon-{k}-1024.png')
    im.resize((640,640),Image.LANCZOS).save(f'{D}/img/{k}.webp',quality=92)
# cut-out mark (satin), cropped
cut=Image.open('out_v2/h2_eye_onyx_cut.png').convert('RGBA'); bb=cut.getbbox(); pad=12
cut=cut.crop((bb[0]-pad,bb[1]-pad,bb[2]+pad,bb[3]+pad)); cut.save(f'{D}/icons/unlure-mark-gold-cutout.png')
cut.resize((cut.width*420//cut.height,420),Image.LANCZOS).save(f'{D}/img/mark.webp',quality=94)
scut=Image.open('out/t2_rays_onyx_cut.png').convert('RGBA'); sb=scut.getbbox(); scut=scut.crop((sb[0]-12,sb[1]-12,sb[2]+12,sb[3]+12)); scut.save(f'{D}/icons/unlure-shield-cutout.png')
scut.resize((scut.width*420//scut.height,420),Image.LANCZOS).save(f'{D}/img/shield-mark.webp',quality=94)
# flat glyph
def prof(t): return (t**0.82)*((1-t)**1.0)
pm=max(prof(i/400) for i in range(401))
def leaf(bx,by,L,W,rot,side):
    pts=[]
    for i in range(0,61):
        t=i/60; w=prof(t)/pm*W*side; x,y=w,-t*L
        pts.append((bx+x*math.cos(rot)-y*math.sin(rot), by+x*math.sin(rot)+y*math.cos(rot)))
    return pts
def poly(p): return 'M'+' L'.join(f'{x:.2f} {y:.2f}' for x,y in p)+'Z'
S=40.0; OX,OY=40.0,60.0
def P(x,y): return (OX+x*S, OY-y*S)
Rr,top,rgt,r0,r1=0.4,0.74,0.2,0.17,0.075
cl=[(-Rr,top-(top)*i/40) for i in range(41)]+[(Rr*math.cos(math.pi+math.pi*i/60),Rr*math.sin(math.pi+math.pi*i/60)) for i in range(1,61)]+[(Rr,rgt*i/10) for i in range(1,11)]
ln=[0]
for i in range(1,len(cl)): ln.append(ln[-1]+math.dist(cl[i],cl[i-1]))
def rad(u):
    if u<0.42: return r0
    t=(u-0.42)/0.58; t=t*t*(3-2*t); return r0+(r1-r0)*t
Lp=[];Rp=[]
for i,(x,y) in enumerate(cl):
    j0=max(0,i-1); j1=min(len(cl)-1,i+1); dx=cl[j1][0]-cl[j0][0]; dy=cl[j1][1]-cl[j0][1]; n=math.hypot(dx,dy); nx,ny=-dy/n,dx/n; r=rad(ln[i]/ln[-1])
    Lp.append(P(x+nx*r,y+ny*r)); Rp.append(P(x-nx*r,y-ny*r))
capc=P(-Rr,top); cap=[(capc[0]+r0*S*math.cos(a),capc[1]-r0*S*math.sin(a)) for a in [math.pi*i/24 for i in range(25)]]
hook='M'+' L'.join(f'{x:.2f} {y:.2f}' for x,y in (Rp+Lp[::-1]+cap[::-1]))+'Z'
ec=P(-Rr,top+0.165+0.07)
eye=f'<circle cx="{ec[0]:.2f}" cy="{ec[1]:.2f}" r="{0.165*S:.2f}" fill="none" stroke="FG" stroke-width="{0.132*S:.2f}"/>'
bx,by=P(Rr,rgt-0.07); L,W,rot=1.1*S,0.3*S,0.34
right=leaf(bx,by,L,W,rot,1); left=leaf(bx,by,L,W,rot,-1)
whole=poly(right+left[::-1])
VB='1.5 1.5 92 92'
def flat(fg,bg=None,two=True):
    s=f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{VB}"><title>Unlure</title>'
    if bg: s+=f'<rect x="1.5" y="1.5" width="92" height="92" fill="{bg}"/>'
    s+=f'<defs><mask id="m" maskUnits="userSpaceOnUse" x="0" y="0" width="100" height="100"><rect x="0" y="0" width="100" height="100" fill="#fff"/><path d="{whole}" fill="#000" stroke="#000" stroke-width="4" stroke-linejoin="round"/></mask></defs>'
    s+=f'<g mask="url(#m)"><path d="{hook}" fill="{fg}"/>{eye.replace("FG",fg)}</g>'
    if two: s+=f'<path d="{poly(left+[(bx,by)])}" fill="{fg}"/><path d="{poly(right+[(bx,by)])}" fill="{fg}" opacity="0.62"/>'
    else: s+=f'<path d="{whole}" fill="{fg}"/>'
    return s+'</svg>'
flats={'gold':flat('#e3b55a'),'ink':flat('#16130e',two=False),'cream':flat('#f4ecdb',two=False),'gold-on-onyx':flat('#e3b55a','#12100c'),'gold-on-forest':flat('#e8bd63','#0a4030'),'ink-on-cream':flat('#16130e','#f4ecdb',two=False)}
for k,v in flats.items(): open(f'{D}/icons/unlure-flat-{k}.svg','w').write(v)
# wordmark outline
f=TTFont(REPO+'/website-unlure/public/fonts/display-semibold.ttf'); gs=f.getGlyphSet(); cm=f.getBestCmap(); hm=f['hmtx']
x=0; d=''
for ch in 'unlure':
    gn=cm[ord(ch)]; pen=SVGPathPen(gs); gs[gn].draw(TransformPen(pen,(1,0,0,-1,x,0))); d+=pen.getCommands(); x+=hm[gn][0]-18
word={'d':d,'w':x,'top':-1500,'h':1560}
def shp(k,q=60.0,ox=50.0,oy=45.0):
    X,T,Pk=0.53*k,0.5*k,0.6*k
    f=lambda x,y:f'{ox+x*q:.2f} {oy-y*q:.2f}'
    return (f'M{f(0,Pk)} C{f(0.18*k,Pk-0.02*k)} {f(0.36*k,T+0.04*k)} {f(X,T-0.03*k)} L{f(X,0.04*k)} '
            f'C{f(X,-0.36*k)} {f(0.26*k,-0.6*k)} {f(0,-0.76*k)} C{f(-0.26*k,-0.6*k)} {f(-X,-0.36*k)} {f(-X,0.04*k)} '
            f'L{f(-X,T-0.03*k)} C{f(-0.36*k,T+0.04*k)} {f(-0.18*k,Pk-0.02*k)} {f(0,Pk)}Z')
sbx,sby=50-0.15*60,45+0.38*60
sr=leaf(sbx,sby,0.9*60,0.32*60,0.36,1); sl=leaf(sbx,sby,0.9*60,0.32*60,0.36,-1)
tipx,tipy=sr[-1]
def sflat(fg,bg=None,panel=None):
    o='<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100"><title>Unlure</title>'
    if bg: o+=f'<rect width="100" height="100" fill="{bg}"/>'
    if panel: o+=f'<path d="{shp(0.9)}" fill="{panel}"/>'
    o+=f'<path fill-rule="evenodd" d="{shp(1.1)} {shp(0.84)}" fill="{fg}"/>'
    o+=f'<defs><mask id="m" maskUnits="userSpaceOnUse" x="0" y="0" width="100" height="100"><rect width="100" height="100" fill="#fff"/><path d="M{sbx:.2f} {sby:.2f} L{tipx:.2f} {tipy:.2f}" stroke="#000" stroke-width="2.4" stroke-linecap="round"/></mask></defs>'
    o+=f'<path d="{poly(sr+sl[::-1])}" fill="{fg}" mask="url(#m)"/><path d="M{sbx-5:.2f} {sby+7:.2f} Q{sbx-1.5:.2f} {sby+4:.2f} {sbx:.2f} {sby-1:.2f}" stroke="{fg}" stroke-width="3" stroke-linecap="round" fill="none"/>'
    return o+'</svg>'
sflats={'gold-on-forest':sflat('#e8bd63','#0a4030','#0b6b47'),'gold-on-onyx':sflat('#e3b55a','#12100c'),'ink-on-cream':sflat('#16130e','#f4ecdb'),'gold':sflat('#e3b55a'),'ink':sflat('#16130e')}
for k,v in sflats.items(): open(f'{D}/icons/unlure-shield-flat-{k}.svg','w').write(v)
json.dump({'flats':flats,'sflats':sflats,'word':word},open('board_data.json','w'))
# home screens
order=['01','02','04','05','06','07','10','11','18','19','20','21','03','09','16','24']
def sq(im,s):
    im=im.convert('RGB').resize((s*4,s*4),Image.LANCZOS); m=Image.new('L',(s*4,s*4),0)
    ImageDraw.Draw(m).rounded_rectangle((0,0,s*4-1,s*4-1),int(s*4*0.225),fill=255); im.putalpha(m); return im.resize((s,s),Image.LANCZOS)
def screen(ours,wall,out):
    W,H=780,1180; g=Image.linear_gradient('L').resize((W,H))
    im=Image.composite(Image.new('RGB',(W,H),wall[1]),Image.new('RGB',(W,H),wall[0]),g)
    s=128; gap=(W-4*s)//5; slots=[Image.open(f'{RIV}/{n}.png') for n in order]; slots.insert(5,Image.open(ours))
    for i,ic in enumerate(slots[:20]):
        t=sq(ic,s); im.paste(t,(gap+(i%4)*(s+gap),110+(i//4)*(s+76)),t)
    im.save(out,quality=90)
screen('out_v2/h1_eye_forest.png',((34,46,70),(118,92,108)),f'{D}/img/home-forest.webp')
screen('out_v2/h2_eye_onyx.png',((34,46,70),(118,92,108)),f'{D}/img/home-onyx.webp')
screen('out_v2/h1_eye_forest.png',((238,234,228),(208,212,222)),f'{D}/img/home-forest-light.webp')
screen('out/t1_rays_forest.png',((34,46,70),(118,92,108)),f'{D}/img/home-shield.webp')
screen('out_v3/x2_phone_forest.png',((34,46,70),(118,92,108)),f'{D}/img/home-phone.webp')
screen('out_v4/o6_hook_pearl.png',((34,46,70),(118,92,108)),f'{D}/img/home-gem-hook.webp')
screen('out_v4/o3_shield_pearl.png',((34,46,70),(118,92,108)),f'{D}/img/home-gem-shield.webp')
# rivals strip
ids=[l.strip().split('|') for l in open(RIV+'/names.txt')]
cols=9; s=112; gap=20; rows=(len(ids)+cols-1)//cols
im=Image.new('RGB',(cols*(s+gap)+gap,rows*(s+gap)+gap),(243,237,225))
for k,(n,t) in enumerate(ids):
    ic=sq(Image.open(f'{RIV}/{n}.png'),s); im.paste(ic,(gap+(k%cols)*(s+gap),gap+(k//cols)*(s+gap)),ic)
im.save(f'{D}/img/rivals.webp',quality=90)
for fn in ('lab.html','lab.js','serve.py','glyphs.json','build_board.py','home.py','sheet.py'): shutil.copy(fn,f'{D}/src/{fn}')
print('ok',cut.size, x)
