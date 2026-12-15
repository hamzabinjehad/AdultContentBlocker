from PIL import Image, ImageDraw, ImageFilter
R='/private/tmp/claude-501/s/986474084599/scratchpad/rivals'
names={l.split('|')[0]:l.strip().split('|')[1] for l in open(R+'/names.txt')}
order=['01','02','04','05','06','07','10','11','18','19','20','21','03','09','16','24']
def sq(im,s):
    im=im.convert('RGB').resize((s*4,s*4),Image.LANCZOS)
    m=Image.new('L',(s*4,s*4),0); ImageDraw.Draw(m).rounded_rectangle((0,0,s*4-1,s*4-1),int(s*4*0.225),fill=255)
    im.putalpha(m); return im.resize((s,s),Image.LANCZOS)
def screen(ours, wall):
    W,H=390,720
    g=Image.linear_gradient('L').resize((W,H))
    im=Image.composite(Image.new('RGB',(W,H),wall[1]),Image.new('RGB',(W,H),wall[0]),g)
    s=64; gapx=(W-4*s)//5; y0=70; k=0
    slots=[Image.open(f'{R}/{n}.png') for n in order]
    slots.insert(5,Image.open(ours))
    for i,ic in enumerate(slots[:20]):
        x=gapx+(i%4)*(s+gapx); y=y0+(i//4)*(s+38)
        t=sq(ic,s); im.paste(t,(x,y),t)
    return im
a=screen('out/a1s_hook_satin.png',((38,52,74),(120,96,110)))
b=screen('out/a4s_hook_satin_green.png',((38,52,74),(120,96,110)))
c=screen('out/a2_hook_greenleaf.png',((236,232,226),(210,214,222)))
d=screen('out/c1_letter_gold.png',((236,232,226),(210,214,222)))
out=Image.new('RGB',(390*4+50,720),(20,20,20))
for i,x in enumerate((a,b,c,d)): out.paste(x,(i*400,0))
out.save('home.png')
