# Makes the "in the jar" version of each plant: the island's earthy underside is faded away so
# only its grass top is left, to sit on the jar's own moss. Writes a/j_<name>.webp and a/j.json.
from PIL import Image, ImageDraw, ImageFilter, ImageChops
import json, sys, os
A='a/'; out={}
names=[f[:-5] for f in sorted(os.listdir(A)) if f.endswith('.webp') and f.split('_')[0] in('oak','pine','olive','cherry','maple','lemon','willow','x') and not f.endswith('_nut.webp')]
for name in names:
    im=Image.open(A+name+'.webp').convert('RGBA'); w,h=im.size
    al=im.split()[3]; hard=al.point(lambda p:255 if p>128 else 0)
    stage=name.split('_')[1]
    band=.16 if stage in('sapling','tree','dry','winter','great') else (.3 if stage=='seedling' else .5)
    best=(0,0,0,0)
    for y in range(int(h*(1-band)),h):
        b=hard.crop((0,y,w,y+1)).getbbox()
        if b and b[2]-b[0]>best[0]: best=(b[2]-b[0],y,b[0],b[2])
    isl,yw,x0,x1=best; cx=(x0+x1)/2; rx=isl/2; D=h-yw
    ry=min(rx*.30,D*.62)
    S=3; m=Image.new('L',(w*S,h*S),0); d=ImageDraw.Draw(m)
    d.rectangle((0,0,w*S,yw*S),fill=255)
    k=.965
    d.ellipse(((cx-rx*k)*S,(yw-ry)*S,(cx+rx*k)*S,(yw+ry*k)*S),fill=255)
    m=m.resize((w,h),Image.LANCZOS).filter(ImageFilter.GaussianBlur(2.2))
    im.putalpha(ImageChops.multiply(al,m))
    box=im.getbbox(); im=im.crop((0,0,w,box[3]))
    im.save(A+'j_'+name+'.webp',quality=92,method=4)
    out[name]=[im.width,im.height,isl,round(cx),round(yw),round(ry)]
json.dump(out,open(A+'j.json','w'))
print(len(out))
