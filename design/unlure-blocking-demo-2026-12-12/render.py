from PIL import Image, ImageDraw, ImageFont, ImageFilter
import math, os, struct, wave

ROOT = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.abspath(os.path.join(ROOT, "../.."))
OUT = os.path.join(ROOT, "frames")
os.makedirs(OUT, exist_ok=True)
W, H, FPS, DURATION = 1080, 1920, 30, 18
BG = (10, 9, 8)
INK = (246, 238, 221)
GOLD = (226, 184, 92)
MUTED = (182, 170, 147)
FONT_DISPLAY = os.path.join(REPO, "design/unlure-trailer-2026-12-09/a/display-semibold.ttf")
FONT_SANS = os.path.join(REPO, "design/unlure-trailer-2026-12-09/a/sans-medium.ttf")

def font(size, display=False):
    return ImageFont.truetype(FONT_DISPLAY if display else FONT_SANS, size)

def ease(x):
    x=max(0,min(1,x)); return x*x*(3-2*x)

def rounded(draw, box, radius, fill, outline=None, width=1):
    draw.rounded_rectangle(box, radius=radius, fill=fill, outline=outline, width=width)

def centered(draw, text, y, f, color, max_width=930):
    bb=draw.textbbox((0,0),text,font=f)
    if bb[2]-bb[0] > max_width:
        f=font(int(f.size*max_width/(bb[2]-bb[0])), f.path==FONT_DISPLAY)
    bb=draw.textbbox((0,0),text,font=f)
    draw.text(((W-(bb[2]-bb[0]))/2,y),text,font=f,fill=color)

def base_scene(t, headline, subline, shot=None, accent=None):
    im=Image.new("RGB",(W,H),BG)
    # soft gold glow behind the product
    glow=Image.new("RGBA",(W,H),(0,0,0,0)); gd=ImageDraw.Draw(glow)
    gd.ellipse((140,350,940,1500),fill=(160,106,38,28))
    glow=glow.filter(ImageFilter.GaussianBlur(130)); im=Image.alpha_composite(im.convert("RGBA"),glow).convert("RGB")
    d=ImageDraw.Draw(im)
    d.text((70,74),"UNLURE",font=font(34,True),fill=GOLD)
    d.line((70,132,1010,132),fill=(55,47,34),width=2)
    centered(d,headline,190,font(70,True),INK)
    centered(d,subline,285,font(34),MUTED)
    if shot:
        src=Image.open(shot).convert("RGB")
        # Keep the actual block message prominent in the tall source capture.
        if os.path.basename(shot)=="block.webp":
            src=src.crop((0,0,src.width,760))
        maxh=1110; scale=min(610/src.width,maxh/src.height)
        sw,sh=int(src.width*scale),int(src.height*scale)
        # gentle push in through each shot
        push=1.0+0.018*ease((t%4)/4)
        sw,sh=int(sw*push),int(sh*push)
        src=src.resize((sw,sh),Image.Resampling.LANCZOS)
        x=(W-sw)//2; y=390+(1110-sh)//2
        # rounded black phone shell around genuine app screen
        rounded(d,(x-15,y-15,x+sw+15,y+sh+15),48,(24,21,16),outline=(121,91,43),width=3)
        mask=Image.new("L",(sw,sh),0); ImageDraw.Draw(mask).rounded_rectangle((0,0,sw-1,sh-1),radius=34,fill=255)
        im.paste(src,(x,y),mask)
        d=ImageDraw.Draw(im)
        rounded(d,(70,1550,1010,1665),28,(23,21,18),outline=(84,68,42),width=2)
        label=accent or "BLOCK WITH A MOMENT TO BREATHE"
        centered(d,label,1585,font(30),GOLD)
    else:
        # quiet product mark
        cx,cy=540,1015
        d.ellipse((cx-166,cy-166,cx+166,cy+166),outline=GOLD,width=5)
        d.ellipse((cx-140,cy-140,cx+140,cy+140),outline=(91,72,41),width=3)
        d.text((cx-58,cy-73),"✓",font=font(150,True),fill=GOLD)
        centered(d,"A clearer choice,",1260,font(44,True),INK)
        centered(d,"one moment at a time.",1320,font(38),MUTED)
    # footer bar safe for social controls
    d=ImageDraw.Draw(im)
    centered(d,"Adult sites. Chosen words. A pause before you go on.",1780,font(25),MUTED)
    return im

shots={
    "sites":os.path.join(REPO,"design/unlure-app-now-2026-11-29/09-sites.jpg"),
    "words":os.path.join(REPO,"design/unlure-app-now-2026-11-29/10-words.jpg"),
    "blocked":os.path.join(REPO,"website-unlure/public/shots/block.webp"),
}
scenes=[
    (0,3.0,"Small steps. Stronger boundaries.","Blocking that works when you need it.",None,"A LITTLE MORE CONTROL"),
    (3.0,6.6,"Choose the sites to block.","Add a domain or pick a common distraction.",shots["sites"],"BLOCK SPECIFIC SITES"),
    (6.6,10.2,"Add words and phrases.","Unlure can block pages with text you choose.",shots["words"],"YOUR WORDS. YOUR RULES."),
    (10.2,14.4,"When a match appears…","The page closes and gives you a moment.",shots["blocked"],"THIS PAGE WAS CLOSED"),
    (14.4,18.0,"Make space for what matters.","Unlure · unlure.app",None,"START YOUR RESET"),
]

def frame(t):
    idx=next(i for i,s in enumerate(scenes) if s[0] <= t < s[1])
    s=scenes[idx]; local=t-s[0]
    im=base_scene(local,s[2],s[3],s[4],s[5])
    # smooth cross-fades, kept brief for a clean social edit
    if idx>0 and local<.28:
        prev=scenes[idx-1]
        old=base_scene(prev[1]-prev[0],prev[2],prev[3],prev[4],prev[5])
        im=Image.blend(old,im,ease(local/.28))
    if s[1]-t<.22 and idx<len(scenes)-1:
        im=Image.blend(im,Image.new("RGB",(W,H),BG),ease((.22-(s[1]-t))/.22))
    return im

for i in range(FPS*DURATION):
    frame(i/FPS).save(os.path.join(OUT,f"{i:05d}.jpg"),quality=91,optimize=True)
    if i%90==0: print(f"rendered {i}/{FPS*DURATION}",flush=True)

# A soft, warm instrumental bed: rounded piano-like tones with a gentle fade.
rate=44100; samples=rate*DURATION; audio=bytearray()
chords=[([48,55,60,64],0),([53,57,60,65],4.5),([55,59,62,67],9),([48,52,55,60,64],13.5)]
freq=lambda n:440*2**((n-69)/12)
for i in range(samples):
    t=i/rate; value=0.0
    for notes,start in chords:
        if start<=t<start+5.0:
            u=t-start; env=min(1,u/.7)*min(1,(5-u)/1.4)
            for n in notes:
                f=freq(n); value+=env*(math.sin(2*math.pi*f*t)+.18*math.sin(2*math.pi*f*2*t))*0.023
    fade=min(1,t/.5,(DURATION-t)/1.0)
    value=max(-.9,min(.9,value*max(0,fade)))
    pcm=int(value*32767); audio.extend(struct.pack('<hh',pcm,pcm))
with wave.open(os.path.join(ROOT,"music.wav"),'wb') as f:
    f.setnchannels(2); f.setsampwidth(2); f.setframerate(rate); f.writeframes(audio)
print("render complete",flush=True)
