# Dopamine Nation posts: square meme panels (voices-at-1am style), title, two lowercase lines, small book credit.
from PIL import Image, ImageDraw, ImageFont
import os
HERE = os.path.dirname(os.path.abspath(__file__))
SF = "/System/Library/Fonts/SFNS.ttf"
S = 1350
P = [
 ("The Seesaw", "every hit tips the seesaw", "then it tips back the other way"),
 ("Too Much, Too Close", "for most of history: too little", "now: too much, in your pocket, at 1 a.m."),
 ("Four Weeks", "not forever", "one month. then you see clearly"),
 ("Self-Binding", "tie yourself to the mast", "block it on a good day"),
 ("Worse Before Better", "day 3 can feel worse", "that's withdrawal, not you"),
 ("Choose a Hard Thing", "hard thing in the morning", "easier night"),
 ("Say It Out Loud", "secrets feed it", "say it to one person you trust"),
 ("The Shame That Hides You", "hiding makes it bigger", "being honest makes it smaller"),
]
CREDIT = "idea from “Dopamine Nation” by Dr. Anna Lembke"
def sf(size, weight, opsz=None):
    f = ImageFont.truetype(SF, size); f.set_variation_by_axes([100, opsz or min(96, size), 400, weight]); return f
def tracked(d, cx, y, text, f, track):
    w = sum(d.textlength(c, font=f) for c in text) + track * (len(text) - 1); x = cx - w / 2
    for c in text: d.text((x, y), c, font=f, fill="black", anchor="ls"); x += d.textlength(c, font=f) + track
crf = sf(26, 450, 20)
for i, (title, l1, l2) in enumerate(P, 1):
    img = Image.new("RGB", (S, S), "white"); d = ImageDraw.Draw(img)
    size = 104
    while True:
        tf = sf(size, 860)
        if sum(d.textlength(c, font=tf) for c in title) - 3 * len(title) <= S - 100: break
        size -= 2
    tracked(d, S / 2, 116, title, tf, -3)
    a = Image.open(os.path.join(HERE, "src", f"art{i}.png")).convert("RGB").resize((970, 970), Image.LANCZOS)
    img.paste(a, ((S - 970) // 2, 138))
    cs = 50
    while True:
        cf = sf(cs, 640, 28)
        if max(d.textlength(l1, font=cf), d.textlength(l2, font=cf)) <= S - 120: break
        cs -= 2
    d.text((S / 2, 1176), l1, font=cf, fill="black", anchor="ms")
    d.text((S / 2, 1240), l2, font=cf, fill="black", anchor="ms")
    d.text((S / 2, 1312), CREDIT, font=crf, fill=(120, 120, 120), anchor="ms")
    img.save(os.path.join(HERE, f"0{i}.png"))
sheet = Image.new("RGB", (4 * 506 + 6, 2 * 506 + 6), (30, 30, 30))
for i in range(8):
    sheet.paste(Image.open(os.path.join(HERE, f"0{i+1}.png")).resize((500, 500)), (6 + (i % 4) * 506, 6 + (i // 4) * 506))
sheet.save(os.path.join(HERE, "src", "_sheet.jpg"), quality=86)
