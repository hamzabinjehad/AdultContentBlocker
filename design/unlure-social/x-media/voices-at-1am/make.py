# "how i see the voices in my head at 1 a.m." — Jasper Li style: square, big title, grotesque meme art, two lowercase lines. Unlure last.
from PIL import Image, ImageDraw, ImageFont
import os
HERE = os.path.dirname(os.path.abspath(__file__))
SF = "/System/Library/Fonts/SFNS.ttf"
S = 1350
P = [
 ("The Lizard Brain", "“just one look”", "has said this 400 times"),
 ("The Lawyer", "“rough day, you deserve it”", "every day is a rough day"),
 ("Tomorrow Me", "“we start monday”", "it's been 11 mondays"),
 ("The Researcher", "“just checking something”", "47 tabs later"),
 ("Willpower", "strong at noon", "gone by 11 p.m."),
 ("Guilt", "never shows up before", "always shows up right after"),
 ("The Algorithm", "knows you're tired", "serves you more"),
 ("Morning You", "slept 4 hours", "swears it was the last time"),
 ("Unlure", "closed the tab before the lizard woke up", "didn't even need willpower"),
]
def sf(size, weight, opsz=None):
    f = ImageFont.truetype(SF, size); f.set_variation_by_axes([100, opsz or min(96, size), 400, weight]); return f
def tracked(d, cx, y, text, f, track):
    w = sum(d.textlength(c, font=f) for c in text) + track * (len(text) - 1); x = cx - w / 2
    for c in text: d.text((x, y), c, font=f, fill="black", anchor="ls"); x += d.textlength(c, font=f) + track
for i, (title, l1, l2) in enumerate(P, 1):
    img = Image.new("RGB", (S, S), "white"); d = ImageDraw.Draw(img)
    size = 104
    while True:
        tf = sf(size, 860)
        if sum(d.textlength(c, font=tf) for c in title) - 3 * len(title) <= S - 100: break
        size -= 2
    tracked(d, S / 2, 118, title, tf, -3)
    a = Image.open(os.path.join(HERE, "src", f"art{i}.png")).convert("RGB").resize((1010, 1010), Image.LANCZOS)
    img.paste(a, ((S - 1010) // 2, 142))
    cs = 50
    while True:
        cf = sf(cs, 640, 28)
        if max(d.textlength(l1, font=cf), d.textlength(l2, font=cf)) <= S - 120: break
        cs -= 2
    d.text((S / 2, 1222), l1, font=cf, fill="black", anchor="ms")
    d.text((S / 2, 1288), l2, font=cf, fill="black", anchor="ms")
    img.save(os.path.join(HERE, f"0{i}.png"))
sheet = Image.new("RGB", (5 * 506 + 6, 2 * 506 + 6), (30, 30, 30))
for i in range(9):
    sheet.paste(Image.open(os.path.join(HERE, f"0{i+1}.png")).resize((500, 500)), (6 + (i % 5) * 506, 6 + (i // 5) * 506))
sheet.save(os.path.join(HERE, "src", "_sheet.jpg"), quality=86)
