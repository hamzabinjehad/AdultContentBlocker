# "Apps going with the trend" v2: each panel = the app's trap (black) + Unlure's fix (green box). Last panel = life after.
# Only features the app really has (see website-unlure/content.json).
from PIL import Image, ImageDraw, ImageFont
import os
HERE = os.path.dirname(os.path.abspath(__file__))
SF = "/System/Library/Fonts/SFNS.ttf"
W, H = 1200, 1340
GREEN, GOLD, PALE = (23, 74, 48), (201, 160, 72), (232, 242, 234)
P = [
 ("art1", "TikTok", "“Just one video.” Two hours later.", "Unlure makes you wait 10 seconds before it opens. Enough time to choose."),
 ("art2", "Instagram", "Opened it to reply to a friend. Lost an hour in Reels.", "Unlure closes Reels and keeps your messages."),
 ("art3", "YouTube", "Came for a 5-minute tutorial. Watched 40 Shorts.", "Unlure gives YouTube a daily limit. When it's up, it closes."),
 ("art5", "X", "Opened it to relax. Now you're angry at a stranger.", "Unlure Focus keeps the feeds closed until you are done."),
 ("art7", "Netflix", "“Are you still watching?” It's 2 a.m.", "Unlure quiet hours: after 11 p.m., it stays closed."),
 ("art_lure", "The 1 a.m. Tab", "Shows up when you're tired, bored and alone.", "Unlure closes 229,000+ adult sites before they open. Then you breathe."),
 ("art_2am", "Your Willpower at 2 a.m.", "Strong at noon. Gone by midnight.", "Lock Unlure on a good day. It holds when you don't."),
 ("art_after", "You, 30 Days In", "Asleep by midnight. Evenings back. Head clear.", "A tree for every clean day. Out 1 January."),
]
def sf(size, weight, opsz=None):
    f = ImageFont.truetype(SF, size); f.set_variation_by_axes([100, opsz or min(96, size), 400, weight]); return f
def wrap(d, t, f, maxw):
    out, line = [], ""
    for w in t.split():
        trial = (line + " " + w).strip()
        if d.textlength(trial, font=f) <= maxw: line = trial
        else: out.append(line); line = w
    return out + [line]
def tracked(d, cx, y, text, f, track):
    w = sum(d.textlength(c, font=f) for c in text) + track * (len(text) - 1); x = cx - w / 2
    for c in text: d.text((x, y), c, font=f, fill="black", anchor="ls"); x += d.textlength(c, font=f) + track
pf, ff, lf = sf(40, 600, 28), sf(38, 450, 28), sf(26, 760, 20)
logo = Image.open(os.path.join(HERE, "../../unlure-x-profile-800.png")).convert("RGB").resize((52, 52), Image.LANCZOS)
lm = Image.new("L", logo.size, 0); ImageDraw.Draw(lm).rounded_rectangle((0, 0, 51, 51), 12, fill=255)
for i, (art, title, problem, fix) in enumerate(P, 1):
    img = Image.new("RGB", (W, H), "white"); d = ImageDraw.Draw(img)
    size = 86
    while True:
        tf = sf(size, 860)
        if sum(d.textlength(c, font=tf) for c in title) - 3 * len(title) <= W - 90: break
        size -= 2
    tracked(d, W / 2, 96, title, tf, -3)
    a = Image.open(os.path.join(HERE, "src", art + ".png")).convert("RGB").resize((900, 900), Image.LANCZOS)
    img.paste(a, ((W - 900) // 2, 124))
    pl = wrap(d, problem, pf, W - 140)
    fl = wrap(d, fix, ff, W - 260)
    bh = 40 + len(fl) * 48 + 20
    block = len(pl) * 50 + 22 + bh
    y0 = 1024 + (H - 1024 - block) // 2 + 30
    y = y0
    for l in pl: d.text((W / 2, y), l, font=pf, fill="black", anchor="ms"); y += 50
    top = y - 30 + 22
    d.rounded_rectangle((60, top, W - 60, top + bh), 28, fill=PALE, outline=GREEN, width=3)
    img.paste(logo, (90, top + 28), lm)
    ty = top + 62
    for l in fl: d.text((166, ty), l, font=ff, fill=GREEN, anchor="ls"); ty += 48
    img.save(os.path.join(HERE, f"0{i}.png"))
sheet = Image.new("RGB", (4 * 560 + 30, 2 * 663 + 18), (30, 30, 30))
for i in range(8):
    sheet.paste(Image.open(os.path.join(HERE, f"0{i+1}.png")).resize((560, 663)), (6 + (i % 4) * 566, 6 + (i // 4) * 669))
sheet.save(os.path.join(HERE, "src", "_sheet.jpg"), quality=86)
