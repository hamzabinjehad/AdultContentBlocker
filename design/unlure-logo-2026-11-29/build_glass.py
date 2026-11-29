"""Unlure logo, round 3 (2026-11-29): the painted brass pot sprout (obj_sprout) under a minimal,
clear glass dome: a faint fill, a thin bright edge, shine streaks, a small gold knob. The owner
asked for "glass and minimalistic".

Run:  python3 design/unlure-logo-2026-11-29/build_glass.py   -> glass/ and glass-logo-directions.png
"""
import os
from PIL import Image, ImageDraw, ImageFilter
import build_painted as bp   # cut, grow, glow, round_mask, POT

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "glass")
S, SS = 1024, 3                       # icon size, supersampling for the drawn glass
GOLD = (231, 198, 132)
BGS = {"onyx": (11, 10, 8), "cream": (243, 236, 224), "green": (14, 24, 11)}

def dome_mask(W, cx, top, bottom, r, scale=1):
    """Filled dome shape (walls + half-circle top) as an L mask."""
    m = Image.new("L", (W, W), 0); d = ImageDraw.Draw(m)
    spring = top + r
    d.rectangle([cx - r, spring, cx + r, bottom], fill=255)
    d.ellipse([cx - r, top, cx + r, top + 2*r], fill=255)
    return m

def glass(W, cx, top, bottom, r, dark=True, knob=True, base=True, globe=False):
    """The glass layer, drawn at W px. Returns RGBA."""
    lay = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    edge_col = (255, 248, 232) if dark else (120, 100, 70)
    # body: a faint fill that is a little stronger near the top, where glass catches light
    if globe:
        body = Image.new("L", (W, W), 0); ImageDraw.Draw(body).ellipse([cx - r, top, cx + r, top + 2*r], fill=255)
    else:
        body = dome_mask(W, cx, top, bottom, r)
    grad = Image.linear_gradient("L").resize((W, W)).point(lambda v: int((255 - v) * (0.11 if dark else 0.16)) + 6)
    fill = Image.new("RGBA", (W, W), edge_col + (0,))
    fill.putalpha(Image.composite(grad, Image.new("L", (W, W), 0), body))
    lay.alpha_composite(fill)
    # edge: the outline of the body, thin, a touch blurred so it reads as a glass rim
    edge = body.filter(ImageFilter.FIND_EDGES).point(lambda v: 255 if v > 40 else 0)
    edge = edge.filter(ImageFilter.MaxFilter(3 * SS // 2 * 2 + 1)).filter(ImageFilter.GaussianBlur(SS * 0.8))
    e = Image.new("RGBA", (W, W), edge_col + (0,)); e.putalpha(edge.point(lambda v: int(v * (0.62 if dark else 0.55))))
    lay.alpha_composite(e)
    # shine: a long streak inside the left wall and a short arc on the upper right
    sh = Image.new("L", (W, W), 0); d = ImageDraw.Draw(sh)
    sw = r * 0.075
    if globe:
        d.arc([cx - r*0.80, top + r*0.20, cx + r*0.80, top + r*1.80], 200, 250, fill=255, width=round(sw))
        d.arc([cx - r*0.80, top + r*0.20, cx + r*0.80, top + r*1.80], 300, 318, fill=255, width=round(sw*0.7))
    else:
        x = cx - r*0.70
        d.rounded_rectangle([x - sw/2, top + r*0.62, x + sw/2, bottom - r*0.45], radius=sw/2, fill=255)
        d.arc([cx - r*0.80, top + r*0.20, cx + r*0.80, top + r*1.80], 292, 322, fill=255, width=round(sw*0.75))
    sh = sh.filter(ImageFilter.GaussianBlur(sw * 0.35))
    s_ = Image.new("RGBA", (W, W), (255, 255, 255, 0)); s_.putalpha(sh.point(lambda v: int(v * (0.55 if dark else 0.7))))
    lay.alpha_composite(s_)
    d = ImageDraw.Draw(lay)
    if base and not globe:
        bw, bh = r * 1.22, r * 0.075
        d.rounded_rectangle([cx - bw, bottom, cx + bw, bottom + bh], radius=bh/2, fill=GOLD + (255,))
    if base and globe:
        bw, bh = r * 0.62, r * 0.075
        yb = top + 2*r + r*0.04
        d.rounded_rectangle([cx - bw, yb, cx + bw, yb + bh], radius=bh/2, fill=GOLD + (255,))
    if knob and not globe:
        kr = r * 0.085
        d.ellipse([cx - kr, top - kr*1.75, cx + kr, top + kr*0.25], fill=GOLD + (255,))
        hr = kr * 0.38
        d.ellipse([cx - kr*0.45 - hr, top - kr*1.2 - hr, cx - kr*0.45 + hr, top - kr*1.2 + hr], fill=(255, 240, 205, 200))
    return lay

def icon(bg="onyx", scale=1.0, knob=True, base=True, globe=False, drop=0.0, lit=True):
    dark = bg != "cream"
    img = Image.new("RGBA", (S, S), BGS[bg] + (255,))
    if dark and lit:
        img.alpha_composite(bp.glow(S, (S/2, S*0.46), S*0.34, GOLD, 60))
    # geometry at 1024, before supersampling
    r = 250 * scale
    if globe:
        top, bottom = S/2 - r - 24*scale, None
        cx = S/2
    else:
        h = 610 * scale
        top = (S - h) / 2 + 40 * scale + drop
        bottom = top + h
        cx = S/2
    # the pot
    pot = bp.cut(bp.POT)
    pw = round((330 if not globe else 300) * scale)
    art = bp.grow(pot, pw)
    floor = (bottom - 6*scale) if not globe else (top + 2*r - 44*scale)
    sh = Image.new("L", (S, S), 0)
    ImageDraw.Draw(sh).ellipse([cx - pw*0.42, floor - pw*0.05, cx + pw*0.42, floor + pw*0.05], fill=120 if dark else 70)
    sh = sh.filter(ImageFilter.GaussianBlur(pw * 0.05))
    sl = Image.new("RGBA", (S, S), (0, 0, 0, 0)); sl.putalpha(sh); img.alpha_composite(sl)
    img.alpha_composite(art, (round(cx - art.width/2), round(floor - art.height)))
    # the glass, drawn big then shrunk for clean edges
    W = S * SS
    g = glass(W, cx*SS, top*SS, (bottom or 0)*SS, r*SS, dark=dark, knob=knob, base=base, globe=globe)
    img.alpha_composite(g.resize((S, S), Image.LANCZOS))
    return img

if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    icons = [
        ("1-clear-dome", "Clear dome, gold knob and base", icon("onyx")),
        ("2-cream", "The same on warm cream", icon("cream")),
        ("3-green", "The same on deep green", icon("green")),
        ("4-pure", "Only the glass, no knob or base", icon("onyx", knob=False, base=False)),
        ("5-globe", "Round glass globe", icon("onyx", globe=True)),
        ("6-big", "Bigger, for small sizes", icon("onyx", scale=1.22, drop=-20)),
    ]
    for key, _, im in icons:
        im.convert("RGB").save(os.path.join(OUT, f"unlure-icon-glass-{key}.png"))

    # wordmark: icon 1 without its square, next to the traced Fraunces word
    import build_logo as bl
    H = 600
    tile = icon("onyx", lit=False).convert("RGB").crop((S*0.18, S*0.08, S*0.82, S*0.92)).resize((round(H*0.64/0.84), H), Image.LANCZOS)
    tx = tile.width + 10
    sx = (H*0.27) / max(p[1] for c in bl.word_contours("l")[0] for p in c)
    Wd = round(tx + bl.adv*sx + 90)
    lock = Image.new("RGBA", (Wd, H), BGS["onyx"] + (255,))
    lock.paste(tile, (0, 0))
    bl.draw_contours(lock, bl.contours, (243, 236, 224), sx, tx, H*0.835)
    lock.convert("RGB").save(os.path.join(OUT, "unlure-wordmark-glass.png"))

    # review sheet
    T, GAP, cols = 300, 26, 3
    rows = (len(icons) + cols - 1) // cols
    sw = cols*(T + GAP) + GAP + 300
    wm = Image.open(os.path.join(OUT, "unlure-wordmark-glass.png"))
    wm = wm.resize((sw - 2*GAP, round(wm.height*(sw - 2*GAP)/wm.width)), Image.LANCZOS)
    grid_h = 30 + rows*(T + 150)
    sheet = Image.new("RGB", (sw, grid_h + 40 + wm.height + 30), (226, 220, 208))
    d = ImageDraw.Draw(sheet)
    for i, (key, label, im) in enumerate(icons):
        x, y = GAP + (i % cols)*(T + GAP + 100), 30 + (i // cols)*(T + 150)
        sheet.paste(im.convert("RGB").resize((T, T), Image.LANCZOS), (x, y), bp.round_mask(T, 68))
        c = im.convert("RGB").resize((96, 96), Image.LANCZOS)
        cm = Image.new("L", (96, 96), 0); ImageDraw.Draw(cm).ellipse([0, 0, 95, 95], fill=255)
        sheet.paste(c, (x, y + T + 14), cm)
        sheet.paste(im.convert("RGB").resize((32, 32), Image.LANCZOS), (x + 112, y + T + 46))
        d.text((x + 160, y + T + 40), f"{i + 1}. {label}", fill=(40, 32, 20))
    d.text((GAP, grid_h + 14), "7. Wordmark", fill=(40, 32, 20))
    sheet.paste(wm, (GAP, grid_h + 40))
    sheet.save(os.path.join(HERE, "glass-logo-directions.png"))
    print("ok")
