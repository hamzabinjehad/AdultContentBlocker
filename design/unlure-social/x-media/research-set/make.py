# Builds the research cards as app adverts:
# one finding on the left, glass artwork in the middle, the matching Unlure screen on the right,
# and a brand bar with the waitlist button underneath. Also rebuilds the three-brains card with the same bar.
from PIL import Image, ImageDraw, ImageFont, ImageFilter, ImageChops
import os
HERE = os.path.dirname(os.path.abspath(__file__))
SOCIAL = os.path.join(HERE, "../..")
FONTS = os.path.join(HERE, "../../../../website-unlure/public/fonts")
W, H = 1600, 900
INK, GOLD, DIM, SOFT = (239, 233, 220), (231, 198, 132), (150, 146, 136), (205, 199, 186)
GOLDINK = (23, 18, 10)
def font(n, s): return ImageFont.truetype(os.path.join(FONTS, n), s)

CARDS = [
 ("02-wanting-not-liking", "hook", 1.15, "breathe", "CAMBRIDGE STUDY, 2014",
  ["They wanted it more.", "They did not like", "it more."],
  "Unlure puts five breaths between you and the page.",
  "Voon et al., PLOS ONE, 2014. 19 men with compulsive use, 19 without."),
 ("03-age-twelve", "backpack", 0.92, "block", "US TEENS, 2022",
  ["Average age of", "first seeing porn:", "12."],
  "You did not choose the start. Unlure closes the page today.",
  "Common Sense Media, Teens and Pornography, 2022. 1,358 teens."),
 ("04-one-more-tab", "tabs", 0.95, "wait", "CAMBRIDGE STUDY, 2016",
  ["Seen it: the brain", "tunes out. New one:", "it wants in."],
  "Unlure puts a wait in front of the next one.",
  "Banca et al., J. Psychiatric Research, 2016. 22 men with compulsive use, 40 without."),
 ("05-not-the-only-one", "crowd", 0.86, "forest", "42 COUNTRIES, 82,243 PEOPLE",
  ["Up to 17 in 100", "are at risk. Few", "ever ask for help."],
  "Unlure needs no account. Nobody has to know.",
  "Bőthe et al., Addiction, 2024. 3.2% to 16.6% of people surveyed, by test used."),
 ("06-it-has-a-code", "book", 0.92, "block", "WORLD HEALTH ORGANIZATION",
  ["It is on the", "disease list.", "Code 6C72."],
  "Unlure closes the page before the urge decides.",
  "ICD-11, compulsive sexual behaviour disorder. Listed under impulse control, not addiction."),
 ("07-three-weeks", "hourglass", 0.98, "forest", "THREE WEEKS WITHOUT PORN",
  ["Three weeks off.", "Waiting", "got easier."],
  "Unlure plants a tree for every clean day.",
  "Negash et al., Journal of Sex Research, 2016. Compared with giving up a favourite food."),
]

def spaced(d, xy, t, f, fill, sp=3):
    x, y = xy
    for c in t:
        d.text((x, y), c, font=f, fill=fill); x += d.textlength(c, font=f) + sp

def wrap(d, t, f, maxw):
    out, line = [], ""
    for w in t.split():
        trial = (line + " " + w).strip()
        if d.textlength(trial, font=f) <= maxw: line = trial
        else: out.append(line); line = w
    out.append(line); return out

def rounded(im, r):
    m = Image.new("L", im.size, 0)
    ImageDraw.Draw(m).rounded_rectangle((0, 0, im.width - 1, im.height - 1), r, fill=255)
    return m

logo = Image.open(os.path.join(SOCIAL, "unlure-x-profile-800.png")).convert("RGB").resize((72, 72), Image.LANCZOS)

def brand_bar(img, line):
    """Logo, name, one line about the app, and the waitlist button along the bottom."""
    d = ImageDraw.Draw(img)
    y = 790
    d.line((80, y - 22, W - 80, y - 22), fill=(38, 36, 31), width=1)
    img.paste(logo, (80, y), rounded(logo, 18))
    d.text((170, y - 2), "Unlure", font=font("display-semibold.ttf", 38), fill=INK)
    d.text((170, y + 44), line, font=font("sans-regular.ttf", 22), fill=SOFT)
    bf = font("sans-medium.ttf", 26)
    label = "Join the waitlist"
    bw = int(d.textlength(label, font=bf)) + 72
    bx = W - 80 - bw
    d.rounded_rectangle((bx, y + 4, bx + bw, y + 68), 32, fill=GOLD)
    d.text((bx + 36, y + 20), label, font=bf, fill=GOLDINK)
    uf = font("sans-medium.ttf", 24)
    u = "unlure.app"
    d.text((bx - 28 - d.textlength(u, font=uf), y + 22), u, font=uf, fill=GOLD)

def phone(img, shot, cx, top, width):
    s = Image.open(os.path.join(SOCIAL, "x-media", shot + ".png")).convert("RGB")
    h = int(s.height * width / s.width)
    s = s.resize((width, h), Image.LANCZOS)
    maxh = 745 - top
    if h > maxh: s = s.crop((0, 0, width, maxh)); h = maxh
    x = cx - width // 2
    # soft gold light behind the phone
    glow = Image.new("RGB", (W, H), (0, 0, 0))
    ImageDraw.Draw(glow).rounded_rectangle((x - 10, top - 10, x + width + 10, top + h + 10), 50, fill=(70, 52, 22))
    img.paste(ImageChops.screen(img, glow.filter(ImageFilter.GaussianBlur(40))))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle((x - 9, top - 9, x + width + 9, top + h + 9), 46, fill=(14, 14, 13), outline=(96, 84, 58), width=2)
    img.paste(s, (x, top), rounded(s, 38))

for name, art, zoom, shot, kick, head, feature, srcline in CARDS:
    img = Image.new("RGB", (W, H), (0, 0, 0))
    a = Image.open(os.path.join(HERE, "src", art + ".png")).convert("RGB")
    s = int(700 * zoom)
    layer = Image.new("RGB", (W, H), (0, 0, 0))
    layer.paste(a.resize((s, s), Image.LANCZOS), (935 - s // 2, 385 - s // 2))
    m = Image.new("L", (W, H), 255)
    fade = Image.linear_gradient("L").rotate(90, expand=True).resize((160, H)).transpose(Image.FLIP_LEFT_RIGHT)
    m.paste(0, (0, 0, 600, H)); m.paste(fade, (600, 0)); m.paste(0, (0, 750, W, H))
    img = Image.composite(layer, img, m)
    phone(img, shot, 1362, 70, 300)
    d = ImageDraw.Draw(img)
    X = 80
    big, kf, ff, cf = font("display-semibold.ttf", 66), font("sans-medium.ttf", 23), font("sans-medium.ttf", 29), font("sans-regular.ttf", 19)
    flines = wrap(d, feature, ff, 520)
    y = 96
    spaced(d, (X, y), kick, kf, GOLD); y += 60
    for h in head:
        d.text((X, y), h, font=big, fill=INK); y += 78
    y += 34
    d.rectangle((X, y + 4, X + 4, y + len(flines) * 40 - 6), fill=GOLD)
    for l in flines:
        d.text((X + 24, y), l, font=ff, fill=GOLD); y += 40
    for i, l in enumerate(wrap(d, srcline, cf, 640)[::-1]):
        d.text((X, 716 - i * 26), l, font=cf, fill=DIM)
    brand_bar(img, "Free porn blocker for your phone. Lock it in advance.")
    img.save(os.path.join(HERE, name + ".png"))

# three brains, same bar
b = Image.open(os.path.join(HERE, "../same-three-lights/same-three-lights.png")).convert("RGB")
img = Image.new("RGB", (W, H), (0, 0, 0))
top = b.crop((0, 60, W, 730)).resize((int(W * 0.94), int(670 * 0.94)), Image.LANCZOS)
img.paste(top, ((W - top.width) // 2, 8))
d = ImageDraw.Draw(img)
t = "Same three places light up. So do not fight it at 1am."
f = font("display-semibold.ttf", 44)
d.text(((W - d.textlength(t, font=f)) / 2, 652), t, font=f, fill=INK)
t = "Drawing, not a scan. Based on Voon et al., PLOS ONE, 2014: 19 men with compulsive use, 19 without."
f = font("sans-regular.ttf", 19)
d.text(((W - d.textlength(t, font=f)) / 2, 722), t, font=f, fill=DIM)
brand_bar(img, "Free porn blocker for your phone. Lock it before the weak night.")
img.save(os.path.join(HERE, "01-same-three-lights.png"))

names = ["01-same-three-lights"] + [c[0] for c in CARDS]
sheet = Image.new("RGB", (1600, 1800), (30, 30, 30))
for i, n in enumerate(names):
    t = Image.open(os.path.join(HERE, n + ".png")).resize((790, 444))
    sheet.paste(t, (5 + (i % 2) * 800, 3 + (i // 2) * 450))
sheet.save(os.path.join(HERE, "src", "_sheet.png"))
