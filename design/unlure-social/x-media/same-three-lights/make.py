# Builds same-three-lights.png: one painted brain, shown three times.
# Panels 2 and 3 get the same three glows (illustration of Voon et al., PLOS ONE 2014).
from PIL import Image, ImageDraw, ImageFilter, ImageChops, ImageFont
import os
HERE = os.path.dirname(os.path.abspath(__file__))
FONTS = os.path.join(HERE, "../../../../website-unlure/public/fonts")
W, H = 1600, 900
BG = (0, 0, 0)
INK = (239, 233, 220)
GOLD = (231, 198, 132)
DIM = (150, 146, 136)

src = Image.open(os.path.join(HERE, "src-brain.png")).convert("RGB")
# brain silhouette, so the glow stays inside the glass
lum = src.convert("L")
mask = lum.point(lambda v: 255 if v > 14 else 0).filter(ImageFilter.MaxFilter(21)).filter(ImageFilter.GaussianBlur(14))

# three regions, in source pixels (side view, front of the brain to the left)
SPOTS = [(440, 372, 62), (468, 468, 50), (528, 548, 46)]  # cingulate, striatum, amygdala

def lit(colour):
    glow = Image.new("RGB", src.size, (0, 0, 0))
    d = ImageDraw.Draw(glow)
    for x, y, r in SPOTS:
        d.ellipse((x - r, y - r, x + r, y + r), fill=colour)
    wide = glow.filter(ImageFilter.GaussianBlur(30))
    core = Image.new("RGB", src.size, (0, 0, 0))
    d = ImageDraw.Draw(core)
    for x, y, r in SPOTS:
        k = r * 0.6
        d.ellipse((x - k, y - k, x + k, y + k), fill=(255, 236, 190))
    core = core.filter(ImageFilter.GaussianBlur(12))
    g = ImageChops.screen(wide, core)
    g = Image.composite(g, Image.new("RGB", src.size, (0, 0, 0)), mask)
    # folds stay visible: the glow is brighter where the glass is brighter
    shade = ImageChops.multiply(g, lum.point(lambda v: min(255, 120 + v * 3)).convert("RGB"))
    return ImageChops.screen(src, shade)

def font(name, size):
    return ImageFont.truetype(os.path.join(FONTS, name), size)

img = Image.new("RGB", (W, H), BG)
d = ImageDraw.Draw(img)
panels = [
    ("A BRAIN", "AT REST", src),
    ("AN ADDICTED BRAIN", "SHOWN THE DRUG", lit((255, 104, 36))),
    ("A BRAIN HOOKED ON PORN", "SHOWN PORN", lit((255, 104, 36))),
]
size = 520
crop = (112, 100, 912, 900)  # trims the empty margin of the source
cap = font("sans-medium.ttf", 27)
for i, (l1, l2, im) in enumerate(panels):
    cx = W // 6 + i * (W // 3)
    b = im.crop(crop).resize((size, size), Image.LANCZOS)
    img.paste(b, (cx - size // 2, 196))
    for j, (t, col) in enumerate(((l1, INK), (l2, GOLD if i else DIM))):
        w = d.textlength(t, font=cap, features=None)
        # letter-spaced caps
        sp = 3
        tw = sum(d.textlength(c, font=cap) for c in t) + sp * (len(t) - 1)
        x = cx - tw / 2
        for c in t:
            d.text((x, 92 + j * 40), c, font=cap, fill=col)
            x += d.textlength(c, font=cap) + sp

big = font("display-semibold.ttf", 44)
t = "Same three places light up."
d.text(((W - d.textlength(t, font=big)) / 2, 752), t, font=big, fill=INK)
small = font("sans-regular.ttf", 21)
t = "Drawing, not a scan.  Based on Voon et al., PLOS ONE, 2014: 19 men with compulsive use, 19 without.  unlure.app"
d.text(((W - d.textlength(t, font=small)) / 2, 826), t, font=small, fill=DIM)
img.save(os.path.join(HERE, "same-three-lights.png"))
