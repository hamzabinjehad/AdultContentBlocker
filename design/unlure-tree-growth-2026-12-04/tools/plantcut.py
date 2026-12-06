# plantcut.py <cut-png-folder> <out-folder>: saves each cut-out as webp, plus a "p_" version whose
# soil patch fades out at the rim so it melts into the jar's soil, and p.json with
# [width, height, patch width, root x, root y] for placing and scaling.
from PIL import Image, ImageDraw, ImageFilter, ImageChops
import json, sys, os
src,out=sys.argv[1],sys.argv[2]; meta={}
for f in sorted(os.listdir(src)):
    name=f[:-4]; im=Image.open(f'{src}/{f}').convert('RGBA'); w,h=im.size
    if name.endswith('_nut'):
        im.save(f'{out}/{name}.webp',quality=92,method=4); continue
    al=im.split()[3]; hard=al.point(lambda p:255 if p>128 else 0)
    best=(0,0,0,0)
    for y in range(h-min(70,h//2),h):
        b=hard.crop((0,y,w,y+1)).getbbox()
        if b and b[2]-b[0]>best[0]: best=(b[2]-b[0],y,b[0],b[2])
    pw,yc,x0,x1=best; cx=(x0+x1)/2; rx=pw/2; ry=max(8,h-yc)
    S=2; m=Image.new('L',(w*S,h*S),0); d=ImageDraw.Draw(m)
    d.rectangle((0,0,w*S,max(0,int((yc-ry*.9)*S))),fill=255)                      # everything above the patch
    d.ellipse(((cx-rx*.84)*S,(yc-ry*1.6)*S,(cx+rx*.84)*S,(yc+ry*.62)*S),fill=255)   # the patch's middle
    m=m.resize((w,h),Image.LANCZOS).filter(ImageFilter.GaussianBlur(7))
    top=Image.new('L',(w,h),0); ImageDraw.Draw(top).rectangle((0,0,w,max(0,int(yc-ry*1.4))),fill=255)
    m=ImageChops.lighter(m,top)
    p=im.copy(); p.putalpha(ImageChops.multiply(al,m))
    im.save(f'{out}/{name}.webp',quality=92,method=4); p.save(f'{out}/p_{name}.webp',quality=92,method=4)
    meta[name]=[w,h,pw,round(cx),round(yc)]
json.dump(meta,open(f'{out}/p.json','w')); print(len(meta))
