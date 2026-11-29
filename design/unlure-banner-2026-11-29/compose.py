"""Unlure X header: the Higgsfield photo (higgsfield/banner-a-raw.png) cropped to 3:1, with the
real "unlure" wordmark (Fraunces SemiBold outlines from build_logo.py) set in the empty centre.

Run:  python3 design/unlure-banner-2026-11-29/compose.py
"""
import os, sys
from PIL import Image, ImageFilter
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "../unlure-logo-2026-11-29"))
import build_logo as bl

src = Image.open(os.path.join(HERE, "higgsfield/banner-a-raw.png")).convert("RGBA")
W, H = src.size                                  # 3168 x 1344
CH = round(W / 3)                                # 3:1 crop height
top = 196                                        # below the softbox edge at the very top
img = src.crop((0, top, W, top + CH))

def word_layer(color, size_px, cx, baseline):
    """The word as an RGBA layer: size_px = height of the l."""
    lay = Image.new("RGBA", img.size, (0, 0, 0, 0))
    sx = size_px / max(p[1] for c in bl.word_contours("l")[0] for p in c)
    x0 = cx - bl.adv * sx / 2
    bl.draw_contours(lay, bl.contours, color, sx, x0, baseline)
    return lay

cx = W / 2 - 6
size = CH * 0.27
baseline = CH * 0.5 + size * 0.36
shadow = word_layer((0, 0, 0), size, cx, baseline + 6).filter(ImageFilter.GaussianBlur(18))
img.alpha_composite(Image.blend(Image.new("RGBA", img.size, (0, 0, 0, 0)), shadow, 0.8))
img.alpha_composite(word_layer((246, 241, 232), size, cx, baseline))
out = img.convert("RGB")
out.resize((3000, 1000), Image.LANCZOS).save(os.path.join(HERE, "unlure-x-header-3000x1000.png"))
out.resize((1500, 500), Image.LANCZOS).save(os.path.join(HERE, "unlure-x-header-1500x500.png"))
print("ok", out.size)
