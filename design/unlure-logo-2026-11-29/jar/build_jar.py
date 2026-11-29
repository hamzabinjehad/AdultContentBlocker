"""Unlure logo, round 5 (2026-11-29): a vector mark traced from the shape of the Higgsfield photo
(design/unlure-banner-2026-11-29/higgsfield/icon-a-raw.png): tall glass cloche with a ball knob,
the round brass pot, two uneven leaves, a flat base. The owner asked to "use the shape to make a logo".

Makes SVGs (exact, editable) and PNGs (drawn by macOS from the SVGs), one Liquid Glass app icon
through Icon Composer, and a review sheet.
Run:  python3 design/unlure-logo-2026-11-29/jar/build_jar.py
"""
import os, subprocess, sys, tempfile
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "out")
ONYX, CREAM, GOLD, GOLD_D, GREEN, GREEN_D, WALNUT, INK = (
    "#0b0a08", "#f3ece0", "#dcb468", "#b48c40", "#79a947", "#5c8a33", "#8a5d3b", "#1d170c")

# ---- the shape, on a 100 x 100 grid (photo px / 8) ----
DOME = "M25 86V34C25 22 34 16.2 50 16.2C66 16.2 75 22 75 34V86"
DOME_FILL = DOME + "Z"
KNOB = (50, 9.8, 5.4)
NECK = "M46 13.2H54L55.4 17.4H44.6Z"
BASE = (21.5, 86, 78.5, 92, 3)
POT = ("M32.8 58.5H67.2C67.2 64.5 67.4 70.2 64.6 75.6C61.6 81.2 56.6 84.2 50 84.2"
       "C43.4 84.2 38.4 81.2 35.4 75.6C32.6 70.2 32.8 64.5 32.8 58.5Z")
RIM = "M32.8 58.5H67.2V61.6H32.8Z"
STEM = "M50 58.6C50 55 50.2 52.5 50.6 50.5"
LEAF_R = "M51 53C51 42 58.5 34 70.2 32.2C70.6 44 63 52.2 51 53Z"
LEAF_L = "M49.6 51.2C48.6 43.6 41.2 38 30 37.4C30.4 46 38.6 51.6 49.6 51.2Z"
SHINE = "M29.6 74V40C29.6 34 31 30 34 27"

def mark(style, uid="m"):
    """SVG elements for the mark in one of the styles."""
    kx, ky, kr = KNOB
    bx0, by0, bx1, by1, br = BASE
    base = f'<rect x="{bx0}" y="{by0}" width="{bx1-bx0}" height="{by1-by0}" rx="{br}"'
    if style == "color":
        return (f'<path d="{DOME_FILL}" fill="#fff" fill-opacity="0.05"/>'
                f'<path d="{SHINE}" fill="none" stroke="{CREAM}" stroke-opacity="0.4" stroke-width="2.2" stroke-linecap="round"/>'
                f'<path d="{STEM}" fill="none" stroke="{GREEN_D}" stroke-width="2.4" stroke-linecap="round"/>'
                f'<path d="{LEAF_L}" fill="{GREEN_D}"/><path d="{LEAF_R}" fill="{GREEN}"/>'
                f'<path d="{POT}" fill="{GOLD}"/><path d="{RIM}" fill="{GOLD_D}"/>'
                f'<path d="{DOME}" fill="none" stroke="{CREAM}" stroke-opacity="0.92" stroke-width="2.2" stroke-linejoin="round"/>'
                f'<path d="{NECK}" fill="{CREAM}" fill-opacity="0.92"/>'
                f'<circle cx="{kx}" cy="{ky}" r="{kr}" fill="{CREAM}" fill-opacity="0.92"/>'
                f'{base} fill="{WALNUT}"/>')
    if style in ("gold", "ink"):
        c = GOLD if style == "gold" else INK
        return (f'<path d="{STEM}" fill="none" stroke="{c}" stroke-width="2.4" stroke-linecap="round"/>'
                f'<path d="{LEAF_L}" fill="{c}"/><path d="{LEAF_R}" fill="{c}"/><path d="{POT}" fill="{c}"/>'
                f'<path d="{DOME}" fill="none" stroke="{c}" stroke-width="2.6" stroke-linejoin="round"/>'
                f'<path d="{NECK}" fill="{c}"/>'
                f'<circle cx="{kx}" cy="{ky}" r="{kr}" fill="{c}"/>'
                f'{base} fill="{c}"/>')
    if style == "solid":
        # one gold silhouette with the pot, stem and leaves in the background colour (no SVG masks:
        # the macOS SVG reader draws masks blocky)
        return (f'<path d="{DOME_FILL}" fill="{GOLD}"/>'
                f'<path d="M30.5 68V40C30.5 35 32 31.5 35 29" fill="none" stroke="{GOLD_D}" stroke-width="2.4" stroke-linecap="round"/>'
                f'<path d="{POT}" fill="{ONYX}"/><path d="{LEAF_L}" fill="{ONYX}"/><path d="{LEAF_R}" fill="{ONYX}"/>'
                f'<path d="{STEM}" fill="none" stroke="{ONYX}" stroke-width="2.6" stroke-linecap="round"/>'
                f'<path d="{NECK}" fill="{GOLD}"/><circle cx="{kx}" cy="{ky}" r="{kr}" fill="{GOLD}"/>'
                f'{base} fill="{GOLD}"/>')
    raise ValueError(style)

def svg_doc(body, bg=None, size=100, pad=0, w=None):
    vb_w = w or size
    bgr = f'<rect x="{-pad}" y="{-pad}" width="{vb_w + 2*pad}" height="{size + 2*pad}" fill="{bg}"/>' if bg else ""
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{-pad} {-pad} {vb_w + 2*pad} {size + 2*pad}" '
            f'width="{(vb_w + 2*pad)*10}" height="{(size + 2*pad)*10}"><title>Unlure</title>{bgr}{body}</svg>')

def tile(style, bg, uid):
    # mark area 3..92 tall -> centre it in a square tile with breathing room
    return svg_doc(f'<g transform="translate(0 0.5)">{mark(style, uid)}</g>', bg=bg, pad=14)

def wordmark(word_color, style="color", bg=None):
    sys.path.insert(0, os.path.join(HERE, ".."))
    import build_logo as bl
    sx = 46 / max(p[1] for c in bl.word_contours("l")[0] for p in c)   # l is 46 units tall
    tx, base = 92, 86
    d = bl.contours_svg(bl.contours, sx, tx, base)
    w = tx + bl.adv * sx + 6
    return svg_doc(f'{mark(style, "wm")}<path d="{d}" fill="{word_color}"/>', bg=bg, pad=6, w=round(w))

RENDER_SWIFT = r'''
import AppKit
let a = CommandLine.arguments
guard let img = NSImage(contentsOf: URL(fileURLWithPath: a[1])) else { print("cannot read"); exit(1) }
let w = Int(a[3])!, h = Int(Double(w) * Double(img.size.height) / Double(img.size.width))
let rep = NSBitmapImageRep(bitmapDataPlanes: nil, pixelsWide: w, pixelsHigh: h, bitsPerSample: 8, samplesPerPixel: 4, hasAlpha: true, isPlanar: false, colorSpaceName: .deviceRGB, bytesPerRow: 0, bitsPerPixel: 0)!
NSGraphicsContext.saveGraphicsState()
NSGraphicsContext.current = NSGraphicsContext(bitmapImageRep: rep)
NSGraphicsContext.current!.imageInterpolation = .high
img.draw(in: NSRect(x: 0, y: 0, width: w, height: h))
NSGraphicsContext.restoreGraphicsState()
try! rep.representation(using: .png, properties: [:])!.write(to: URL(fileURLWithPath: a[2]))
'''

if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    work = tempfile.mkdtemp(prefix="unlure-jar-")
    open(os.path.join(work, "svg2png.swift"), "w").write(RENDER_SWIFT)
    r = os.path.join(work, "svg2png")
    subprocess.run(["swiftc", "-O", os.path.join(work, "svg2png.swift"), "-o", r], check=True)

    files = {
        "jar-color-on-onyx": tile("color", ONYX, "a"),
        "jar-gold-on-onyx": tile("gold", ONYX, "b"),
        "jar-solid-on-onyx": tile("solid", ONYX, "c"),
        "jar-ink-on-cream": tile("ink", CREAM, "d"),
        "jar-color": svg_doc(mark("color", "e")),
        "jar-gold": svg_doc(mark("gold", "f")),
        "jar-ink": svg_doc(mark("ink", "g")),
        "wordmark-on-onyx": wordmark(CREAM, "color", ONYX),
        "wordmark-ink": wordmark(INK, "ink"),
    }
    pngs = {}
    for name, doc in files.items():
        p = os.path.join(OUT, f"unlure-{name}.svg")
        open(p, "w").write(doc)
        png = os.path.join(OUT, f"unlure-{name}.png")
        subprocess.run([r, p, png, "2400" if name.startswith("wordmark") else "1024"], check=True)
        pngs[name] = png

    # Liquid Glass app icon from the same shape: glass dome behind, pot and leaves in front
    sys.path.insert(0, os.path.join(HERE, "..", "liquid"))
    import build_liquid as lq
    lq.ICONS, lq.RENDERS = os.path.join(OUT, "icon"), OUT
    os.makedirs(lq.ICONS, exist_ok=True)
    S = 'transform="translate(102.4 92) scale(8.2)"'
    kx, ky, kr = KNOB
    bx0, by0, bx1, by1, br = BASE
    plant = lq.svg(f'<g {S}><path d="{STEM}" fill="none" stroke="{GREEN_D}" stroke-width="2.4" stroke-linecap="round"/>'
                   f'<path d="{LEAF_L}" fill="{GREEN_D}"/><path d="{LEAF_R}" fill="{GREEN}"/>'
                   f'<path d="{POT}" fill="{GOLD}"/></g>')
    glass = lq.svg(f'<g {S}><path d="{DOME_FILL}" fill="#ffffff" fill-opacity="0.3"/>'
                   f'<path d="{NECK}" fill="#ffffff"/><circle cx="{kx}" cy="{ky}" r="{kr}" fill="#ffffff"/></g>')
    base = lq.svg(f'<g {S}><rect x="{bx0}" y="{by0}" width="{bx1-bx0}" height="{by1-by0}" rx="{br}" fill="{GOLD}"/></g>')
    path = lq.write_icon("jar-liquid-glass", lq.grad("#2b261c", "#050504"),
                         [lq.group([lq.layer("plant")]), lq.group([lq.layer("glass")], 0.85, 0.2),
                          lq.group([lq.layer("base")])],
                         {"plant": plant, "glass": glass, "base": base})
    rend = os.path.join(work, "render_icon")
    subprocess.run(["swiftc", "-O", os.path.join(HERE, "..", "liquid", "render_icon.swift"), "-o", rend], check=True)
    lg = lq.compile_and_render("jar-liquid-glass", path, work, rend)

    # review sheet
    T, G = 300, 28
    names = ["jar-color-on-onyx", "jar-gold-on-onyx", "jar-solid-on-onyx", "jar-ink-on-cream"]
    labels = ["1. Colour, from the photo", "2. One colour, gold", "3. Solid gold, plant cut out", "4. Ink on cream"]
    sheet = Image.new("RGB", (5*(T + G) + G, 2400), (226, 222, 214))
    d = ImageDraw.Draw(sheet)
    mask = Image.new("L", (T, T), 0); ImageDraw.Draw(mask).rounded_rectangle((0, 0, T-1, T-1), 66, fill=255)
    cm = Image.new("L", (90, 90), 0); ImageDraw.Draw(cm).ellipse((0, 0, 89, 89), fill=255)
    for i, (n, lab) in enumerate(zip(names, labels)):
        x = G + i*(T + G)
        im = Image.open(pngs[n]).convert("RGB")
        sheet.paste(im.resize((T, T), Image.LANCZOS), (x, 24), mask)
        sheet.paste(im.resize((90, 90), Image.LANCZOS), (x, T + 40), cm)
        sheet.paste(im.resize((32, 32), Image.LANCZOS), (x + 104, T + 70))
        d.text((x + 146, T + 80), lab, fill=(30, 26, 20))
    x = G + 4*(T + G)
    li = Image.open(lg["light"]).convert("RGBA").resize((T, T), Image.LANCZOS)
    sheet.paste(li, (x, 24), li)
    sm = Image.open(lg["light"]).convert("RGBA").resize((90, 90), Image.LANCZOS); sheet.paste(sm, (x, T + 40), sm)
    d.text((x + 104, T + 80), "5. Apple Liquid Glass icon", fill=(30, 26, 20))
    wm = Image.open(pngs["wordmark-on-onyx"]).convert("RGB")
    wm = wm.resize((sheet.width - 2*G, round(wm.height*(sheet.width - 2*G)/wm.width)), Image.LANCZOS)
    d.text((G, T + 150), "6. Wordmark", fill=(30, 26, 20))
    y = T + 172
    sheet.paste(wm, (G, y))
    sheet = sheet.crop((0, 0, sheet.width, y + wm.height + 24))
    sheet.save(os.path.join(HERE, "..", "jar-logo-directions.png"))
    print("ok")
