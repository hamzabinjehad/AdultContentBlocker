from pathlib import Path
import subprocess
import sys

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent
sys.path.insert(0, str(ROOT / "vendor"))
import imageio_ffmpeg

OUT = ROOT / "output"
CAPTIONS = OUT / "unlure-dark-captions"
FRAMES = OUT / "unlure-dark-review-frames"
CAPTIONS.mkdir(parents=True, exist_ok=True)
FRAMES.mkdir(parents=True, exist_ok=True)

WIDTH, HEIGHT = 1080, 1920
FPS = 30
DURATION = 20
SERIF = ROOT / "Georgia.ttf"
SERIF_BOLD = ROOT / "Georgia Bold.ttf"
SANS_BOLD = ROOT / "Arial Bold.ttf"
WHITE = (245, 242, 235, 255)
BLUE = (77, 163, 255, 255)

SCENE_A = OUT / "unlure-dark-scene-a.mp4"
SCENE_B = OUT / "unlure-dark-scene-b.mp4"
VOICE = OUT / "unlure-german-voice.aiff"
VIDEO = OUT / "unlure-dark-20s-german.mp4"
REVIEW = OUT / "unlure-dark-review.jpg"

CAPTION_DATA = [
    (0.0, 2.5, ["DU BIST NICHT", "DEIN IMPULS."], 88),
    (2.5, 5.5, ["Du musst nicht", "sofort handeln."], 88),
    (5.5, 8.0, ["Handy weglegen.", "Aufstehen."], 88),
    (8.0, 11.5, ["Zehn ruhige", "Atemzüge."], 94),
    (11.5, 15.5, ["Kämpfe nicht", "gegen dich selbst."], 88),
    (15.5, 20.0, ["Wähle deinen", "nächsten Schritt."], 88),
]


def text_size(draw, text, font):
    box = draw.textbbox((0, 0), text, font=font, stroke_width=1)
    return box[2] - box[0], box[3] - box[1]


def draw_tracked(draw, text, font, center_x, y, fill, tracking):
    widths = [draw.textlength(char, font=font) for char in text]
    total = sum(widths) + tracking * (len(text) - 1)
    x = center_x - total / 2
    for char, width in zip(text, widths):
        draw.text((round(x), y), char, font=font, fill=fill)
        x += width + tracking


def render_caption(index, lines, font_size):
    image = Image.new("RGBA", (WIDTH, HEIGHT), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)

    brand_font = ImageFont.truetype(str(SANS_BOLD), 29)
    draw_tracked(draw, "UNLURE", brand_font, WIDTH / 2, 142, (245, 242, 235, 225), 10)
    draw.rounded_rectangle((510, 199, 570, 204), radius=2, fill=BLUE)

    font = ImageFont.truetype(str(SERIF_BOLD), font_size)
    line_height = round(font_size * 1.18)
    text_height = line_height * len(lines)
    box_height = text_height + 156
    box_top = 510
    box_bottom = box_top + box_height

    draw.rounded_rectangle(
        (64, box_top, 1016, box_bottom),
        radius=30,
        fill=(4, 8, 15, 154),
        outline=(255, 255, 255, 25),
        width=2,
    )
    draw.rounded_rectangle((508, box_top + 40, 572, box_top + 46), radius=3, fill=BLUE)

    y = box_top + 82
    for line in lines:
        width, _ = text_size(draw, line, font)
        x = (WIDTH - width) / 2
        draw.text(
            (round(x), y),
            line,
            font=font,
            fill=WHITE,
            stroke_width=2,
            stroke_fill=(0, 0, 0, 150),
        )
        y += line_height

    path = CAPTIONS / f"caption-{index:02d}.png"
    image.save(path, optimize=True)
    print(f"Caption {index}: {path.name}")
    return path


def assemble(caption_paths):
    ffmpeg = imageio_ffmpeg.get_ffmpeg_exe()
    command = [ffmpeg, "-y", "-hide_banner", "-loglevel", "warning"]
    command += ["-i", str(SCENE_A), "-i", str(SCENE_B), "-i", str(VOICE)]
    for path in caption_paths:
        command += ["-loop", "1", "-framerate", str(FPS), "-i", str(path)]

    filters = [
        f"[0:v]scale={WIDTH}:{HEIGHT}:flags=lanczos,fps={FPS},format=yuv420p,setsar=1[a]",
        f"[1:v]scale={WIDTH}:{HEIGHT}:flags=lanczos,fps={FPS},format=yuv420p,setsar=1[b]",
        "[a][b]concat=n=2:v=1:a=0,tpad=stop_mode=clone:stop_duration=20[base]",
        "[2:a]aresample=48000,volume=1.12,apad=pad_dur=20[audio]",
    ]
    previous = "base"
    for i, (start, end, _, _) in enumerate(CAPTION_DATA):
        output = f"captioned{i}"
        filters.append(
            f"[{previous}][{i + 3}:v]overlay=0:0:enable='between(t,{start},{end})'[{output}]"
        )
        previous = output

    command += [
        "-filter_complex", ";".join(filters),
        "-map", f"[{previous}]",
        "-map", "[audio]",
        "-c:v", "libx264",
        "-preset", "medium",
        "-crf", "18",
        "-pix_fmt", "yuv420p",
        "-r", str(FPS),
        "-c:a", "aac",
        "-b:a", "192k",
        "-t", str(DURATION),
        "-movflags", "+faststart",
        str(VIDEO),
    ]
    subprocess.run(command, check=True)
    print(f"Video: {VIDEO} ({VIDEO.stat().st_size:,} bytes)")


def make_review_sheet():
    ffmpeg = imageio_ffmpeg.get_ffmpeg_exe()
    times = [1.0, 3.5, 6.5, 9.5, 13.0, 17.5]
    sheet = Image.new("RGB", (1080, 1280), (10, 12, 18))
    label_font = ImageFont.truetype(str(SANS_BOLD), 24)

    for i, seconds in enumerate(times):
        frame = FRAMES / f"frame-{seconds:04.1f}.png"
        subprocess.run(
            [
                ffmpeg, "-y", "-hide_banner", "-loglevel", "error",
                "-ss", str(seconds), "-i", str(VIDEO),
                "-frames:v", "1", "-vf", "scale=360:640", str(frame),
            ],
            check=True,
        )
        image = Image.open(frame).convert("RGB")
        label = ImageDraw.Draw(image)
        label.rounded_rectangle((12, 12, 92, 50), radius=8, fill=(0, 0, 0))
        label.text((23, 17), f"{seconds:g}s", font=label_font, fill=(255, 255, 255))
        sheet.paste(image, ((i % 3) * 360, (i // 3) * 640))

    sheet.save(REVIEW, quality=93)
    print(f"Review sheet: {REVIEW} ({REVIEW.stat().st_size:,} bytes)")


if __name__ == "__main__":
    for required in (SCENE_A, SCENE_B, VOICE, SERIF_BOLD, SANS_BOLD):
        if not required.exists():
            raise FileNotFoundError(required)
    captions = [render_caption(i, lines, size) for i, (_, _, lines, size) in enumerate(CAPTION_DATA)]
    assemble(captions)
    make_review_sheet()
