"""Unlure logo, round 4 (2026-11-29): Apple Liquid Glass icons ("like apple glass").

Each design is written as an Icon Composer file (.icon: icon.json + flat SVG layers), compiled with
Apple's own actool, and drawn at 1024 px by macOS itself (render_icon.swift), so the glass in the
pictures is the real system material, not an imitation. Open any .icon in Icon Composer
(Xcode > Open Developer Tool) to tune it; the same file goes straight into the Xcode projects.

Run:  python3 design/unlure-logo-2026-11-29/liquid/build_liquid.py
Out:  liquid/icons/*.icon, liquid/renders/*.png, ../liquid-glass-directions.png
"""
import json, os, shutil, subprocess, tempfile
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
ICONS, RENDERS = os.path.join(HERE, "icons"), os.path.join(HERE, "renders")

def c(hex_, a=1.0):
    h = hex_.lstrip("#")
    r, g, b = (int(h[i:i+2], 16) / 255 for i in (0, 2, 4))
    return f"extended-srgb:{r:.5f},{g:.5f},{b:.5f},{a:.5f}"

def svg(*paths):
    return ('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1024 1024" width="1024" height="1024">'
            + "".join(paths) + "</svg>")

# ---- shapes on the 1024 canvas ----
def sprout(color, s=1.0, dy=0):
    """Stem and two leaves; s scales around (512, 512)."""
    t = f'transform="translate({512*(1-s):.1f} {512*(1-s)+dy:.1f}) scale({s})"'
    return (f'<g {t} fill="{color}">'
            '<rect x="495" y="520" width="34" height="290" rx="17"/>'
            '<path d="M512 575C512 430 610 330 790 300C805 480 700 585 512 575Z"/>'
            '<path d="M512 625C505 520 430 445 245 430C238 570 340 640 512 625Z"/></g>')

def leaves_only(color, s=1.0, dy=0):
    t = f'transform="translate({512*(1-s):.1f} {512*(1-s)+dy:.1f}) scale({s})"'
    return (f'<g {t} fill="{color}">'
            '<path d="M512 760C512 560 630 400 820 340C840 560 720 720 512 760Z"/>'
            '<path d="M512 780C505 640 420 520 220 480C210 650 330 770 512 780Z"/></g>')

DOME = '<path d="M262 830V530A250 250 0 0 1 762 530V830Z" fill="{}" fill-opacity="0.28"/>'
BASE = '<rect x="214" y="846" width="596" height="40" rx="20" fill="{}"/>'
KNOB = '<circle cx="512" cy="262" r="26" fill="{}"/>'
SEED = '<ellipse cx="512" cy="740" rx="56" ry="72" fill="{}"/>'
POT = '<path d="M318 640H706C706 770 620 856 512 856C404 856 318 770 318 640Z" fill="{}"/>'

def group(layers, translucency=None, shadow=0.5):
    g = {"layers": layers, "shadow": {"kind": "neutral", "opacity": shadow}}
    if translucency is not None:
        g["translucency"] = {"enabled": True, "value": translucency}
    return g

def layer(name, glass=True):
    return {"glass": glass, "image-name": f"{name}.svg", "name": name}

def write_icon(key, bg, groups, files):
    path = os.path.join(ICONS, f"{key}.icon")
    shutil.rmtree(path, ignore_errors=True)
    os.makedirs(os.path.join(path, "Assets"))
    for name, body in files.items():
        open(os.path.join(path, "Assets", f"{name}.svg"), "w").write(body)
    doc = {"fill": bg, "groups": groups,
           "supported-platforms": {"circles": ["watchOS"], "squares": "shared"}}
    json.dump(doc, open(os.path.join(path, "icon.json"), "w"), indent=2)
    return path

def grad(top, bottom):
    return {"linear-gradient": [c(top), c(bottom)]}

DESIGNS = [
    # key, label, background, groups (front first), svg files
    ("1-glass-sprout", "Green glass sprout on black", grad("#2b261c", "#050504"),
     [group([layer("sprout")], 0.25)], {"sprout": svg(sprout("#8ccf52"))}),
    ("2-dome-sprout", "Frosted dome over a green sprout", grad("#23401c", "#08130a"),
     [group([layer("sprout")]), group([layer("dome")], 0.85, 0.2)],
     {"sprout": svg(sprout("#9ad65c", 0.62, 90)), "dome": svg(DOME.format("#ffffff"), BASE.format("#ffffff"))}),
    ("3-gold-sprout", "Gold glass sprout on black", grad("#262118", "#040403"),
     [group([layer("sprout")], 0.2)], {"sprout": svg(sprout("#e7c684"))}),
    ("4-light", "Green sprout on light glass", grad("#ffffff", "#e4ecdd"),
     [group([layer("sprout")], 0.15)], {"sprout": svg(sprout("#5aa636"))}),
    ("5-dome-seed", "Frosted dome with a gold seed", grad("#2b261c", "#050504"),
     [group([layer("seed")]), group([layer("dome")], 0.85, 0.2)],
     {"seed": svg(SEED.format("#e7c684")), "dome": svg(DOME.format("#ffffff"), KNOB.format("#ffffff"), BASE.format("#ffffff"))}),
    ("6-white-on-green", "White frosted leaves on green", grad("#7cc653", "#2c7a2b"),
     [group([layer("leaves")], 0.5)], {"leaves": svg(leaves_only("#ffffff"))}),
    ("7-pot", "Gold pot and green sprout", grad("#2b261c", "#050504"),
     [group([layer("sprout")]), group([layer("pot")], 0.1)],
     {"sprout": svg(sprout("#8ccf52", 0.72, -40)), "pot": svg(POT.format("#e7c684"))}),
    ("8-dome-pot", "Frosted dome over the gold pot", grad("#23401c", "#08130a"),
     [group([layer("sprout"), layer("pot")]), group([layer("dome")], 0.85, 0.2)],
     {"sprout": svg(sprout("#9ad65c", 0.5, 70)),
      "pot": svg('<g transform="translate(256 360) scale(0.5)">' + POT.format("#e7c684") + "</g>"),
      "dome": svg(DOME.format("#ffffff"), BASE.format("#ffffff"))}),
]

def compile_and_render(key, icon_path, work, renderer):
    out = os.path.join(work, key); os.makedirs(out, exist_ok=True)
    name = "I" + key.replace("-", "")
    shutil.copytree(icon_path, os.path.join(out, f"{name}.icon"))
    app = os.path.join(out, f"{name}.app", "Contents", "Resources"); os.makedirs(app)
    subprocess.run(["xcrun", "actool", os.path.join(out, f"{name}.icon"), "--compile", app,
                    "--platform", "macosx", "--minimum-deployment-target", "26.0", "--app-icon", name,
                    "--output-partial-info-plist", os.path.join(out, "p.plist")], check=True, capture_output=True)
    bundle = os.path.join(out, f"{name}.app")
    pngs = {}
    for look in ("light", "dark"):
        dst = os.path.join(RENDERS, f"{key}-{look}.png")
        subprocess.run([renderer, bundle, dst, "1024", name, look], check=True, capture_output=True)
        pngs[look] = dst
    return pngs

if __name__ == "__main__":
    os.makedirs(ICONS, exist_ok=True); os.makedirs(RENDERS, exist_ok=True)
    work = tempfile.mkdtemp(prefix="unlure-liquid-")
    renderer = os.path.join(work, "render_icon")
    subprocess.run(["swiftc", "-O", os.path.join(HERE, "render_icon.swift"), "-o", renderer], check=True)
    results = []
    for key, label, bg, groups, files in DESIGNS:
        path = write_icon(key, bg, groups, files)
        results.append((key, label, compile_and_render(key, path, work, renderer)))
        print("built", key)

    # review sheet: each icon big (light look), plus its dark look and a 64 px size
    T, GAP, cols = 320, 30, 4
    rows = (len(results) + cols - 1) // cols
    sheet = Image.new("RGB", (cols*(T + GAP) + GAP, rows*(T + 150) + 30), (236, 236, 238))
    d = ImageDraw.Draw(sheet)
    for i, (key, label, p) in enumerate(results):
        x, y = GAP + (i % cols)*(T + GAP), 20 + (i // cols)*(T + 150)
        big = Image.open(p["light"]).resize((T, T), Image.LANCZOS); sheet.paste(big, (x, y), big)
        dk = Image.open(p["dark"]).resize((90, 90), Image.LANCZOS); sheet.paste(dk, (x + 20, y + T + 6), dk)
        sm = Image.open(p["light"]).resize((48, 48), Image.LANCZOS); sheet.paste(sm, (x + 122, y + T + 28), sm)
        d.text((x + 186, y + T + 44), f"{i + 1}. {label}", fill=(30, 30, 30))
    sheet.save(os.path.join(HERE, "..", "liquid-glass-directions.png"))
    print("sheet ok")
