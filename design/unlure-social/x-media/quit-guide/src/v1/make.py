# "How to quit porn" saved-guide carousel (format of @rizvi_coder's "psychological tricks" post, 9 Dec 2026).
# Cream paper, bold serif numbered title, one-line idea, drawn diagram, HOW TO USE IT, USEFUL FOR, footer.
# Everything is drawn here (no AI pictures). Run: python3 make.py
from PIL import Image, ImageDraw, ImageFont, ImageFilter
import os, random, math
HERE = os.path.dirname(os.path.abspath(__file__))
W, H = 1080, 1350
BG, INK, SOFT = (245, 241, 231), (20, 20, 20), (70, 70, 70)
NY, MONO, HAND = "/System/Library/Fonts/NewYork.ttf", "/System/Library/Fonts/SFNSMono.ttf", "/System/Library/Fonts/Noteworthy.ttc"

def ny(size, weight, opsz=256):
    f = ImageFont.truetype(NY, size); f.set_variation_by_axes([min(opsz, 256), weight, 0]); return f
def mono(size, name=b"Semibold"):
    f = ImageFont.truetype(MONO, size); f.set_variation_by_name(name); return f
def hand(size): return ImageFont.truetype(HAND, size, index=1)

def paper():
    img = Image.new("RGB", (W, H), BG)
    rnd = random.Random(7); px = img.load()
    for _ in range(26000):
        x, y = rnd.randrange(W), rnd.randrange(H); c = px[x, y]; k = rnd.randint(-7, 4)
        px[x, y] = (c[0] + k, c[1] + k, c[2] + k)
    return img

def wrap(d, t, f, maxw):
    out, line = [], ""
    for w in t.split():
        trial = (line + " " + w).strip()
        if d.textlength(trial, font=f) <= maxw: line = trial
        else: out.append(line); line = w
    return out + [line]

def tracked(d, x, y, text, f, track, fill=INK):
    for c in text: d.text((x, y), c, font=f, fill=fill, anchor="ls"); x += d.textlength(c, font=f) + track
    return x

def pill(d, cx, cy, text, f=None, pad=18):
    f = f or hand(26)
    w = d.textlength(text, font=f) + pad * 2
    d.rounded_rectangle((cx - w / 2, cy - 24, cx + w / 2, cy + 24), 10, outline=INK, width=3, fill=BG)
    d.text((cx, cy + 2), text, font=f, fill=INK, anchor="mm")
    return w

def arrow(d, x1, y1, x2, y2, w=3):
    d.line((x1, y1, x2, y2), fill=INK, width=w)
    a = math.atan2(y2 - y1, x2 - x1)
    for s in (-0.45, 0.45):
        d.line((x2, y2, x2 - 18 * math.cos(a + s), y2 - 18 * math.sin(a + s)), fill=INK, width=w)

def check(d, x, y, ok=True, size=22):
    if ok:
        d.ellipse((x, y, x + size, y + size), outline=INK, width=2)
        d.line((x + 5, y + 11, x + 10, y + 16, x + 18, y + 5), fill=INK, width=3)
    else:
        d.ellipse((x, y, x + size, y + size), outline=INK, width=2)
        d.line((x + 6, y + 6, x + 16, y + 16), fill=INK, width=2); d.line((x + 16, y + 6, x + 6, y + 16), fill=INK, width=2)

def box(d, top, h):
    d.rounded_rectangle((60, top, W - 60, top + h), 16, outline=INK, width=2)

# ---------- diagrams: each draws inside (60, top) .. (W-60, top+h) ----------
def dia_triggers(d, top, h):
    box(d, top, h)
    items = ["TIRED", "BORED", "ALONE", "LATE AT NIGHT", "STRESSED"]
    for i, t in enumerate(items):
        y = top + 50 + i * ((h - 100) / 4)
        pill(d, 250, y, t)
        arrow(d, 390, y, 640, top + h / 2)
    d.rounded_rectangle((660, top + h / 2 - 60, 960, top + h / 2 + 60), 14, outline=INK, width=4)
    d.text((810, top + h / 2 - 8), "THE URGE", font=hand(40), fill=INK, anchor="mm")
    d.text((810, top + h / 2 + 34), "shows up on cue", font=hand(24), fill=SOFT, anchor="mm")

def two_cols(d, top, h, left, right, lt, rt):
    box(d, top, h); d.line((W / 2, top + 24, W / 2, top + h - 24), fill=INK, width=2)
    for cx, title, rows, ok in ((W / 4 + 30, lt, left, False), (3 * W / 4 - 30, rt, right, True)):
        pill(d, cx, top + 50, title)
        for i, r in enumerate(rows):
            y = top + 115 + i * 58
            check(d, cx - 190, y - 11, ok)
            d.text((cx - 155, y), r, font=hand(28), fill=INK, anchor="lm")

def dia_room(d, top, h):
    two_cols(d, top, h, ["Phone in bed", "Door closed", "Alone, 1 a.m.", "Lights off"],
             ["Phone charges outside", "Door open", "Out of bed", "Lights on"], "HARD MODE", "EASY MODE")

def axes(d, x0, y0, x1, y1, xlab, ylab):
    arrow(d, x0, y0, x1, y0); arrow(d, x0, y0, x0, y1)
    d.text(((x0 + x1) / 2, y0 + 46), xlab, font=hand(24), fill=INK, anchor="mm")
    d.text((x0 - 14, (y0 + y1) / 2), ylab, font=hand(24), fill=INK, anchor="rm")

def curve(d, pts, w=4, dash=False):
    for i in range(len(pts) - 1):
        if dash and i % 2: continue
        d.line((*pts[i], *pts[i + 1]), fill=INK, width=w)

def dia_willpower(d, top, h):
    box(d, top, h)
    x0, y0, x1, y1 = 250, top + h - 70, W - 110, top + 40
    axes(d, x0, y0, x1, y1, "time of day", "willpower")
    pts = []
    for i in range(101):
        t = i / 100; x = x0 + 20 + t * (x1 - x0 - 40)
        v = 0.25 + 0.7 * math.exp(-((t - 0.35) / 0.28) ** 2) - 0.12 * t
        pts.append((x, y0 - 20 - v * (y0 - y1 - 60)))
    curve(d, pts)
    for lab, t in (("8 a.m.", 0.05), ("2 p.m.", 0.35), ("8 p.m.", 0.7), ("1 a.m.", 0.97)):
        x = x0 + 20 + t * (x1 - x0 - 40); d.text((x, y0 + 4), lab, font=hand(20), fill=SOFT, anchor="ma")
    px, py = pts[35]; d.ellipse((px - 9, py - 9, px + 9, py + 9), fill=INK)
    d.text((px + 18, py - 44), "decide here", font=hand(28), fill=INK)
    qx, qy = pts[97]; d.ellipse((qx - 9, qy - 9, qx + 9, qy + 9), fill=INK)
    d.text((qx - 30, qy - 120), "protected here", font=hand(28), fill=INK, anchor="ra"); arrow(d, qx - 60, qy - 72, qx - 12, qy - 14, 2)

def dia_wave(d, top, h):
    box(d, top, h)
    x0, y0, x1, y1 = 230, top + h - 70, W - 110, top + 40
    axes(d, x0, y0, x1, y1, "minutes", "urge")
    pts = []
    for i in range(101):
        t = i / 100; x = x0 + 20 + t * (x1 - x0 - 40)
        v = math.exp(-((t - 0.32) / 0.16) ** 2) * 0.9 + 0.05
        pts.append((x, y0 - 10 - v * (y0 - y1 - 50)))
    curve(d, pts)
    for lab, t in (("0", 0.0), ("5", 0.45), ("10", 0.9)):
        x = x0 + 20 + t * (x1 - x0 - 40); d.text((x, y0 + 4), lab, font=hand(20), fill=SOFT, anchor="ma")
    px, py = pts[32]; d.ellipse((px - 9, py - 9, px + 9, py + 9), fill=INK)
    d.text((px + 20, py - 10), "peak: feels endless", font=hand(26), fill=INK)
    qx, qy = pts[85]; d.text((qx, qy - 60), "gone", font=hand(30), fill=INK, anchor="mm")

def dia_loop(d, top, h):
    box(d, top, h)
    cy = top + h / 2
    def node(cx, cy, t, sub=None, cross=False):
        d.rounded_rectangle((cx - 120, cy - 46, cx + 120, cy + 46), 14, outline=INK, width=3)
        d.text((cx, cy - (10 if sub else 0)), t, font=hand(28), fill=INK, anchor="mm")
        if sub: d.text((cx, cy + 22), sub, font=hand(20), fill=SOFT, anchor="mm")
        if cross: d.line((cx - 110, cy + 36, cx + 110, cy - 36), fill=INK, width=4)
    node(200, cy, "CUE", "10 p.m., bed, bored")
    node(540, cy - 100, "OLD HABIT", "scroll, then porn", cross=True)
    node(540, cy + 100, "NEW HABIT", "walk, read, call")
    node(880, cy, "REWARD", "relief, rest")
    arrow(d, 320, cy - 10, 410, cy - 90); arrow(d, 320, cy + 10, 410, cy + 90)
    arrow(d, 670, cy + 90, 760, cy + 10); d.line((670, cy - 90, 760, cy - 10), fill=(160, 160, 160), width=3)

def dia_backdoors(d, top, h):
    box(d, top, h)
    pill(d, W / 2, top + 50, "BACK DOORS TO CLOSE")
    items = ["Reels and Shorts at night", "Image search", "Private tabs", "\"Just one\" account you follow", "Feeds you open \"to relax\""]
    for i, t in enumerate(items):
        y = top + 110 + i * ((h - 140) / 5)
        d.rectangle((200, y, 230, y + 30), outline=INK, width=3)
        d.text((260, y + 16), t, font=hand(30), fill=INK, anchor="lm")

def dia_tell(d, top, h):
    two_cols(d, top, h, ["Heavy", "Hidden", "Repeats", "Shame grows"],
             ["Lighter", "Honest", "Someone checks in", "Shame shrinks"], "KEPT SECRET", "TOLD ONE PERSON")

def dia_slip(d, top, h):
    box(d, top, h)
    x0, y0, x1, y1 = 200, top + h - 70, W - 110, top + 40
    axes(d, x0, y0, x1, y1, "days", "progress")
    pts = []
    for i in range(101):
        t = i / 100; x = x0 + 20 + t * (x1 - x0 - 40)
        v = 0.1 + 0.75 * t - 0.18 * math.exp(-((t - 0.5) / 0.04) ** 2)
        pts.append((x, y0 - 10 - v * (y0 - y1 - 60)))
    curve(d, pts)
    sx, sy = pts[50]; d.ellipse((sx - 9, sy - 9, sx + 9, sy + 9), fill=INK)
    d.text((sx + 16, sy + 4), "one slip", font=hand(26), fill=INK)
    sp = [(sx + i * 9, sy + i * i * 0.18) for i in range(0, 30)]
    curve(d, [p for p in sp if p[1] < y0 - 10], w=3, dash=True)
    d.text((sx + 130, y0 - 60), "\"ruined anyway\" spiral", font=hand(24), fill=SOFT)
    ex, ey = pts[96]; d.text((ex - 10, ey - 50), "keep going", font=hand(28), fill=INK, anchor="ra")

def dia_venn(d, top, h):
    cx, cy, r = W / 2, top + h / 2 + 10, 165
    cs = [(cx, cy - 95, "SLEEP", "deep, on time"), (cx - 115, cy + 75, "FOCUS", "a clear head"), (cx + 115, cy + 75, "CONNECTION", "real people")]
    for x, y, t, s in cs: d.ellipse((x - r, y - r, x + r, y + r), outline=INK, width=3)
    for (x, y, t, s), (dx, dy) in zip(cs, ((0, -95), (-105, 60), (105, 60))):
        d.text((x + dx * 0.55, y + dy * 0.55 - 10), t, font=hand(30), fill=INK, anchor="mm")
        d.text((x + dx * 0.55, y + dy * 0.55 + 24), s, font=hand(20), fill=SOFT, anchor="mm")
    d.text((cx, cy + 12), "YOUR LIFE", font=hand(22), fill=INK, anchor="mm")
    d.text((cx, cy + 36), "BACK", font=hand(22), fill=INK, anchor="mm")

def dia_phone(d, top, h):
    cx, cy = W / 2, top + h / 2
    d.rounded_rectangle((cx - 120, cy - 210, cx + 120, cy + 210), 36, outline=INK, width=5)
    d.rounded_rectangle((cx - 40, cy - 192, cx + 40, cy - 176), 8, fill=INK)
    # shield
    s = [(cx, cy - 100), (cx + 80, cy - 70), (cx + 70, cy + 30), (cx, cy + 90), (cx - 70, cy + 30), (cx - 80, cy - 70)]
    d.line(s + [s[0]], fill=INK, width=6, joint="curve")
    d.line((cx - 30, cy - 5, cx - 5, cy + 22, cx + 38, cy - 30), fill=INK, width=7)
    d.text((cx, cy + 150), "page closed", font=hand(26), fill=SOFT, anchor="mm")
    for ang in range(-60, 61, 30):
        a = math.radians(ang - 90); r1, r2 = 250, 285
        d.line((cx + r1 * math.cos(a), cy - 60 + r1 * math.sin(a), cx + r2 * math.cos(a), cy - 60 + r2 * math.sin(a)), fill=INK, width=3)

def dia_unlure(d, top, h):
    box(d, top, h)
    rows = [("Closes 229,000+ adult sites, searches and pictures", "trick 6"),
            ("Lock it on a good day, so it holds at 2 a.m.", "trick 3"),
            ("A 10-second wait before Reels, Shorts and TikTok", "trick 2"),
            ("Breathe through the urge, right on the block page", "trick 4"),
            ("A new tree for every clean day", "trick 8")]
    for i, (t, k) in enumerate(rows):
        y = top + 60 + i * ((h - 100) / 4)
        check(d, 100, y - 13, True, 26)
        d.text((145, y), t, font=hand(27), fill=INK, anchor="lm")
        d.text((W - 90, y), k, font=hand(22), fill=SOFT, anchor="rm")

# ---------- slides ----------
S = [
 dict(kind="cover", title=["How to", "Quit Porn"], sub="8 tricks that work when willpower doesn't.", dia=dia_phone,
      bold="Save this. You'll want it at 1 a.m."),
 dict(title=["1. Know Your", "Triggers"], sub="Urges rarely come out of nowhere. They come on cue.", dia=dia_triggers,
      bold="Find your hour, and you find your fight.",
      how=["After each urge, write: time, place, mood.", "Look for the pattern after a week.", "Plan for that hour before it comes."],
      use="Seeing your weak spots before they see you."),
 dict(title=["2. Change", "the Room"], sub="Your environment decides more than your willpower does.", dia=dia_room,
      how=["Charge your phone outside the bedroom.", "No screens in bed. Ever.", "Laptop only in shared rooms at night.", "Get up when you can't sleep."],
      use="Late nights, boredom, the 'just checking' moments."),
 dict(title=["3. Block It on", "a Good Day"], sub="Make the decision when you're strong, so it holds when you're not.", dia=dia_willpower,
      how=["Set a blocker in the morning, not at night.", "Lock it, so 1 a.m. you can't undo it.", "Or let a friend keep the unlock code."],
      use="The nights when willpower is gone."),
 dict(title=["4. Surf the", "Urge"], sub="An urge is a wave. It peaks, then it passes.", dia=dia_wave,
      how=["Set a 10-minute timer.", "Breathe slowly: long out-breaths.", "Move: walk, push-ups, cold water.", "Don't argue with the thought. Watch it."],
      use="The hard minutes when it feels endless."),
 dict(title=["5. Replace the", "Ritual"], sub="The habit owns a time slot. Give that slot a new job.", dia=dia_loop,
      how=["Same time, new action.", "Make the new thing easy: book on the pillow.", "Call or text someone instead of scrolling."],
      use="Evenings, weekends, the 'nothing to do' hours."),
 dict(title=["6. Close the", "Back Doors"], sub="Most slips start somewhere that felt 'safe'.", dia=dia_backdoors,
      how=["Unfollow accounts that pull you in.", "Turn off image search and private tabs.", "Delete the apps you open 'to relax' at night."],
      use="The slow slide that starts with 'just scrolling'."),
 dict(title=["7. Tell One", "Person"], sub="Secrets make it heavier. Saying it out loud makes it smaller.", dia=dia_tell,
      how=["Pick one person you trust.", "Say it plainly. No long story needed.", "Ask them to check in once a week."],
      use="Breaking the shame-repeat cycle."),
 dict(title=["8. Treat Slips", "as Data"], sub="One slip doesn't erase your progress. The spiral after it does.", dia=dia_slip,
      how=["No 'today's ruined anyway'.", "Write down: time, place, mood.", "Fix that one moment. Start again today."],
      use="Getting back up fast."),
 dict(kind="big", title=["The Bigger", "Picture"], sub="Quitting isn't about being perfect. It's about getting your life back.", dia=dia_venn,
      bold="Progress, not perfection. Small changes add up."),
 dict(kind="cta", title=["Let Unlure Do", "the Hard Part"], sub="A free blocker that does five of these tricks for you.", dia=dia_unlure,
      bold="Free. No account. Out 1 January.  unlure.app"),
]
N = len(S)

def build(i, s):
    img = paper(); d = ImageDraw.Draw(img)
    # page counter
    c = f"{i + 1:02d}/{N:02d}"; cf = ny(26, 500, 28)
    cw = d.textlength(c, font=cf) + 30
    d.rounded_rectangle((W - 60 - cw, 44, W - 60, 92), 12, outline=INK, width=2)
    d.text((W - 60 - cw / 2, 69), c, font=cf, fill=INK, anchor="mm")
    # title
    tsize = 112
    while max(d.textlength(t, font=ny(tsize, 880, 60)) for t in s["title"]) > W - 140: tsize -= 4
    tf = ny(tsize, 880, 60); y = 120 + tsize
    for t in s["title"]:
        tracked(d, 56, y, t, tf, -3); y += int(tsize * 0.92)
    y -= int(tsize * 0.92) - 18
    sf = ny(36, 420, 28)
    for l in wrap(d, s["sub"], sf, W - 130):
        y += 44; d.text((58, y), l, font=sf, fill=INK, anchor="ls")
    y += 30
    hint = s.get("how")
    dh = 470 if hint else (H - y - 260)
    s["dia"](d, y, dh); y += dh + 24
    if s.get("bold"):
        bf = ny(34, 720, 28)
        for l in wrap(d, s["bold"], bf, W - 130):
            y += 40; d.text((58, y), l, font=bf, fill=INK, anchor="ls")
        y += 14
    if hint:
        d.line((58, y + 10, 128, y + 10), fill=INK, width=3); y += 50
        tracked(d, 58, y, "HOW TO USE IT:", mono(27), 2); y += 12
        bf = mono(25, b"Regular")
        for b in hint:
            y += 36; d.ellipse((62, y - 13, 70, y - 5), fill=INK); d.text((86, y), b, font=bf, fill=INK, anchor="ls")
        y += 46
        tracked(d, 58, y, "USEFUL FOR:", mono(27), 2); y += 36
        d.text((58, y), s["use"], font=mono(24, b"Regular"), fill=INK, anchor="ls")
    # footer
    tracked(d, W / 2 - 80, H - 48, "UNLURE", ny(30, 600, 28), 6)
    sm = "BLOCK PORN. WIN BACK YOUR TIME."; smf = mono(15, b"Regular")
    d.text((W / 2, H - 22), sm, font=smf, fill=SOFT, anchor="ms")
    if i < N - 1: d.text((W - 104, H - 40), "Swipe", font=ny(28, 450, 28), fill=INK, anchor="rs"); arrow(d, W - 94, H - 50, W - 60, H - 50, 3)
    return img

os.makedirs(os.path.join(HERE, "src"), exist_ok=True)
for i, s in enumerate(S):
    build(i, s).save(os.path.join(HERE, f"{i + 1:02d}.png"))
sheet = Image.new("RGB", (6 * 366 + 6, 2 * 456 + 6), (30, 30, 30))
for i in range(N):
    sheet.paste(Image.open(os.path.join(HERE, f"{i + 1:02d}.png")).resize((360, 450)), (6 + (i % 6) * 366, 6 + (i // 6) * 456))
sheet.save(os.path.join(HERE, "src", "_sheet.jpg"), quality=86)
print("ok", N)
