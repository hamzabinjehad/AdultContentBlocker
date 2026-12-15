# Builds the "How I See Every Type of Guy Trying to Quit..." panels: art from src/, exact titles and captions on top.
# v2: SF Heavy titles with tight tracking (closer to the Sulfur post), bigger captions, sharper lines.
from PIL import Image, ImageDraw, ImageFont
import os
HERE = os.path.dirname(os.path.abspath(__file__))
SF = "/System/Library/Fonts/SFNS.ttf"
W, H = 1200, 1312
P = [
 ("Day 1 Guy", "planned 5 a.m., cold showers and monk mode.\nwoke up at 11."),
 ("“Just Checking” Guy", "unlocked his phone to check the weather.\nthat was 3 hours ago."),
 ("Willpower Guy", "doesn't need a blocker.\nhas reset his counter 11 times this month."),
 ("Cold Shower Guy", "day 89. no sugar, no music, ice baths.\nstill sleeps with the phone in bed."),
 ("The Guy Who Blocked It", "set a blocker once, on a good day.\nnow he just sleeps."),
]
def sf(size, weight, opsz=None):
    f = ImageFont.truetype(SF, size)
    f.set_variation_by_axes([100, opsz or min(96, size), 400, weight])
    return f
def tracked(d, cx, y, text, f, track):
    w = sum(d.textlength(c, font=f) for c in text) + track * (len(text) - 1)
    x = cx - w / 2
    for c in text:
        d.text((x, y), c, font=f, fill="black", anchor="ls"); x += d.textlength(c, font=f) + track
    return w
cf = sf(42, 430, 28)
for i, (title, cap) in enumerate(P, 1):
    img = Image.new("RGB", (W, H), "white")
    d = ImageDraw.Draw(img)
    size = 86
    while True:
        f = sf(size, 860)
        if sum(d.textlength(c, font=f) for c in title) - 3 * len(title) <= W - 90: break
        size -= 2
    tracked(d, W / 2, 98, title, f, -3)
    art = Image.open(os.path.join(HERE, "src", f"art{i}.png")).convert("RGB").resize((1030, 1030), Image.LANCZOS)
    img.paste(art, ((W - 1030) // 2, 126))
    lines = cap.split("\n")
    y = H - 34 - (len(lines) - 1) * 52
    for l in lines:
        d.text((W / 2, y), l, font=cf, fill="black", anchor="ms"); y += 52
    img.save(os.path.join(HERE, f"0{i}.png"))
sheet = Image.new("RGB", (5 * 600 + 40, 656 + 20), (30, 30, 30))
for i in range(5):
    sheet.paste(Image.open(os.path.join(HERE, f"0{i+1}.png")).resize((600, 656)), (10 + i * 606, 10))
sheet.save(os.path.join(HERE, "src", "_sheet.jpg"), quality=88)
