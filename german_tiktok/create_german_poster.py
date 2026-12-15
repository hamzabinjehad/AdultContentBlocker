from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path('/Users/x/Desktop/GitHub/AdultContentBlocker/german_tiktok')
SOURCE = ROOT / 'screenshot-2026-12-12.png'
OUTPUT = ROOT / 'output' / 'urge-monster-german.png'
NARROW = ROOT / 'assets' / 'fonts' / 'Arial Narrow Bold.ttf'
CONDENSED = ROOT / 'assets' / 'fonts' / 'DIN Condensed Bold.ttf'

image = Image.open(SOURCE).convert('RGB')
draw = ImageDraw.Draw(image)


def font(path, size):
    return ImageFont.truetype(str(path), size)


def fit_font(text, path, max_size, max_width, max_height, spacing=4):
    for size in range(max_size, 9, -1):
        candidate = font(path, size)
        box = draw.multiline_textbbox((0, 0), text, font=candidate, spacing=spacing, align='center')
        if box[2] - box[0] <= max_width and box[3] - box[1] <= max_height:
            return candidate
    return font(path, 10)


def centered_text(box, text, path, max_size, fill, spacing=4):
    x0, y0, x1, y1 = box
    selected = fit_font(text, path, max_size, x1 - x0, y1 - y0, spacing)
    bounds = draw.multiline_textbbox((0, 0), text, font=selected, spacing=spacing, align='center')
    width = bounds[2] - bounds[0]
    height = bounds[3] - bounds[1]
    x = x0 + (x1 - x0 - width) / 2 - bounds[0]
    y = y0 + (y1 - y0 - height) / 2 - bounds[1]
    draw.multiline_text((x, y), text, font=selected, fill=fill, spacing=spacing, align='center')


# Remove only the original lettering; retain borders, illustrations, and decorations.
draw.rectangle((65, 20, 825, 190), fill='white')
draw.rectangle((105, 213, 781, 275), fill='white')
for box in [(51, 442, 139, 500), (173, 389, 247, 443),
            (365, 356, 439, 409), (582, 315, 658, 370)]:
    draw.rectangle(box, fill='white')
draw.rectangle((54, 660, 832, 716), fill='black')
draw.rectangle((58, 729, 828, 818), fill='white')

centered_text((80, 22, 810, 117), 'Jeder Drang fordert deine\nAufmerksamkeit.', NARROW, 52, 'black', spacing=-3)
centered_text((72, 128, 818, 181), 'Jede Ausrede will, dass du nachgibst.', NARROW, 42, 'black')
centered_text((112, 216, 775, 271), 'Aber ein Drang ist kein Befehl.', NARROW, 44, 'black')

centered_text((51, 443, 139, 499), 'DER\nDRANG', CONDENSED, 28, 'black', spacing=-2)
for box in [(174, 390, 246, 442), (366, 357, 438, 408), (583, 316, 657, 369)]:
    centered_text(box, 'FÜTTRE\nIHN', CONDENSED, 27, 'black', spacing=-2)

centered_text((59, 662, 827, 714), 'Hör auf, das kleine Monster zu füttern.', NARROW, 39, 'white')
centered_text((62, 731, 824, 815), 'FANG AN ZU LEBEN.', CONDENSED, 105, 'black')

OUTPUT.parent.mkdir(parents=True, exist_ok=True)
image.save(OUTPUT, optimize=True)
print(OUTPUT)
print(image.size)
