from pathlib import Path
import subprocess
import sys
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent
sys.path.insert(0, str(ROOT))
sys.path.insert(0, str(ROOT / "vendor"))
from make_german_video import ITEMS
import imageio_ffmpeg

SOURCE = ROOT / "source"
OUT = ROOT / "output"
SLIDES = OUT / "original-style-slides"
SLIDES.mkdir(exist_ok=True)
FONT = str(ROOT / "Arial.ttf")
BOLD = str(ROOT / "Arial Bold.ttf")
WIDTH, HEIGHT = 1080, 1920
BG = (13, 13, 13)
WHITE = (241, 241, 241)
REPLY_BLUE = (85, 172, 225)

# Text areas are measured on each original screenshot. Everything outside these
# areas — redactions, icons, counts and cropping — remains unchanged.
BOXES = {
    1: (12, 96, 945, 272),
    2: (56, 99, 930, 165),
    3: (55, 88, 945, 312),
    4: (55, 86, 945, 292),
    5: (55, 116, 945, 267),
    6: (74, 69, 950, 330),
    7: (56, 73, 945, 374),
    8: (46, 137, 930, 252),
    9: (84, 103, 950, 215),
    10: (105, 10, 1045, 966),
}


def wrap(draw, text, font, max_width):
    lines = []
    for paragraph in text.split("\n\n"):
        words = paragraph.split()
        current = ""
        for word in words:
            trial = word if not current else current + " " + word
            if draw.textlength(trial, font=font) <= max_width:
                current = trial
            else:
                if current:
                    lines.append(current)
                current = word
        if current:
            lines.append(current)
        lines.append(None)  # paragraph break
    if lines and lines[-1] is None:
        lines.pop()
    return lines


def fit_text(draw, text, max_width, max_height, final=False):
    start = 40 if final else 39
    for size in range(start, 23, -1):
        font = ImageFont.truetype(FONT, size)
        line_height = round(size * 1.27)
        paragraph_gap = round(size * 0.65)
        lines = wrap(draw, text, font, max_width)
        height = sum(paragraph_gap if line is None else line_height for line in lines)
        if height <= max_height:
            return font, lines, line_height, paragraph_gap, height
    raise RuntimeError("Text does not fit")


def render(index, item):
    original = Image.open(SOURCE / f"slide-{index:02d}.jpg").convert("RGB")
    image = original.copy()
    draw = ImageDraw.Draw(image)
    x1, y1, x2, y2 = BOXES[index]
    draw.rectangle((max(0, x1 - 8), max(0, y1 - 5), min(image.width, x2 + 8), min(image.height, y2 + 5)), fill=BG)
    font, lines, line_height, paragraph_gap, text_height = fit_text(
        draw, item["text"], x2 - x1, y2 - y1, final=index == 10
    )
    y = y1
    for line in lines:
        if line is None:
            y += paragraph_gap
        else:
            draw.text((x1, y), line, font=font, fill=WHITE)
            y += line_height

    if item.get("replies"):
        if index == 2:
            reply_box = (56, 288, 360, 337)
            reply_pos = (58, 294)
            reply_size = 34
        else:
            reply_box = (82, 348, 350, 397)
            reply_pos = (86, 353)
            reply_size = 34
        draw.rectangle(reply_box, fill=BG)
        draw.text(reply_pos, item["replies"], font=ImageFont.truetype(BOLD, reply_size), fill=REPLY_BLUE)

    # Match TikTok photo mode: original screenshot, full width, centered vertically.
    scale = WIDTH / image.width
    resized = image.resize((WIDTH, round(image.height * scale)), Image.Resampling.LANCZOS)
    canvas = Image.new("RGB", (WIDTH, HEIGHT), BG)
    canvas.paste(resized, (0, (HEIGHT - resized.height) // 2))
    path = SLIDES / f"german-original-{index:02d}.png"
    canvas.save(path, optimize=True)
    print(f"Slide {index:02d}: font {font.size}px, {path.stat().st_size} bytes")
    return path


def contact_sheet(paths):
    thumb_w, thumb_h = 270, 480
    sheet = Image.new("RGB", (thumb_w * 5, thumb_h * 2), (28, 28, 28))
    for i, path in enumerate(paths):
        im = Image.open(path).convert("RGB").resize((thumb_w, thumb_h), Image.Resampling.LANCZOS)
        sheet.paste(im, ((i % 5) * thumb_w, (i // 5) * thumb_h))
    path = OUT / "german-original-style-preview.jpg"
    sheet.save(path, quality=92)
    return path


def export(paths):
    ffmpeg = imageio_ffmpeg.get_ffmpeg_exe()
    durations = [item["duration"] for item in ITEMS]
    total = sum(durations)
    command = [ffmpeg, "-y", "-hide_banner", "-loglevel", "warning"]
    for path, duration in zip(paths, durations):
        command += ["-loop", "1", "-t", f"{duration:.3f}", "-i", str(path)]
    filters = []
    for i in range(len(paths)):
        filters.append(f"[{i}:v]fps=30,format=yuv420p,setsar=1[v{i}]")
    concat = "".join(f"[v{i}]" for i in range(len(paths)))
    filters.append(f"{concat}concat=n={len(paths)}:v=1:a=0[vout]")
    command += [
        "-filter_complex", ";".join(filters), "-map", "[vout]", "-an",
        "-c:v", "libx264", "-preset", "medium", "-crf", "19",
        "-movflags", "+faststart", "-t", f"{total:.3f}",
        str(OUT / "german-original-style-no-music.mp4"),
    ]
    subprocess.run(command, check=True)
    return OUT / "german-original-style-no-music.mp4", total


if __name__ == "__main__":
    paths = [render(i, item) for i, item in enumerate(ITEMS, start=1)]
    preview = contact_sheet(paths)
    print(f"Preview: {preview} ({preview.stat().st_size} bytes)")
    if "--video" in sys.argv:
        video, total = export(paths)
        print(f"Video: {video} ({video.stat().st_size} bytes), {total:.1f}s, no audio")
