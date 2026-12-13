#!/usr/bin/env python3
"""Generate Unlure's 1200 × 630 social card from the current product content.

Requires Pillow. The existing dome artwork is retained, while all marketing copy
comes from content.json so the card can be rebuilt when the message changes.
"""
import json
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent
PUBLIC = ROOT / "public"
SOURCE = ROOT.parent / "design" / "unlure-share-source.png"
OUT = PUBLIC / "assets" / "unlure-share.png"
W, H = 1200, 630


def font(name, size):
    return ImageFont.truetype(str(PUBLIC / "fonts" / name), size)


def tracked(draw, xy, text, face, fill, spacing=0):
    x, y = xy
    for char in text:
        draw.text((x, y), char, font=face, fill=fill)
        x += draw.textlength(char, font=face) + spacing


def fitted(text, name, largest, max_width):
    for size in range(largest, 39, -1):
        face = font(name, size)
        if face.getlength(text) <= max_width:
            return face
    return font(name, 40)


def main():
    content = json.loads((ROOT / "content.json").read_text("utf-8"))
    if not SOURCE.is_file():
        raise SystemExit(f"Missing share-card artwork: {SOURCE}")

    image = Image.open(SOURCE).convert("RGB").resize((W, H), Image.Resampling.LANCZOS)

    # Replace every word on the left, keeping the original dome on the right.
    # The clean outer-left pixels provide a natural vertical colour gradient.
    overlay = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    paint = ImageDraw.Draw(overlay)
    for y in range(H):
        colour = image.getpixel((24, y))
        paint.line((0, y, 730, y), fill=(*colour, 255))
        for x in range(731, 831):
            alpha = round(255 * (830 - x) / 99)
            paint.point((x, y), fill=(*colour, alpha))
    image = Image.alpha_composite(image.convert("RGBA"), overlay)
    draw = ImageDraw.Draw(image)

    cream = "#f2ead8"
    gold = "#d8b56c"
    muted = "#b5aa96"
    eyebrow = font("sans-medium.ttf", 20)
    tracked(draw, (76, 91), f"ANDROID LAUNCH · {content['launch'].upper()}", eyebrow, gold, 2.1)

    title = content["hero"]["title"]
    first = fitted(title[0], "display-semibold.ttf", 72, 620)
    second = fitted(title[1], "display-semibold.ttf", 66, 635)
    draw.text((70, 165), title[0], font=first, fill=cream)
    draw.text((70, 250), title[1], font=second, fill=gold)

    draw.text((76, 382), "Adult-content blocker & focus app", font=font("sans-medium.ttf", 26), fill=cream)
    draw.text((76, 425), "Android only at launch · Mac coming soon", font=font("sans-regular.ttf", 24), fill=muted)

    logo = Image.open(PUBLIC / "assets" / "logo.webp").convert("RGBA")
    logo.thumbnail((48, 48), Image.Resampling.LANCZOS)
    image.alpha_composite(logo, (76, 526))
    draw.text((140, 531), "unlure.app", font=font("sans-medium.ttf", 29), fill=cream)

    image.convert("RGB").save(OUT, "PNG", optimize=True)
    # Keep the legacy URL fresh too; older cached links may still request it.
    image.convert("RGB").save(PUBLIC / "assets" / "og.png", "PNG", optimize=True)
    print(f"Social card written: {OUT.relative_to(ROOT)} (1200 × 630)")


if __name__ == "__main__":
    main()
