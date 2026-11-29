"""Unlure logo, round 2: icons built from the app's painted brass pot with a green sprout
(obj_sprout), which the owner picked on 2026-11-29 ("take this and work on it more").

Sources are the 360 px cut-outs the iPhone app ships, plus the painted empty glass dome from the
onboarding art. Output goes to painted/: one 1024 px icon per direction and a review sheet.

Run:  python3 design/unlure-logo-2026-11-29/build_painted.py
"""
import os
from PIL import Image, ImageDraw, ImageFilter, ImageChops

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, "../..")
OUT = os.path.join(HERE, "painted")
SOIL = os.path.join(ROOT, "ios/Unrot/UnrotArt.xcassets/tree_soil.imageset/tree_soil.png")
SAPLING = os.path.join(ROOT, "ios/Unrot/UnrotArt.xcassets/tree_sapling.imageset/tree_sapling.png")
POT = os.path.join(ROOT, "ios/Unrot/UnrotArt.xcassets/obj_sprout.imageset/obj_sprout.png")
DOME = os.path.join(ROOT, "design/unrot-onboarding-2026-11-29/art/glass_dome.webp")
S = 1024
ONYX = (11, 10, 8)

def cut(path):
    im = Image.open(path).convert("RGBA")
    return im.crop(im.getbbox())

def grow(im, width):
    """Upscale the 360 px art and give back a little crispness."""
    h = round(im.height * width / im.width)
    big = im.resize((width, h), Image.LANCZOS)
    rgb = big.convert("RGB").filter(ImageFilter.UnsharpMask(radius=2.2, percent=70, threshold=2))
    rgb.putalpha(big.getchannel("A"))
    return rgb

def glow(size, center, radius, color, strength):
    """Soft round light: a blurred disc."""
    m = Image.new("L", (size, size), 0)
    cx, cy = center
    ImageDraw.Draw(m).ellipse([cx - radius, cy - radius, cx + radius, cy + radius], fill=strength)
    m = m.filter(ImageFilter.GaussianBlur(radius * 0.55))
    layer = Image.new("RGBA", (size, size), color + (0,))
    layer.putalpha(m)
    return layer

def background(kind="onyx"):
    bg = Image.new("RGBA", (S, S), ONYX + (255,))
    if kind == "cream":
        bg = Image.new("RGBA", (S, S), (243, 236, 224, 255))
    if kind == "green":
        top = Image.new("RGBA", (S, S), (20, 34, 14, 255))
        grad = Image.linear_gradient("L").resize((S, S))       # black top -> white bottom
        bg = Image.composite(bg, top, grad)
    return bg

def shadow_under(img, x, y, w):
    """Dark soft oval where the plant meets the ground, so it sits instead of floating."""
    m = Image.new("L", (S, S), 0)
    ImageDraw.Draw(m).ellipse([x - w/2, y - w*0.07, x + w/2, y + w*0.07], fill=150)
    m = m.filter(ImageFilter.GaussianBlur(w * 0.06))
    sh = Image.new("RGBA", (S, S), (0, 0, 0, 0)); sh.putalpha(m)
    img.alpha_composite(sh)

def place(img, art, cx, bottom):
    img.alpha_composite(art, (round(cx - art.width/2), round(bottom - art.height)))

def v_lit(plant, width, glow_y=0.42, kind="onyx", ring=False, sun=False):
    img = background(kind)
    img.alpha_composite(glow(S, (S/2, S*glow_y), S*0.36, (231, 198, 132), 95))
    if sun:
        img.alpha_composite(glow(S, (S/2, S*0.40), S*0.2, (255, 214, 140), 230))
    art = grow(plant, width)
    bottom = S/2 + art.height/2 + S*0.02
    shadow_under(img, S/2, bottom - art.height*0.06, width*0.8)
    place(img, art, S/2, bottom)
    if ring:
        d = ImageDraw.Draw(img)
        r = S*0.44
        d.ellipse([S/2 - r, S/2 - r, S/2 + r, S/2 + r], outline=(231, 198, 132, 255), width=10)
    return img

def v_spot(plant, width):
    """A narrow cone of warm light from above, like a single lamp over the pot."""
    img = background()
    cone = Image.new("L", (S, S), 0)
    ImageDraw.Draw(cone).polygon([(S*0.44, -10), (S*0.56, -10), (S*0.78, S*0.86), (S*0.22, S*0.86)], fill=60)
    cone = cone.filter(ImageFilter.GaussianBlur(S*0.05))
    layer = Image.new("RGBA", (S, S), (240, 205, 140, 0)); layer.putalpha(cone)
    img.alpha_composite(layer)
    img.alpha_composite(glow(S, (S/2, S*0.82), S*0.26, (240, 205, 140), 70))
    art = grow(plant, width)
    bottom = S/2 + art.height/2 + S*0.06
    shadow_under(img, S/2, bottom - art.height*0.03, width*0.85)
    place(img, art, S/2, bottom)
    return img

def v_dome(plant_path=None, plant_w=520):
    img = background()
    img.alpha_composite(glow(S, (S/2, S*0.45), S*0.38, (231, 198, 132), 90))
    dome = grow(cut(DOME), 600)
    dome_bottom = S/2 + dome.height/2 + 10
    plant = grow(cut(plant_path or SOIL), plant_w)
    shadow_under(img, S/2, dome_bottom - 30, 560)
    place(img, plant, S/2, dome_bottom - 4)
    place(img, dome, S/2, dome_bottom)
    return img

def v_close(plant_path=None, width=1300, sink=0.30):
    """Close-up: the leaves fill the tile and the bottom runs off the edge."""
    img = background()
    img.alpha_composite(glow(S, (S/2, S*0.34), S*0.34, (231, 198, 132), 110))
    art = grow(cut(plant_path or SOIL), width)
    place(img, art, S/2, S + art.height*sink)
    return img

def round_mask(size, radius):
    m = Image.new("L", (size, size), 0)
    ImageDraw.Draw(m).rounded_rectangle([0, 0, size - 1, size - 1], radius=radius, fill=255)
    return m

if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    
    pot = cut(POT)
    icons = [
        ("1-pot-lit", "Brass pot, lit from above", v_lit(pot, 620)),
        ("2-pot-lamp", "One lamp over the pot", v_spot(pot, 600)),
        ("3-pot-close", "Close-up: leaves fill the icon", v_close(POT, 1180, 0.36)),
        ("4-pot-ring", "Pot inside a gold ring", v_lit(pot, 500, ring=True)),
        ("5-pot-glass", "Pot under the painted glass", v_dome(POT, 420)),
        ("6-pot-green", "Pot on a deep green night", v_lit(pot, 620, kind="green")),
        ("7-pot-cream", "Pot on warm cream", v_lit(pot, 620, kind="cream")),
    ]
    for key, _, im in icons:
        im.convert("RGB").save(os.path.join(OUT, f"unlure-icon-{key}.png"))

    # 8: wordmark with the brass pot, using the traced Fraunces letters from build_logo.py
    import build_logo as bl
    W, H = 3000, 600
    lock = Image.new("RGBA", (W, H), ONYX + (255,))
    art = grow(pot, round(pot.width * (H*0.80) / pot.height))     # pot is 80% of the height
    pcx = 70 + art.width/2
    lock.alpha_composite(glow(W, (pcx, H*0.42), H*0.42, (231, 198, 132), 85).crop((0, 0, W, H)))
    bottom = H*0.90
    place(lock, art, pcx, bottom)
    sx = (H*0.50) / max(p[1] for c in bl.word_contours("l")[0] for p in c)
    tx = pcx + art.width/2 + H*0.10
    bl.draw_contours(lock, bl.contours, (243, 236, 224), sx, tx, bottom - H*0.04)
    lock = lock.crop((0, 0, round(tx + bl.adv*sx + 90), H))
    lock.convert("RGB").save(os.path.join(OUT, "unlure-wordmark-painted.png"))

    # review sheet: each icon as an app tile, an X circle and a 32 px tab icon, then the wordmark
    T, GAP = 300, 26
    cols = 4
    rows = (len(icons) + cols - 1) // cols
    sw = cols*(T + GAP) + GAP
    wm = Image.open(os.path.join(OUT, "unlure-wordmark-painted.png"))
    wm = wm.resize((sw - 2*GAP, round(wm.height*(sw - 2*GAP)/wm.width)), Image.LANCZOS)
    grid_h = 30 + rows*(T + 150)
    sheet = Image.new("RGB", (sw, grid_h + 40 + wm.height + 30), (239, 231, 216))
    d = ImageDraw.Draw(sheet)
    for i, (key, label, im) in enumerate(icons):
        x, y = GAP + (i % cols)*(T + GAP), 30 + (i // cols)*(T + 150)
        tile = im.convert("RGB").resize((T, T), Image.LANCZOS)
        sheet.paste(tile, (x, y), round_mask(T, 68))
        c = im.convert("RGB").resize((96, 96), Image.LANCZOS)
        cm = Image.new("L", (96, 96), 0); ImageDraw.Draw(cm).ellipse([0, 0, 95, 95], fill=255)
        sheet.paste(c, (x, y + T + 14), cm)
        sheet.paste(im.convert("RGB").resize((32, 32), Image.LANCZOS), (x + 112, y + T + 46))
        d.text((x + 160, y + T + 40), f"{i + 1}. {label}", fill=(40, 32, 20))
    d.text((GAP, grid_h + 14), "8. Wordmark with the brass pot", fill=(40, 32, 20))
    sheet.paste(wm, (GAP, grid_h + 40))
    sheet.save(os.path.join(HERE, "painted-logo-directions.png"))
    print("ok")
