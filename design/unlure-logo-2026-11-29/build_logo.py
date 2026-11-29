"""Builds the Unlure logo files (mark 3 "cut-out sprout" and mark 12 "wordmark") as SVG and PNG.

The mark is drawn on a 100 x 100 grid: a solid dome with a knob and a base bar, and the sprout cut
out of the dome so it shows whatever is behind it. The wordmark sets "unlure" in Fraunces SemiBold
(the site's headline font, website-unlure/public/fonts/display-semibold.ttf) as outlines, so the
files never depend on an installed font.

Run:  python3 design/unlure-logo-2026-11-29/build_logo.py
"""
import math, os
from fontTools.ttLib import TTFont
from fontTools.pens.recordingPen import RecordingPen
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "final")
FONT = os.path.join(HERE, "../../website-unlure/public/fonts/display-semibold.ttf")
GOLD, ONYX, INK, CREAM = "#e7c684", "#0b0a08", "#1d170c", "#f3ece0"
SS = 4  # supersampling for the PNGs

# ---------- the mark, on a 100 x 100 grid ----------
DOME_D = "M28 78V50A22 22 0 0 1 72 50V78Z"
KNOB = (50, 22.5, 3.5)
BASE = (22, 81, 78, 86, 2.5)                       # x0 y0 x1 y1 radius
STEM = (50, 56, 76, 1.75)                          # x, y top, y bottom, half width
LEAF_R = [(50, 60), (50, 52), (56, 48), (62, 48), (62, 55), (57, 60), (50, 60)]
LEAF_L = [(50, 66), (50, 60), (45, 57), (40, 57), (40, 62), (44, 66), (50, 66)]
MARK_BOX = (22, 19, 78, 86)                        # what the mark covers

def leaf_d(p):
    (a, b, c, d, e, f, g) = p
    return f"M{a[0]} {a[1]}C{b[0]} {b[1]} {c[0]} {c[1]} {d[0]} {d[1]}C{e[0]} {e[1]} {f[0]} {f[1]} {g[0]} {g[1]}Z"

def mark_svg_group(color, uid):
    """SVG for the mark in mark units; the sprout is a real hole (mask), not painted over."""
    x, yt, yb, hw = STEM
    return (f'<mask id="{uid}" maskUnits="userSpaceOnUse" x="0" y="0" width="100" height="100">'
            f'<path d="{DOME_D}" fill="#fff"/>'
            f'<path d="M{x} {yt}V{yb}" stroke="#000" stroke-width="{hw*2}" stroke-linecap="round"/>'
            f'<path d="{leaf_d(LEAF_R)}" fill="#000"/><path d="{leaf_d(LEAF_L)}" fill="#000"/></mask>'
            f'<g fill="{color}"><path d="{DOME_D}" mask="url(#{uid})"/>'
            f'<circle cx="{KNOB[0]}" cy="{KNOB[1]}" r="{KNOB[2]}"/>'
            f'<rect x="{BASE[0]}" y="{BASE[1]}" width="{BASE[2]-BASE[0]}" height="{BASE[3]-BASE[1]}" rx="{BASE[4]}"/></g>')

# ---------- flattening helpers for the PNGs ----------
def cubic(p0, p1, p2, p3, n=24):
    out = []
    for i in range(1, n + 1):
        t = i / n; u = 1 - t
        out.append((u**3*p0[0] + 3*u*u*t*p1[0] + 3*u*t*t*p2[0] + t**3*p3[0],
                    u**3*p0[1] + 3*u*u*t*p1[1] + 3*u*t*t*p2[1] + t**3*p3[1]))
    return out

def quad(p0, p1, p2, n=12):
    return [((1-t)**2*p0[0] + 2*(1-t)*t*p1[0] + t*t*p2[0], (1-t)**2*p0[1] + 2*(1-t)*t*p1[1] + t*t*p2[1])
            for t in (i / n for i in range(1, n + 1))]

def leaf_poly(p):
    return [p[0]] + cubic(p[0], p[1], p[2], p[3]) + cubic(p[3], p[4], p[5], p[6])

def dome_poly():
    pts = [(28, 78), (28, 50)]
    pts += [(50 + 22*math.cos(t), 50 + 22*math.sin(t)) for t in (math.pi + math.pi*i/64 for i in range(1, 65))]
    return pts + [(72, 78)]

def draw_mark(img, color, scale, ox, oy):
    """Paints the mark onto an RGBA image: mark unit (u, v) lands on (ox + u*scale, oy + v*scale)."""
    tf = lambda pts: [(ox + x*scale, oy + y*scale) for x, y in pts]
    w, h = img.size
    dome = Image.new("L", (w, h), 0); d = ImageDraw.Draw(dome)
    d.polygon(tf(dome_poly()), fill=255)
    x, yt, yb, hw = STEM
    d.rounded_rectangle([ox+(x-hw)*scale, oy+(yt-hw)*scale, ox+(x+hw)*scale, oy+(yb+hw)*scale], radius=hw*scale, fill=0)
    d.polygon(tf(leaf_poly(LEAF_R)), fill=0); d.polygon(tf(leaf_poly(LEAF_L)), fill=0)
    cx, cy, r = KNOB
    d.ellipse([ox+(cx-r)*scale, oy+(cy-r)*scale, ox+(cx+r)*scale, oy+(cy+r)*scale], fill=255)
    bx0, by0, bx1, by1, br = BASE
    d.rounded_rectangle([ox+bx0*scale, oy+by0*scale, ox+bx1*scale, oy+by1*scale], radius=br*scale, fill=255)
    img.paste(Image.new("RGBA", (w, h), color), (0, 0), dome)

# ---------- the word, from the font ----------
font = TTFont(FONT)
UPM = font["head"].unitsPerEm
glyphs, cmap, hmtx = font.getGlyphSet(), font.getBestCmap(), font["hmtx"]

def word_contours(text, tracking=0):
    """Returns contours (lists of (x, y) in font units, y up) and the advance width."""
    contours, x = [], 0
    for ch in text:
        name = cmap[ord(ch)]
        pen = RecordingPen(); glyphs[name].draw(pen)
        cur, start = [], None
        for op, args in pen.value:
            if op == "moveTo":
                start = args[0]; cur = [start]
            elif op == "lineTo":
                cur.append(args[0])
            elif op == "qCurveTo":
                pts = list(args)
                if pts[-1] is None:  # closed contour of off-curve points only
                    pts = pts[:-1]; pts.append(((pts[-1][0]+pts[0][0])/2, (pts[-1][1]+pts[0][1])/2))
                p0 = cur[-1]
                for i in range(len(pts) - 1):
                    on = pts[i+1] if i == len(pts) - 2 else ((pts[i][0]+pts[i+1][0])/2, (pts[i][1]+pts[i+1][1])/2)
                    cur += quad(p0, pts[i], on); p0 = on
            elif op == "curveTo":
                cur += cubic(cur[-1], *args)
            elif op in ("closePath", "endPath"):
                if len(cur) > 2: contours.append([(px + x, py) for px, py in cur])
                cur = []
        x += hmtx[name][0] + tracking
    return contours, x - tracking

def area(c):
    return sum(c[i][0]*c[i-1][1] - c[i-1][0]*c[i][1] for i in range(len(c))) / 2

def contours_svg(contours, sx, ox, oy):
    """SVG path (nonzero fill keeps holes and overlaps right)."""
    parts = []
    for c in contours:
        pts = [(ox + px*sx, oy - py*sx) for px, py in c]
        parts.append("M" + "L".join(f"{a:.2f} {b:.2f}" for a, b in pts) + "Z")
    return "".join(parts)

def draw_contours(img, contours, color, sx, ox, oy):
    """Nonzero-winding scanline fill, the rule SVG and fonts use. (Pillow's polygon fill is
    even-odd, which cuts a notch into the e, whose single outline crosses itself at the bar.)"""
    w, h = img.size
    edges = []
    for c in contours:
        pts = [(ox + px*sx, oy - py*sx) for px, py in c]
        for i in range(len(pts)):
            (x0, y0), (x1, y1) = pts[i-1], pts[i]
            if y0 != y1:
                edges.append((min(y0, y1), max(y0, y1), x0, y0, (x1 - x0) / (y1 - y0), 1 if y1 > y0 else -1))
    edges.sort()
    mask = Image.new("L", (w, h), 0); d = ImageDraw.Draw(mask)
    active, k = [], 0
    for row in range(h):
        y = row + 0.5
        while k < len(edges) and edges[k][0] <= y:
            active.append(edges[k]); k += 1
        active = [e for e in active if e[1] > y]
        xs = sorted((e[2] + (y - e[3]) * e[4], e[5]) for e in active if e[0] <= y)
        wind = 0
        for i in range(len(xs) - 1):
            wind += xs[i][1]
            if wind != 0:
                x0, x1 = round(xs[i][0]), round(xs[i+1][0])
                if x1 > x0: d.line([(x0, row), (x1 - 1, row)], fill=255)
    img.paste(Image.new("RGBA", (w, h), color), (0, 0), mask)

# Wordmark layout in mark units: the word stands on the dome's floor (79, just above the base bar)
# and the l reaches 36, a little over the dome's shoulder, as in prototype 12.
WORD, TRACK = "unlure", -10
contours, adv = word_contours(WORD, TRACK)
l_top = max(p[1] for c in word_contours("l")[0] for p in c)
BASELINE = 79
WSX = (BASELINE - 36) / l_top                      # font unit -> mark unit
WORD_X = MARK_BOX[2] + 11                    # gap after the mark
WORD_W = adv * WSX
LOCK_W = WORD_X + WORD_W + 6                 # lockup box: x from 16 to LOCK_W, y from 13 to 92

def lockup_svg(mark_color, word_color, uid, bg=None):
    x0, y0, w, h = 16, 13, LOCK_W - 16, 79
    bgr = f'<rect x="{x0}" y="{y0}" width="{w}" height="{h}" fill="{bg}"/>' if bg else ""
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{x0} {y0} {w:.2f} {h}" width="{w*8:.0f}" height="{h*8}">'
            f'<title>Unlure</title>{bgr}{mark_svg_group(mark_color, uid)}'
            f'<path d="{contours_svg(contours, WSX, WORD_X, BASELINE)}" fill="{word_color}"/></svg>')

def mark_svg(color, uid, bg=None, pad=None, round_bg=False):
    if bg:
        # square tile; pad = share of the side the mark's height takes
        s = (MARK_BOX[3] - MARK_BOX[1]) / pad
        cx, cy = 50, (MARK_BOX[1] + MARK_BOX[3]) / 2
        x0, y0 = cx - s/2, cy - s/2
        shape = (f'<circle cx="{cx}" cy="{cy}" r="{s/2}" fill="{bg}"/>' if round_bg
                 else f'<rect x="{x0:.2f}" y="{y0:.2f}" width="{s:.2f}" height="{s:.2f}" fill="{bg}"/>')
        return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{x0:.2f} {y0:.2f} {s:.2f} {s:.2f}" width="1024" height="1024">'
                f'<title>Unlure</title>{shape}{mark_svg_group(color, uid)}</svg>')
    x0, y0, x1, y1 = MARK_BOX
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{x0} {y0} {x1-x0} {y1-y0}" width="{(x1-x0)*8}" height="{(y1-y0)*8}">'
            f'<title>Unlure</title>{mark_svg_group(color, uid)}</svg>')

# ---------- PNG renderers ----------
def tile_png(size, color, bg, share, glow=False):
    """Square image with the mark centred; share = mark height / side."""
    S = size * SS
    img = Image.new("RGBA", (S, S), bg if bg else (0, 0, 0, 0))
    if glow and bg:
        g = Image.new("L", (S, S), 0); gd = ImageDraw.Draw(g)
        for i in range(60, 0, -1):
            r = S * 0.62 * i / 60
            gd.ellipse([S/2 - r, S*0.42 - r, S/2 + r, S*0.42 + r], fill=int(70 * (1 - i/60)))
        img.paste(Image.new("RGBA", (S, S), "#2a2112"), (0, 0), g)
    scale = S * share / (MARK_BOX[3] - MARK_BOX[1])
    cx, cy = 50, (MARK_BOX[1] + MARK_BOX[3]) / 2
    draw_mark(img, color, scale, S/2 - cx*scale, S/2 - cy*scale)
    return img.resize((size, size), Image.LANCZOS)

def lockup_png(width, mark_color, word_color, bg=None):
    x0, y0, w, h = 16, 13, LOCK_W - 16, 79
    scale = width * SS / w
    W, H = round(w*scale), round(h*scale)
    img = Image.new("RGBA", (W, H), bg if bg else (0, 0, 0, 0))
    draw_mark(img, mark_color, scale, -x0*scale, -y0*scale)
    draw_contours(img, contours, word_color, WSX*scale, (WORD_X - x0)*scale, (BASELINE - y0)*scale)
    return img.resize((W // SS, H // SS), Image.LANCZOS)

if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    files = {
        "unlure-mark-gold.svg": mark_svg(GOLD, "c1"),
        "unlure-mark-ink.svg": mark_svg(INK, "c2"),
        "unlure-icon.svg": mark_svg(GOLD, "c3", bg=ONYX, pad=0.56),
        "unlure-wordmark-gold.svg": lockup_svg(GOLD, GOLD, "c4"),
        "unlure-wordmark-ink.svg": lockup_svg(INK, INK, "c5"),
        "unlure-wordmark-on-onyx.svg": lockup_svg(GOLD, CREAM, "c6", bg=ONYX),
    }
    for name, svg in files.items():
        open(os.path.join(OUT, name), "w").write(svg)
    tile_png(1024, GOLD, ONYX, 0.56, glow=True).convert("RGB").save(os.path.join(OUT, "unlure-app-icon-1024.png"))
    tile_png(800, GOLD, ONYX, 0.52, glow=True).convert("RGB").save(os.path.join(OUT, "unlure-x-avatar-800.png"))
    tile_png(400, GOLD, ONYX, 0.52, glow=True).convert("RGB").save(os.path.join(OUT, "unlure-x-avatar-400.png"))
    tile_png(180, GOLD, ONYX, 0.62).convert("RGB").save(os.path.join(OUT, "unlure-touch-icon-180.png"))
    tile_png(48, GOLD, ONYX, 0.8).save(os.path.join(OUT, "unlure-favicon-48.png"))
    tile_png(32, GOLD, ONYX, 0.84).save(os.path.join(OUT, "unlure-favicon-32.png"))
    tile_png(1024, GOLD, None, 0.9).save(os.path.join(OUT, "unlure-mark-gold-1024.png"))
    tile_png(1024, INK, None, 0.9).save(os.path.join(OUT, "unlure-mark-ink-1024.png"))
    lockup_png(2400, GOLD, GOLD).save(os.path.join(OUT, "unlure-wordmark-gold-2400.png"))
    lockup_png(2400, INK, INK).save(os.path.join(OUT, "unlure-wordmark-ink-2400.png"))
    lockup_png(2400, GOLD, CREAM, ONYX).convert("RGB").save(os.path.join(OUT, "unlure-wordmark-on-onyx-2400.png"))
    print("\n".join(sorted(os.listdir(OUT))))
