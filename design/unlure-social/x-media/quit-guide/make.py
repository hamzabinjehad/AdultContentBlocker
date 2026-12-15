# "How to quit porn" saved-guide carousel, v2 (9 Dec 2026).
# Format of @rizvi_coder's "psychological tricks" post: cream paper, bold serif title, one idea,
# drawn diagram, TRY THIS, HELPS WITH, footer. v2: 12 tricks, new diagrams, plainer writing.
# Everything is drawn here (no AI pictures). Run: python3 make.py   (v1 is in src/v1)
from PIL import Image, ImageDraw, ImageFont
import os, random, math
HERE = os.path.dirname(os.path.abspath(__file__))
W, H = 1080, 1350
BG, INK, SOFT, LIGHT = (245, 241, 231), (20, 20, 20), (85, 85, 85), (205, 199, 186)
NY, MONO, HAND = "/System/Library/Fonts/NewYork.ttf", "/System/Library/Fonts/SFNSMono.ttf", "/System/Library/Fonts/Noteworthy.ttc"

def ny(size, weight, opsz=60):
    f = ImageFont.truetype(NY, size); f.set_variation_by_axes([opsz, weight, 0]); return f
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

def pill(d, cx, cy, text, size=26, pad=18):
    f = hand(size); w = d.textlength(text, font=f) + pad * 2
    d.rounded_rectangle((cx - w / 2, cy - 24, cx + w / 2, cy + 24), 10, outline=INK, width=3, fill=BG)
    d.text((cx, cy + 2), text, font=f, fill=INK, anchor="mm")

def arrow(d, x1, y1, x2, y2, w=3, col=INK):
    d.line((x1, y1, x2, y2), fill=col, width=w)
    a = math.atan2(y2 - y1, x2 - x1)
    for s in (-0.45, 0.45):
        d.line((x2, y2, x2 - 18 * math.cos(a + s), y2 - 18 * math.sin(a + s)), fill=col, width=w)

def dashed(d, x1, y1, x2, y2, w=3, seg=14):
    L = math.hypot(x2 - x1, y2 - y1); n = int(L // seg)
    for i in range(0, n, 2):
        a, b = i / n, min(1, (i + 1) / n)
        d.line((x1 + (x2 - x1) * a, y1 + (y2 - y1) * a, x1 + (x2 - x1) * b, y1 + (y2 - y1) * b), fill=INK, width=w)

def mark(d, x, y, ok=True, size=24):
    d.ellipse((x, y, x + size, y + size), outline=INK, width=2)
    if ok: d.line((x + 5, y + 12, x + 10, y + 17, x + 19, y + 6), fill=INK, width=3)
    else: d.line((x + 7, y + 7, x + 17, y + 17), fill=INK, width=2); d.line((x + 17, y + 7, x + 7, y + 17), fill=INK, width=2)

def box(d, top, h): d.rounded_rectangle((60, top, W - 60, top + h), 16, outline=INK, width=2)

def axes(d, x0, y0, x1, y1, xlab, ylab):
    arrow(d, x0, y0, x1, y0); arrow(d, x0, y0, x0, y1)
    d.text(((x0 + x1) / 2, y0 + 48), xlab, font=hand(24), fill=INK, anchor="mm")
    d.text((x0 - 14, (y0 + y1) / 2), ylab, font=hand(24), fill=INK, anchor="rm")

def curve(d, pts, w=4):
    for i in range(len(pts) - 1): d.line((*pts[i], *pts[i + 1]), fill=INK, width=w)

def phone(d, x, y, w, h, r=22, lw=4):
    d.rounded_rectangle((x, y, x + w, y + h), r, outline=INK, width=lw, fill=BG)
    d.rounded_rectangle((x + w / 2 - w * 0.16, y + 10, x + w / 2 + w * 0.16, y + 20), 5, fill=INK)

# ---------------- diagrams ----------------
def dia_contents(d, top, h):
    box(d, top, h)
    items = [s["title"] for s in S[1:13]]
    f = hand(27)
    for i, t in enumerate(items):
        col, row = i // 6, i % 6
        x = 100 + col * 460; y = top + 58 + row * ((h - 100) / 5.2)
        d.text((x, y), f"{i + 1:>2}", font=mono(24), fill=SOFT, anchor="lm")
        d.text((x + 46, y), " ".join(t).replace("’", "'"), font=f, fill=INK, anchor="lm")

def dia_heatmap(d, top, h):
    box(d, top, h)
    days = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"]
    parts = ["morning", "afternoon", "evening", "late"]
    gx, gy, cw, ch = 300, top + 70, 92, (h - 150) / 4
    for j, p in enumerate(parts): d.text((gx - 20, gy + j * ch + ch / 2), p, font=hand(24), fill=INK, anchor="rm")
    for i, dname in enumerate(days): d.text((gx + i * cw + cw / 2, top + 40), dname, font=hand(22), fill=INK, anchor="mm")
    hot = {(4, 2): 3, (4, 3): 4, (5, 3): 4, (6, 2): 2, (1, 3): 2, (2, 3): 3, (5, 1): 1, (0, 2): 1, (3, 3): 2, (6, 3): 3}
    for i in range(7):
        for j in range(4):
            x, y = gx + i * cw, gy + j * ch
            d.rectangle((x + 4, y + 4, x + cw - 4, y + ch - 4), outline=LIGHT, width=2)
            n = hot.get((i, j), 0)
            for k in range(n):
                cx = x + cw / 2 + (-14 if k % 2 == 0 else 14); cy = y + ch / 2 + ((-11 if k < 2 else 11) if n > 2 else 0)
                d.ellipse((cx - 7, cy - 7, cx + 7, cy + 7), fill=INK)
    d.text((W - 90, top + h - 28), "one dot = one urge", font=hand(22), fill=SOFT, anchor="rm")

def dia_room(d, top, h):
    box(d, top, h)
    rx0, ry0, rx1, ry1 = 140, top + 50, 760, top + h - 50
    d.rectangle((rx0, ry0, rx1, ry1), outline=INK, width=4)
    d.line((rx1, ry0 + 120, rx1, ry0 + 230), fill=BG, width=8)            # doorway gap
    d.rectangle((rx0 + 30, ry1 - 210, rx0 + 230, ry1 - 30), outline=INK, width=3)   # bed
    d.rectangle((rx0 + 40, ry1 - 200, rx0 + 220, ry1 - 160), outline=INK, width=2)  # pillow
    d.text((rx0 + 130, ry1 - 100), "bed", font=hand(26), fill=INK, anchor="mm")
    d.rectangle((rx0 + 360, ry0 + 20, rx1 - 30, ry0 + 100), outline=INK, width=3)
    d.text(((rx0 + 360 + rx1 - 30) / 2, ry0 + 60), "desk", font=hand(24), fill=INK, anchor="mm")
    phone(d, rx1 + 60, ry0 + 140, 54, 92, 12, 3)
    d.text((rx1 + 87, ry0 + 260), "charger", font=hand(22), fill=INK, anchor="mm")
    d.text((rx1 + 87, ry0 + 290), "by the door", font=hand(22), fill=SOFT, anchor="mm")
    dashed(d, rx0 + 240, ry1 - 120, rx1 + 50, ry0 + 200)
    d.text(((rx0 + rx1) / 2 + 70, (ry1 + ry0) / 2 + 95), "out of arm's reach", font=hand(26), fill=INK, anchor="mm")

def dia_steps(d, top, h):
    box(d, top, h)
    steps = ["unlock", "find the app", "log in again", "wait 10 seconds", "still want it?"]
    n = len(steps); sw = (W - 220) / n; sh = (h - 120) / n
    for i, t in enumerate(steps):
        x0 = 110 + i * sw; y0 = top + h - 50 - (i + 1) * sh
        d.rectangle((x0, y0, x0 + sw, top + h - 50), outline=INK, width=3)
        lines = wrap(d, t, hand(24), sw - 16)
        for k, l in enumerate(lines): d.text((x0 + sw / 2, y0 + 28 + k * 28), l, font=hand(24), fill=INK, anchor="mm")
    d.text((140, top + 50), "every step = a chance to stop", font=hand(28), fill=INK, anchor="lm")

def dia_contract(d, top, h):
    box(d, top, h)
    cx0, cy0, cx1, cy1 = 170, top + 30, W - 170, top + h - 30
    d.rectangle((cx0, cy0, cx1, cy1), outline=INK, width=3)
    d.text(((cx0 + cx1) / 2, cy0 + 44), "AGREEMENT", font=ny(32, 800, 28), fill=INK, anchor="mm")
    d.text(((cx0 + cx1) / 2, cy0 + 82), "between calm me and tempted me", font=hand(24), fill=SOFT, anchor="mm")
    rules = ["1. Adult sites stay blocked.", "2. Settings stay locked until Sunday.", "3. Phone sleeps outside the bedroom."]
    for i, r in enumerate(rules): d.text((cx0 + 40, cy0 + 150 + i * 52), r, font=hand(28), fill=INK, anchor="lm")
    d.line((cx0 + 40, cy1 - 60, cx0 + 330, cy1 - 60), fill=INK, width=2)
    d.text((cx0 + 40, cy1 - 36), "signed: calm me", font=hand(22), fill=SOFT, anchor="lm")
    d.text((cx1 - 40, cy1 - 75), "no changes", font=hand(26), fill=INK, anchor="rm")
    d.text((cx1 - 40, cy1 - 45), "on bad days", font=hand(26), fill=INK, anchor="rm")

def dia_wave(d, top, h):
    box(d, top, h)
    x0, y0, x1, y1 = 230, top + h - 80, W - 110, top + 40
    axes(d, x0, y0, x1, y1, "minutes", "urge")
    pts = []
    for i in range(101):
        t = i / 100; x = x0 + 20 + t * (x1 - x0 - 40)
        v = math.exp(-((t - 0.3) / 0.17) ** 2) * 0.9 + 0.05
        pts.append((x, y0 - 10 - v * (y0 - y1 - 50)))
    curve(d, pts)
    px, py = pts[30]; d.ellipse((px - 9, py - 9, px + 9, py + 9), fill=INK)
    d.text((px + 40, py + 30), "the peak feels permanent", font=hand(26), fill=INK)
    d.text((pts[8][0], pts[8][1] - 40), "it starts", font=hand(24), fill=SOFT, anchor="mm")
    d.text((pts[80][0], pts[80][1] - 50), "and then it fades", font=hand(26), fill=INK, anchor="mm")

def dia_body(d, top, h):
    box(d, top, h)
    cards = [("cold water", "on your face"), ("20 push-ups", "right now"), ("walk outside", "no phone"), ("shower", "and get dressed")]
    cw, ch = (W - 180) / 2, (h - 90) / 2
    for i, (t, s) in enumerate(cards):
        x0 = 90 + (i % 2) * (cw + 20); y0 = top + 30 + (i // 2) * (ch + 30)
        d.rounded_rectangle((x0, y0, x0 + cw, y0 + ch), 14, outline=INK, width=3)
        ix, iy = x0 + 70, y0 + ch / 2
        if i == 0:
            for k in range(3): d.ellipse((ix - 18 + k * 20, iy - 30 + (k % 2) * 30, ix - 4 + k * 20, iy - 10 + (k % 2) * 30), outline=INK, width=3)
        elif i == 1:
            d.line((ix - 40, iy + 20, ix + 40, iy + 20), fill=INK, width=4); d.line((ix - 30, iy - 10, ix + 30, iy - 10), fill=INK, width=4)
            d.line((ix - 30, iy - 10, ix - 30, iy + 20), fill=INK, width=4); d.line((ix + 30, iy - 10, ix + 30, iy + 20), fill=INK, width=4)
        elif i == 2:
            for k in range(3): d.ellipse((ix - 30 + k * 22, iy + 10 - k * 18, ix - 16 + k * 22, iy + 30 - k * 18), fill=INK)
        else:
            for k in range(4): d.line((ix - 30 + k * 18, iy - 30, ix - 36 + k * 18, iy + 30), fill=INK, width=3)
        d.text((x0 + 140, iy - 14), t, font=hand(32), fill=INK, anchor="lm")
        d.text((x0 + 140, iy + 22), s, font=hand(22), fill=SOFT, anchor="lm")

def dia_loop(d, top, h):
    box(d, top, h)
    cy = top + h / 2
    def node(cx, cy, t, sub, cross=False):
        d.rounded_rectangle((cx - 125, cy - 48, cx + 125, cy + 48), 14, outline=INK, width=3, fill=BG)
        d.text((cx, cy - 12), t, font=hand(28), fill=INK, anchor="mm")
        d.text((cx, cy + 22), sub, font=hand(20), fill=SOFT, anchor="mm")
        if cross: d.line((cx - 115, cy + 38, cx + 115, cy - 38), fill=INK, width=4)
    node(200, cy, "SAME CUE", "evening, home, bored")
    node(540, cy - 105, "OLD HABIT", "scrolling, then porn", cross=True)
    node(540, cy + 105, "NEW HABIT", "gym, call, book, cook")
    node(880, cy, "REWARD", "you still unwind")
    arrow(d, 325, cy - 12, 412, cy - 92); arrow(d, 325, cy + 12, 412, cy + 92)
    arrow(d, 668, cy + 92, 755, cy + 12); d.line((668, cy - 92, 755, cy - 12), fill=LIGHT, width=3)

def dia_feed(d, top, h):
    box(d, top, h)
    for k, (lab, rows, bad) in enumerate((("BEFORE", ["thirst traps", "outrage", "\"just one more\"", "suggested for you"], True),
                                          ("AFTER", ["training videos", "books", "friends", "things you're learning"], False))):
        x = 190 + k * 420; y = top + 50; pw, ph = 280, h - 100
        phone(d, x, y, pw, ph, 30, 4)
        d.text((x + pw / 2, y + 52), lab, font=hand(28), fill=INK, anchor="mm")
        for i, r in enumerate(rows):
            ry = y + 90 + i * ((ph - 120) / 4)
            d.rounded_rectangle((x + 22, ry, x + pw - 22, ry + 54), 8, outline=INK, width=2)
            mark(d, x + 32, ry + 15, not bad, 22)
            d.text((x + 66, ry + 27), r, font=hand(21), fill=INK, anchor="lm")
    arrow(d, 490, top + h / 2, 600, top + h / 2, 4)

def dia_words(d, top, h):
    box(d, top, h)
    def bubble(cx, cy, text, sub, strike=False):
        w, hh = 360, 120
        d.rounded_rectangle((cx - w / 2, cy - hh / 2, cx + w / 2, cy + hh / 2), 40, outline=INK, width=3, fill=BG)
        d.polygon([(cx - 60, cy + hh / 2 - 2), (cx - 90, cy + hh / 2 + 40), (cx - 20, cy + hh / 2 - 2)], fill=BG, outline=INK)
        d.line((cx - 58, cy + hh / 2, cx - 22, cy + hh / 2), fill=BG, width=4)
        d.text((cx, cy), text, font=hand(34), fill=INK, anchor="mm")
        if strike: d.line((cx - 150, cy + 4, cx + 150, cy - 4), fill=INK, width=4)
        d.text((cx, cy + hh / 2 + 70), sub, font=hand(24), fill=SOFT, anchor="mm")
    bubble(300, top + 150, "\"I can't.\"", "sounds like someone else's rule", strike=True)
    bubble(780, top + 150, "\"I don't.\"", "sounds like who you are")
    d.text((W / 2, top + h - 40), "Patrick & Hagtvedt, Journal of Consumer Research, 2012", font=mono(18, b"Regular"), fill=SOFT, anchor="mm")

def two_cols(d, top, h, left, right, lt, rt):
    box(d, top, h); d.line((W / 2, top + 24, W / 2, top + h - 24), fill=INK, width=2)
    for cx, title, rows, ok in ((W / 4 + 30, lt, left, False), (3 * W / 4 - 30, rt, right, True)):
        pill(d, cx, top + 55, title)
        for i, r in enumerate(rows):
            y = top + 130 + i * ((h - 170) / len(rows))
            mark(d, cx - 190, y - 12, ok)
            d.text((cx - 152, y), r, font=hand(28), fill=INK, anchor="lm")

def dia_tell(d, top, h):
    two_cols(d, top, h, ["Feels heavier", "Easy to hide", "Easy to repeat", "No one notices"],
             ["Feels lighter", "Someone asks", "You plan together", "Harder to drift"], "KEPT SECRET", "TOLD ONE PERSON")

def dia_ifthen(d, top, h):
    box(d, top, h)
    cx0, cy0, cx1, cy1 = 150, top + 30, W - 150, top + h - 30
    d.rectangle((cx0, cy0, cx1, cy1), outline=INK, width=3)
    for k in range(6): d.line((cx0 + 20, cy0 + 130 + k * 50, cx1 - 20, cy0 + 130 + k * 50), fill=LIGHT, width=2)
    d.line((cx0 + 70, cy0 + 10, cx0 + 70, cy1 - 10), fill=(200, 120, 110), width=2)
    d.text((cx0 + 90, cy0 + 60), "IF I SLIP, THEN I WILL:", font=hand(32), fill=INK, anchor="lm")
    plan = ["1. write down what led up to it", "2. get out of the room for a walk", "3. text the person who knows", "4. start again today, not Monday"]
    for i, p in enumerate(plan): d.text((cx0 + 90, cy0 + 120 + i * 50), p, font=hand(28), fill=INK, anchor="lm")

def dia_gains(d, top, h):
    box(d, top, h)
    x0, y0 = 170, top + h - 80
    groups = [("sleep", [3, 4, 6, 7]), ("energy", [3, 5, 6, 8]), ("focus", [2, 4, 5, 7])]
    gw = (W - 300) / 3
    for g, (name, vals) in enumerate(groups):
        gx = x0 + g * gw
        for k, v in enumerate(vals):
            bx = gx + k * 46; bh = v * (h - 170) / 9
            d.rectangle((bx, y0 - bh, bx + 34, y0), outline=INK, width=3, fill=(BG if k < 3 else LIGHT))
        d.text((gx + 85, y0 + 34), name, font=hand(28), fill=INK, anchor="mm")
    d.line((x0 - 20, y0, W - 120, y0), fill=INK, width=3)
    d.text((W - 110, top + 50), "week 1 to week 4", font=hand(24), fill=SOFT, anchor="rm")
    d.text((x0 - 10, top + 50), "rate it 1–10 every day", font=hand(26), fill=INK, anchor="lm")

def dia_venn(d, top, h):
    cx, cy, r = W / 2, top + h / 2 + 10, 165
    cs = [(cx, cy - 95, "ENERGY", "you wake up rested"), (cx - 115, cy + 75, "FOCUS", "you finish things"), (cx + 115, cy + 75, "CONFIDENCE", "you look people in the eye")]
    for x, y, t, s in cs: d.ellipse((x - r, y - r, x + r, y + r), outline=INK, width=3)
    for (x, y, t, s), (dx, dy) in zip(cs, ((0, -95), (-105, 60), (105, 60))):
        d.text((x + dx * 0.55, y + dy * 0.55 - 12), t, font=hand(30), fill=INK, anchor="mm")
        for k, l in enumerate(wrap(d, s, hand(19), 150)):
            d.text((x + dx * 0.55, y + dy * 0.55 + 18 + k * 22), l, font=hand(19), fill=SOFT, anchor="mm")
    d.text((cx, cy + 22), "you", font=hand(30), fill=INK, anchor="mm")

def dia_phone(d, top, h):
    cx, cy = W / 2, top + h / 2
    phone(d, cx - 120, cy - 210, 240, 420, 36, 5)
    s = [(cx, cy - 100), (cx + 80, cy - 70), (cx + 70, cy + 30), (cx, cy + 90), (cx - 70, cy + 30), (cx - 80, cy - 70)]
    d.line(s + [s[0]], fill=INK, width=6, joint="curve")
    d.line((cx - 30, cy - 5, cx - 5, cy + 22, cx + 38, cy - 30), fill=INK, width=7)
    d.text((cx, cy + 150), "page closed", font=hand(26), fill=SOFT, anchor="mm")

def dia_unlure(d, top, h):
    box(d, top, h)
    rows = [("Blocks 229,000+ adult sites, searches and pictures", "2, 3"),
            ("Lock your settings so a bad day can't undo them", "4"),
            ("A 10-second wait before Reels, Shorts and TikTok", "3"),
            ("A breathing exercise right on the block page", "5"),
            ("A new tree for every clean day", "12")]
    for i, (t, k) in enumerate(rows):
        y = top + 62 + i * ((h - 110) / 4)
        mark(d, 96, y - 13, True, 28)
        d.text((142, y), t, font=hand(27), fill=INK, anchor="lm")
        d.text((W - 90, y), "#" + k, font=hand(22), fill=SOFT, anchor="rm")

# ---------------- slides ----------------
S = [
 dict(kind="cover", title=["How to", "Quit Porn"], sub="12 things that actually help. Save this so you can come back to it.", dia=dia_contents),
 dict(title=["Find Your", "Pattern"], sub="For one week, note every urge: the time, where you were, and how you felt.", dia=dia_heatmap,
      bold="Most people find two or three moments that cause almost all of it.",
      how=["Keep it in your notes app, one line each.", "Write it down even when you don't give in.", "After seven days, circle what repeats."],
      use="Knowing which moments to prepare for."),
 dict(title=["Get the Phone", "Out of Reach"], sub="A phone across the room is a lot easier to ignore than one in your hand.", dia=dia_room,
      how=["Charge it outside the bedroom.", "Buy a cheap alarm clock.", "Put it in a drawer while you work."],
      use="Bedtime, lazy mornings, long weekends."),
 dict(title=["Add", "Friction"], sub="Every extra step between you and the screen is another chance to change your mind.", dia=dia_steps,
      how=["Log out of the apps you slip on.", "Move them off your home screen.", "Use a blocker that makes you wait."],
      use="Catching autopilot before it starts."),
 dict(title=["Set Rules While", "You're Calm"], sub="Decide your limits on a good day, then lock them so a bad day can't renegotiate.", dia=dia_contract,
      how=["Write your rules down.", "Lock your blocker settings.", "Give the unlock code to someone else."],
      use="The moments you start bargaining with yourself."),
 dict(title=["Ride the", "Wave"], sub="Urges rise, peak and fade. You don't have to win the fight, only outlast it.", dia=dia_wave,
      how=["Set a 15-minute timer.", "Breathe out longer than you breathe in.", "Notice the urge without obeying it."],
      use="When it feels like it will never pass."),
 dict(title=["Change Your", "State"], sub="Urges live in your body as much as your head. Move the body and the urge often moves with it.", dia=dia_body,
      how=["Stand up first. The rest gets easier.", "Leave the room you're in.", "Pick one go-to move and always use it."],
      use="Restless, wired, can't-sit-still moments."),
 dict(title=["Fill the", "Gap"], sub="A habit holds on to its time slot. Give that slot something else to do.", dia=dia_loop,
      how=["Keep the cue, change what you do next.", "Pick something easy to start.", "Get it ready before you need it."],
      use="Empty evenings and slow weekends."),
 dict(title=["Clean Up", "Your Feed"], sub="Your feed learns from what you look at. Teach it who you are now.", dia=dia_feed,
      how=["Unfollow accounts that pull you back.", "Tap 'not interested', every time.", "Follow people who make you want to do things."],
      use="The slow slide that starts with scrolling."),
 dict(title=["Say “I Don't”,", "Not “I Can't”"], sub="In one study, people who told themselves \"I don't\" stuck to their goals more often than people who said \"I can't\".", dia=dia_words,
      how=["Say it out loud, even when you're alone.", "Use it with friends too.", "Let it become part of how you see yourself."],
      use="Turning a rule into who you are."),
 dict(title=["Tell Someone", "You Trust"], sub="Carrying it alone makes it heavier. One honest conversation takes a lot of the weight off.", dia=dia_tell,
      how=["One person is enough.", "Keep it short: \"I'm trying to quit. Check in on me?\"", "Agree on one check-in a week."],
      use="Breaking the hide-and-repeat cycle."),
 dict(title=["Plan for", "a Slip"], sub="Decide now what you'll do if it happens, so one bad day doesn't turn into a bad week.", dia=dia_ifthen,
      how=["Write the plan before you need it.", "Skip the self-punishment.", "Look at what led up to it, not only the moment."],
      use="Getting back on track the same day."),
 dict(title=["Track What You", "Get Back"], sub="Counting days is fine. Counting what gets better keeps you going.", dia=dia_gains,
      how=["Rate sleep, energy and focus each day.", "Write down the hours you got back.", "Read it on the hard days."],
      use="Remembering why you started."),
 dict(kind="big", title=["The Bigger", "Picture"], sub="Nobody does this perfectly. What matters is which way you keep heading.", dia=dia_venn,
      bold="Small steps, repeated, beat one big promise."),
 dict(kind="cta", title=["Want Help", "With This?"], sub="Unlure is a blocker that handles several of these for you.", dia=dia_unlure,
      bold="Out 1 January.  unlure.app"),
]
N = len(S)

def build(i, s):
    img = paper(); d = ImageDraw.Draw(img)
    c = f"{i + 1:02d}/{N:02d}"; cf = ny(26, 500, 28)
    cw = d.textlength(c, font=cf) + 30
    d.rounded_rectangle((W - 60 - cw, 44, W - 60, 92), 12, outline=INK, width=2)
    d.text((W - 60 - cw / 2, 69), c, font=cf, fill=INK, anchor="mm")
    title = list(s["title"])
    if 1 <= i <= 12: title[0] = f"{i}. " + title[0]
    tsize = 112
    while max(d.textlength(t, font=ny(tsize, 880)) for t in title) > W - 140: tsize -= 4
    tf = ny(tsize, 880); y = 120 + tsize
    for t in title: tracked(d, 56, y, t, tf, -3); y += int(tsize * 0.92)
    y -= int(tsize * 0.92) - 18
    sf = ny(35, 420, 28)
    for l in wrap(d, s["sub"], sf, W - 130): y += 44; d.text((58, y), l, font=sf, fill=INK, anchor="ls")
    y += 30
    how = s.get("how")
    bold_h = 0
    if s.get("bold"): bold_h = 44 * len(wrap(d, s["bold"], ny(33, 720, 28), W - 130)) + 16
    if how:
        how_h = 50 + 12 + 38 * len(how) + 46 + 36
        dh = H - 110 - y - 24 - bold_h - how_h - 20
    else:
        dh = H - 110 - y - 24 - bold_h - 20
    s["dia"](d, y, dh); y += dh + 24
    if s.get("bold"):
        bf = ny(33, 720, 28)
        for l in wrap(d, s["bold"], bf, W - 130): y += 40; d.text((58, y), l, font=bf, fill=INK, anchor="ls")
        y += 16
    if how:
        d.line((58, y + 10, 128, y + 10), fill=INK, width=3); y += 50
        tracked(d, 58, y, "TRY THIS:", mono(27), 2); y += 12
        bf = mono(25, b"Regular")
        for b in how: y += 38; d.ellipse((62, y - 13, 70, y - 5), fill=INK); d.text((86, y), b, font=bf, fill=INK, anchor="ls")
        y += 46
        tracked(d, 58, y, "HELPS WITH:", mono(27), 2); y += 36
        d.text((58, y), s["use"], font=mono(24, b"Regular"), fill=INK, anchor="ls")
    tracked(d, W / 2 - 80, H - 48, "UNLURE", ny(30, 600, 28), 6)
    d.text((W / 2, H - 22), "BLOCK PORN. WIN BACK YOUR TIME.", font=mono(15, b"Regular"), fill=SOFT, anchor="ms")
    if i < N - 1:
        d.text((W - 104, H - 40), "Swipe", font=ny(28, 450, 28), fill=INK, anchor="rs"); arrow(d, W - 94, H - 50, W - 60, H - 50, 3)
    return img

os.makedirs(os.path.join(HERE, "src"), exist_ok=True)
for i, s in enumerate(S): build(i, s).save(os.path.join(HERE, f"{i + 1:02d}.png"))
cols = 5; rows = math.ceil(N / cols)
sheet = Image.new("RGB", (cols * 366 + 6, rows * 456 + 6), (30, 30, 30))
for i in range(N):
    sheet.paste(Image.open(os.path.join(HERE, f"{i + 1:02d}.png")).resize((360, 450)), (6 + (i % cols) * 366, 6 + (i // cols) * 456))
sheet.save(os.path.join(HERE, "src", "_sheet.jpg"), quality=86)
print("ok", N)
