import sys, glob, os
from PIL import Image, ImageDraw
names=sorted(f for f in glob.glob('out/*.png') if not f.endswith('_cut.png'))
if len(sys.argv)>1: names=[n for n in names if any(os.path.basename(n).startswith(a) for a in sys.argv[1:])]
cols=3 if len(names)>4 else 2; cell=420; rows=(len(names)+cols-1)//cols
im=Image.new('RGB',(cols*cell,rows*(cell+70)),(226,226,230)); d=ImageDraw.Draw(im)
def rr(ic,s):
    ic=ic.convert('RGB').resize((s,s),Image.LANCZOS); m=Image.new('L',(s,s),0); ImageDraw.Draw(m).rounded_rectangle((0,0,s-1,s-1),int(s*0.225),fill=255); return ic,m
for k,n in enumerate(names):
    src=Image.open(n); x=(k%cols)*cell+20; y=(k//cols)*(cell+70)+16
    ic,m=rr(src,380); im.paste(ic,(x,y),m)
    for j,s in enumerate((60,40,29)):
        ic,m=rr(src,s); im.paste(ic,(x+j*74,y+388),m)
    d.text((x+230,y+400),os.path.basename(n)[:-4],fill=(0,0,0))
im.save('sheet.png'); print(im.size)
