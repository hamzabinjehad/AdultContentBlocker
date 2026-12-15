# Builds a/g_<kind>_<stage>.webp (360x360) from the cut-outs of the Figma sheets in src/.
# Seeds and sprouts keep their own grass disc (scaled to the app trees' 236 px disc);
# saplings and young trees are painted without ground and planted on one shared disc
# (src/p_sapling.png item 8), so the disc stays one size while the plant grows.
# Cut-outs: swiftc -O lift2.swift -o lift2; ./lift2 <sheet> x y w h out.png (Vision subject lift).
import json, sys
from PIL import Image, ImageDraw, ImageFilter
CUT, OUT = sys.argv[1], sys.argv[2]          # folder of cut pngs, output folder
DW, CX, CY = 236, 118, 66                    # disc width on a 360 canvas, soil centre on the disc
HEIGHT = {'sapling': 196, 'young': 262}      # plant heights in px on the 360 canvas
kinds = ['oak', 'pine', 'olive', 'cherry', 'maple', 'lemon', 'willow']
disc = Image.open(CUT + '/p_disc_sapling.png').convert('RGBA')
disc = disc.resize((DW, round(disc.height * DW / disc.width)), Image.LANCZOS)
def disc_width(im):
    a = im.split()[-1]; w, _ = im.size; top, bot = a.getbbox()[1], a.getbbox()[3]
    best = 0
    for y in range(int(bot - (bot - top) * .22), bot):
        xs = [x for x in range(w) if a.getpixel((x, y)) > 140]
        if xs: best = max(best, xs[-1] - xs[0])
    return best
def base_of(im):
    a = im.split()[-1]; w, _ = im.size; bot = a.getbbox()[3] - 1
    xs = [x for y in range(bot - 5, bot + 1) for x in range(w) if a.getpixel((x, y)) > 128]
    return sum(xs) / len(xs), bot
for k in kinds:
    for st, H in HEIGHT.items():
        p = Image.open(f'{CUT}/p_{k}_{st}.png').convert('RGBA'); p = p.crop(p.getbbox())
        p = p.resize((round(p.width * H / p.height), H), Image.LANCZOS)
        bx, by = base_of(p)
        c = Image.new('RGBA', (360, 360)); dx, dy = (360 - DW) // 2, 360 - disc.height
        c.alpha_composite(disc, (dx, dy))
        sh = Image.new('RGBA', (60, 18)); ImageDraw.Draw(sh).ellipse((4, 3, 56, 15), fill=(30, 18, 8, 150))
        c.alpha_composite(sh.filter(ImageFilter.GaussianBlur(3)), (round(dx + CX - 30), round(dy + CY - 9)))
        c.alpha_composite(p, (round(dx + CX - bx), max(0, round(dy + CY - by))))
        c.save(f'{OUT}/g_{k}_{st}.webp', quality=92)
    for st in ('seed', 'sprout'):
        p = Image.open(f'{CUT}/{k}_{st}.png').convert('RGBA')
        s = DW / disc_width(p); p = p.resize((round(p.width * s), round(p.height * s)), Image.LANCZOS)
        c = Image.new('RGBA', (360, 360)); c.alpha_composite(p, (round(180 - p.width / 2), 360 - p.height))
        c.save(f'{OUT}/g_{k}_{st}.webp', quality=92)
