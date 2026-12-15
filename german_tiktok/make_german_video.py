from pathlib import Path
import math
import random
import subprocess
import sys
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent
OUT = ROOT / "output"
SLIDES = OUT / "slides"
OUT.mkdir(exist_ok=True)
SLIDES.mkdir(exist_ok=True)
sys.path.insert(0, str(ROOT / "vendor"))
import imageio_ffmpeg

WIDTH, HEIGHT = 1080, 1920
BG = (13, 13, 13)
WHITE = (244, 244, 244)
MUTED = (190, 190, 190)
BLUE = (18, 174, 230)
REPLY_BLUE = (85, 172, 225)

FONT_PATH = str(ROOT / "Arial.ttf")
BOLD_PATH = str(ROOT / "Arial Bold.ttf")

ITEMS = [
    {
        "text": "Ich schaue Pornos, seit ich 11 bin, und jetzt bin ich 18. Ich gebe ehrlich zu, dass sie mein Leben ruiniert haben – und die heutige Gesellschaft macht es nicht gerade leichter.",
        "likes": "4,5 Tsd.", "duration": 5.5,
    },
    {
        "text": "Ich wünschte, ich wäre niemals auf Pornos gestoßen!",
        "likes": "10 Tsd.", "replies": "259 Antworten", "duration": 3.0,
    },
    {
        "text": "Ich habe meine Sucht überwunden, indem ich ihnen in die Augen geschaut habe. Wenn man genau hinsieht, wirken die meisten nicht glücklich. Und ich war es auch nicht. Es machte mich nicht glücklich, sie so unglücklich zu sehen – also habe ich aufgehört.",
        "likes": "650", "duration": 7.0,
    },
    {
        "text": "Mann, meine Pornosucht hat mein Leben wirklich zerstört. Ich wollte es einfach nicht wahrhaben und dachte, mir würde es nicht so ergehen wie anderen, die ebenfalls davon abhängig sind – nicht einmal den Schlimmsten unter ihnen.",
        "likes": "673", "duration": 6.0,
    },
    {
        "text": "Es ist Pornofirmen egal, wie sehr die Darsteller erniedrigt werden oder wie sehr sie das Gehirn der Zuschauer schädigen.",
        "likes": "193", "duration": 5.0,
    },
    {
        "text": "Ich habe Pornos mit 8 entdeckt und stelle mich jetzt, mit 20, meiner Sucht. Es ist ziemlich hart zu erkennen, wie stark dadurch mögliche Freundschaften und Beziehungen beeinträchtigt wurden. Ich arbeite jetzt an mir – viel Glück euch allen!",
        "likes": "310", "duration": 6.5,
    },
    {
        "text": "Im letzten Jahr war es ein ziemlicher Kampf für mich, mit Pornos aufzuhören. Sie haben meine sozialen Fähigkeiten zerstört und es mir schwer gemacht, echte Verbindungen zu Menschen aufzubauen. Manchmal befeuert die Einsamkeit die Sucht. Trotz all dieser Rückschläge gebe ich nicht auf.",
        "duration": 7.0,
    },
    {
        "text": "Ich habe dieses Problem, und es ist beschissen. Man sieht Menschen anders, es ruiniert das eigene Leben, und ich bin weniger glücklich.",
        "likes": "52", "duration": 4.5,
    },
    {
        "text": "Ich konnte meine Freundin nicht halten, weil Pornografie mein Sozialleben zerstört hat …",
        "likes": "734", "replies": "21 Antworten", "duration": 4.0,
    },
    {
        "text": "Ich schaue Pornos, seit ich 11 bin, und bin jetzt 19.\n\nErst vor Kurzem habe ich gemerkt, wie sehr sie mein Selbstbild, meine Denkweise, mein Selbstvertrauen und meinen Blick auf die Welt negativ beeinflusst haben. Im Moment fühlt es sich kurzfristig großartig an! Aber danach zahlt man langfristig einen hohen Preis. Vor allem die Beziehungen, die man gerade hat, leiden darunter.\n\nDoch zu erkennen, dass man ein Problem hat, ist der erste Schritt zur Lösung! Ich bin erst seit 6 Tagen abstinent, aber insgesamt bin ich mit allem zufriedener. Gedanken daran kommen noch hoch, aber ich fühle mich deshalb weder schuldig, noch bereue ich etwas. Es passiert einfach.\n\nEs tut wirklich gut zu wissen, dass ich nicht der Einzige bin, der dagegen kämpft. Wir schaffen das! Wir haben so viel, worauf wir uns freuen können! Ich liebe euch, Kings.",
        "duration": 15.0,
    },
]


def wrap_paragraph(draw, text, font, max_width):
    words = text.split()
    lines, current = [], ""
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
    return lines


def layout_text(draw, text, font, max_width, line_height, paragraph_gap):
    paragraphs = text.split("\n\n")
    blocks = []
    total_height = 0
    for p_index, paragraph in enumerate(paragraphs):
        lines = wrap_paragraph(draw, paragraph, font, max_width)
        blocks.append(lines)
        total_height += len(lines) * line_height
        if p_index < len(paragraphs) - 1:
            total_height += paragraph_gap
    return blocks, total_height


def draw_scribble(draw, index, y):
    rng = random.Random(800 + index)
    x = 25
    for row in range(4):
        yy = y + row * 19 + rng.randint(-5, 5)
        end = rng.randint(420, 650) - row * rng.randint(20, 45)
        points = []
        for xx in range(x - 60, end, 35):
            points.append((xx, yy + rng.randint(-7, 7)))
        points.append((end, yy + rng.randint(-4, 4)))
        draw.line(points, fill=BLUE, width=rng.randint(17, 24), joint="curve")
        radius = 9
        draw.ellipse((end - radius, points[-1][1] - radius, end + radius, points[-1][1] + radius), fill=BLUE)


def draw_comment_icons(draw, x, y, likes):
    # Simple outlined thumbs-up, matching the monochrome comment UI.
    draw.rounded_rectangle((x, y + 16, x + 10, y + 42), radius=2, outline=MUTED, width=3)
    points = [(x + 15, y + 40), (x + 15, y + 19), (x + 27, y + 15), (x + 35, y + 1),
              (x + 42, y + 3), (x + 39, y + 16), (x + 55, y + 16), (x + 60, y + 22),
              (x + 54, y + 41), (x + 20, y + 41)]
    draw.line(points, fill=MUTED, width=3, joint="curve")
    font = ImageFont.truetype(FONT_PATH, 35)
    draw.text((x + 78, y + 8), likes, font=font, fill=MUTED)
    # Reply bubble.
    bx = x + 245
    draw.rounded_rectangle((bx, y + 9, bx + 43, y + 38), radius=4, outline=MUTED, width=3)
    draw.line((bx + 10, y + 38, bx + 8, y + 49, bx + 23, y + 38), fill=MUTED, width=3)
    for offset in (13, 22, 31):
        draw.line((bx + offset, y + 22, bx + offset + 4, y + 22), fill=MUTED, width=2)


def render_slide(item, index):
    image = Image.new("RGB", (WIDTH, HEIGHT), BG)
    draw = ImageDraw.Draw(image)
    final = index == 10
    font_size = 42 if final else 51
    font = ImageFont.truetype(FONT_PATH, font_size)
    line_height = 54 if final else 69
    paragraph_gap = 28 if final else 0
    max_width = 920 if final else 910
    blocks, text_height = layout_text(draw, item["text"], font, max_width, line_height, paragraph_gap)

    extra_height = 0 if final else (150 if item.get("replies") else 90)
    content_height = text_height + (0 if final else 120) + extra_height
    if final:
        y = max(105, (HEIGHT - content_height) // 2 - 20)
    else:
        y = max(390, (HEIGHT - content_height) // 2 + 40)
        draw_scribble(draw, index, y - 105)

    x = 80 if final else 70
    for b_index, lines in enumerate(blocks):
        for line in lines:
            draw.text((x, y), line, font=font, fill=WHITE)
            y += line_height
        if b_index < len(blocks) - 1:
            y += paragraph_gap

    if not final and item.get("likes"):
        icon_y = y + 70
        draw_comment_icons(draw, x, icon_y, item["likes"])
        y = icon_y + 70
    if item.get("replies"):
        reply_font = ImageFont.truetype(BOLD_PATH, 39)
        draw.text((x, y + 30), item["replies"], font=reply_font, fill=REPLY_BLUE)

    number_font = ImageFont.truetype(FONT_PATH, 25)
    label = f"{index}/10"
    label_w = draw.textlength(label, font=number_font)
    draw.text((WIDTH - label_w - 52, HEIGHT - 70), label, font=number_font, fill=(100, 100, 100))

    path = SLIDES / f"german-{index:02d}.png"
    image.save(path, optimize=True)
    return path


def make_contact_sheet(paths):
    thumb_w, thumb_h = 270, 480
    sheet = Image.new("RGB", (thumb_w * 5, thumb_h * 2 + 70), (28, 28, 28))
    for i, path in enumerate(paths):
        im = Image.open(path).convert("RGB")
        im.thumbnail((thumb_w, thumb_h))
        x = (i % 5) * thumb_w
        y = (i // 5) * thumb_h
        sheet.paste(im, (x, y))
    path = OUT / "german-slides-preview.jpg"
    sheet.save(path, quality=90)
    return path


def make_video(paths):
    ffmpeg = imageio_ffmpeg.get_ffmpeg_exe()
    durations = [item["duration"] for item in ITEMS]
    total = sum(durations)
    command = [ffmpeg, "-y", "-hide_banner", "-loglevel", "warning"]
    for path, duration in zip(paths, durations):
        command += ["-loop", "1", "-t", f"{duration:.3f}", "-i", str(path)]
    command += ["-i", str(ROOT / "source" / "music.mp3")]

    filters = []
    for i in range(len(paths)):
        filters.append(f"[{i}:v]fps=30,format=yuv420p,setsar=1[v{i}]")
    concat_inputs = "".join(f"[v{i}]" for i in range(len(paths)))
    filters.append(f"{concat_inputs}concat=n={len(paths)}:v=1:a=0,fade=t=out:st={total - 0.6:.3f}:d=0.6[vout]")
    filters.append(f"[{len(paths)}:a]aloop=loop=-1:size=2147483647,atrim=0:{total:.3f},asetpts=PTS-STARTPTS,afade=t=in:st=0:d=0.4,afade=t=out:st={total - 1.0:.3f}:d=1.0[aout]")
    command += [
        "-filter_complex", ";".join(filters),
        "-map", "[vout]", "-map", "[aout]",
        "-c:v", "libx264", "-preset", "medium", "-crf", "20",
        "-c:a", "aac", "-b:a", "192k", "-movflags", "+faststart",
        "-t", f"{total:.3f}", str(OUT / "german-self-respect-slideshow.mp4"),
    ]
    subprocess.run(command, check=True)
    return total


if __name__ == "__main__":
    paths = [render_slide(item, i) for i, item in enumerate(ITEMS, start=1)]
    preview = make_contact_sheet(paths)
    print(f"Rendered {len(paths)} slides")
    print(f"Preview: {preview} ({preview.stat().st_size} bytes)")
    print(f"Slide 10: {paths[-1]} ({paths[-1].stat().st_size} bytes)")
    if "--video" in sys.argv:
        total = make_video(paths)
        video = OUT / "german-self-respect-slideshow.mp4"
        print(f"Video: {video} ({video.stat().st_size} bytes), duration {total:.1f}s")
