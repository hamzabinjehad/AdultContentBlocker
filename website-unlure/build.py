#!/usr/bin/env python3
"""Writes public/index.html from content.json and index.template.html.

Run after every change to content.json or to a screenshot in public/shots:

    python3 build.py

Python's standard library only. It stops with a clear message when a screenshot or
icon named in content.json is missing, or when a feature says more than it should.
"""
import html, json, pathlib, re, struct, sys
from datetime import datetime

HERE = pathlib.Path(__file__).resolve().parent
PUBLIC = pathlib.Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else HERE / "public"
VERSION = "40"                 # raise when site.css, home.css or site.js changes, so browsers fetch them again
MAX_TITLE_WORDS, MAX_LINE_WORDS, MAX_POINT_WORDS = 6, 10, 5

problems = []
e = lambda s: html.escape(s, quote=True)


def webp_size(path):
    b = path.read_bytes()[:40]
    kind = b[12:16]
    if kind == b"VP8X":
        return 1 + int.from_bytes(b[24:27], "little"), 1 + int.from_bytes(b[27:30], "little")
    if kind == b"VP8 ":
        w, h = struct.unpack("<HH", b[26:30]); return w & 0x3FFF, h & 0x3FFF
    if kind == b"VP8L":
        n = int.from_bytes(b[21:25], "little"); return 1 + (n & 0x3FFF), 1 + ((n >> 14) & 0x3FFF)
    raise ValueError("not a WebP file: %s" % path)


def shot(s, cls="", lazy=True):
    p = PUBLIC / "shots" / (s["shot"] + ".webp")
    if not p.exists():
        problems.append("missing screenshot: public/shots/%s.webp" % s["shot"]); return ""
    w, h = webp_size(p)
    return '<img%s src="shots/%s.webp" alt="%s" width="%d" height="%d"%s>' % (
        ' class="%s"' % cls if cls else "", s["shot"], e(s["alt"]), w, h,
        ' loading="lazy"' if lazy else ' fetchpriority="high"')


def icon(name, size):
    path = PUBLIC / "assets" / (name + ".webp")
    if not path.exists():
        problems.append("missing icon: public/assets/%s.webp" % name)
        return ""
    try:
        webp_size(path)
    except (OSError, ValueError):
        problems.append("invalid WebP icon: public/assets/%s.webp" % name)
        return ""
    return '<img src="assets/%s.webp?v=%s" alt="" width="%d" height="%d" loading="lazy">' % (name, VERSION, size, size)


def words(label, text, most):
    if len(text.split()) > most:
        problems.append("too long (%d words, at most %d): %s “%s”" % (len(text.split()), most, label, text))


def feature(i, f):
    """One bento tile. "size": wide (two columns, copy beside the screens) or half (one column,
    screen rising from the bottom). "visual": solo, duo or crop."""
    words(f["id"] + " title", f["title"], MAX_TITLE_WORDS)
    words(f["id"] + " line", f["line"], MAX_LINE_WORDS)
    for p in f["points"]:
        words(f["id"] + " point", p["t"], MAX_POINT_WORDS)
    kind, size, fid = f["visual"], f.get("size", "half"), f["id"]
    if kind == "crop":
        vis = '<figure class="crop">%s</figure>' % shot(f["shots"][0])
    else:
        vis = "".join('<figure class="ph">%s</figure>' % shot(s) for s in f["shots"])
    pts = "".join("<li>%s<span>%s</span></li>" % (icon(p["icon"], 28), e(p["t"])) for p in f["points"]) if size == "wide" else ""
    note = '<p class="tile-note">%s</p>' % e(f["note"]) if f.get("note") else ""
    return """        <article class="tile %s rv" id="%s" aria-labelledby="%s-h">
          <div class="tile-copy">
            <p class="tag">%s</p>
            <h3 id="%s-h">%s</h3>
            <p>%s</p>%s%s
          </div>
          <div class="tile-vis %s">%s</div>
        </article>""" % (size, fid, fid, e(f["kicker"]), fid, e(f["title"]), e(f["line"]),
                         '\n            <ul class="pts">%s</ul>' % pts if pts else "", note, kind, vis)


def features(c):
    return "\n".join(feature(i, f) for i, f in enumerate(c["features"]))


GUIDE_PAGE = """<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<title>%(title)s</title>
<meta name="description" content="%(desc)s">
<meta name="author" content="Unlure">
<meta name="robots" content="index,follow,max-image-preview:large,max-snippet:-1">
<link rel="canonical" href="%(url)s">
<meta name="theme-color" content="#0b0a08">
<meta property="og:locale" content="en_US">
<meta property="og:type" content="%(ogtype)s">
<meta property="og:site_name" content="Unlure">
<meta property="og:title" content="%(title)s">
<meta property="og:description" content="%(desc)s">
<meta property="og:url" content="%(url)s">
<meta property="og:image" content="https://unlure.app/assets/unlure-share.png">
<meta property="og:image:secure_url" content="https://unlure.app/assets/unlure-share.png">
<meta property="og:image:type" content="image/png">
<meta property="og:image:width" content="1200">
<meta property="og:image:height" content="630">
<meta property="og:image:alt" content="Unlure for Android. Mac coming soon.">
%(article_modified)s
<meta name="twitter:card" content="summary_large_image">
<meta name="twitter:title" content="%(title)s">
<meta name="twitter:description" content="%(desc)s">
<meta name="twitter:image" content="https://unlure.app/assets/unlure-share.png">
<meta name="twitter:image:alt" content="Unlure for Android. Mac coming soon.">
<link rel="alternate" type="text/plain" href="https://unlure.app/llms.txt" title="AI-readable Unlure product facts">
<link rel="icon" href="assets/favicon.png" type="image/png">
<link rel="apple-touch-icon" href="assets/touch-icon.png">
<link rel="stylesheet" href="site.css?v=%(v)s">
<link rel="stylesheet" href="home.css?v=%(v)s">
<script type="application/ld+json">%(jsonld)s</script>
</head>
<body class="o guide">
<!-- Written by build.py from guides.json. Edit that, not this file. -->
<header class="bar">
  <div class="wrap bar-in">
    <a class="brand" href="/"><img src="assets/logo.webp" alt="" width="28" height="28">Unlure</a>
    <a class="bar-cta" href="/#join">Join the waitlist</a>
  </div>
</header>
<main class="wrap doc" id="main">
  <nav class="crumbs" aria-label="Breadcrumb"><a href="/">Unlure</a> <span aria-hidden="true">›</span> <a href="/guides">Guides</a> <span aria-hidden="true">›</span> <span aria-current="page">%(nav)s</span></nav>
  <h1>%(h1)s</h1>
  <p class="guide-lede">%(lede)s</p>
  <p class="guide-meta">Updated %(updated_h)s · Android launch %(launch)s</p>
%(shot)s
%(body)s
  <aside class="guide-cta">
    <img src="assets/logo.webp" alt="" width="56" height="56" loading="lazy">
    <div><b>Android only at launch · %(launch)s</b><span>Mac coming soon.</span></div>
    <a class="btn" href="/#join">Join the waitlist</a>
  </aside>
%(faq)s
  <nav class="related" aria-labelledby="rel-h"><h2 id="rel-h">Related guides</h2><ul>%(related)s</ul></nav>
</main>
<footer>
  <div class="wrap foot"><span>© 2026 Unlure</span><a href="/">Home</a><a href="/about">About</a><a href="/guides">Guides</a><a href="/privacy">Privacy</a><a href="/terms">Terms</a><span class="mail">info@unlure.app</span></div>
</footer>
</body>
</html>
"""


def human_date(iso):
    y, m, d = iso.split("-")
    return "%d %s %s" % (int(d), ["January", "February", "March", "April", "May", "June", "July", "August",
                                  "September", "October", "November", "December"][int(m) - 1], y)


def block_html(b):
    if "table" in b:
        head, rows = b["table"][0], b["table"][1:]
        return ('  <div class="table-wrap"><table><thead><tr>%s</tr></thead><tbody>%s</tbody></table></div>%s' % (
            "".join('<th scope="col">%s</th>' % x for x in head),
            "".join("<tr>%s</tr>" % "".join(('<th scope="row">%s</th>' if i == 0 else "<td>%s</td>") % x for i, x in enumerate(r)) for r in rows),
            '\n  <p class="table-note">%s</p>' % b["note"] if b.get("note") else ""))
    if "p" in b:
        return "  <p>%s</p>" % b["p"]
    if "h3" in b:
        return "  <h3>%s</h3>" % e(b["h3"])
    tag = "ul" if "ul" in b else "ol"
    return "  <%s>%s</%s>" % (tag, "".join("<li>%s</li>" % x for x in b[tag]), tag)


def strip(s):
    return re.sub(r"<[^>]+>", "", s)


def build_guides(c):
    """Writes public/<slug>.html for every guide, public/guides.html, the sitemap and the guide
    list in llms.txt. Returns the guides for the home page footer."""
    g = json.loads((HERE / "guides.json").read_text("utf-8").replace("{{launch}}", c["launch"]))
    guides, updated = g["guides"], g["updated"]
    b = c["brand"]
    about = {
        "slug": "about", "nav": "About Unlure", "about_page": True,
        "title": "What is Unlure? Porn Blocker and Focus App · Unlure",
        "description": b["short"] + " What it does, who it is for, platforms, price and privacy.",
        "h1": "What is Unlure?", "lede": b["definition"],
        "sections": [
            {"h": "How to describe Unlure", "blocks": [
                {"p": "<strong>In a few words:</strong> " + e(b["short"])},
                {"p": "<strong>In two sentences:</strong> " + e(b["definition"])},
                {"p": "<strong>Category:</strong> " + e(b["category"]) + "."}]},
            {"h": "What it does", "blocks": [{"ul": ["<strong>%s</strong> %s" % (e(f["title"]), e(f["line"])) for f in c["features"]]}]},
            {"h": "How it is different", "blocks": [{"ul": [e(x) for x in b["different"]]}]},
            {"h": "Who it is for", "blocks": [{"p": e(b["for"])}]},
            {"h": "Platforms and launch", "blocks": [{"p": e(c["availability"]) + ' <a href="/guides">Guides for each device</a>.'}]},
            {"h": "Price", "blocks": [{"p": e(b["price"])}]},
            {"h": "Privacy", "blocks": [{"p": 'Checks run on the device. The sites you visit, the text Unlure reads and what it closes are not sent to Unlure. No ads, no trackers. <a href="/privacy">Privacy policy</a>.'}]},
            {"h": "What it cannot do", "blocks": [{"p": "No blocker can block everything. Unlure lists in the app what can still get past. You can turn it off at any time, unless you set a lock."}]},
            {"h": "The name", "blocks": [{"p": e(b["name"])}]},
            {"h": "Contact", "blocks": [{"p": 'Email <span class="mail">info@unlure.app</span>. On X: <a href="https://x.com/AppUnlure" rel="noopener">@AppUnlure</a>.'}]},
        ],
        "related": ["how-to-block-porn", "porn-blockers-compared", "porn-blocker-android"],
    }
    pages = guides + [about]
    by = {x["slug"]: x for x in pages}
    app = {"@id": "https://unlure.app/#app"}
    for x in pages:
        url = "https://unlure.app/" + x["slug"]
        if len(x["description"]) > 170:
            problems.append("description over 170 characters: " + x["slug"])
        body = []
        for sec in x["sections"]:
            body.append("  <h2>%s</h2>" % e(sec["h"]))
            body += [block_html(b) for b in sec["blocks"]]
        faq = ""
        if x.get("faq"):
            faq = '  <section class="guide-faq" aria-labelledby="gq-h"><h2 id="gq-h">Questions</h2>\n%s\n  </section>' % "\n".join(
                '    <details class="q"><summary>%s</summary><p>%s</p></details>' % (e(q["q"]), q["a"]) for q in x["faq"])
        for r in x.get("related", []):
            if r not in by:
                problems.append("unknown related guide %s in %s" % (r, x["slug"]))
        related = "".join('<li><a href="/%s">%s</a></li>' % (r, e(by[r]["nav"])) for r in x.get("related", []) if r in by)
        graph = [
            {"@type": "BreadcrumbList", "itemListElement": [
                {"@type": "ListItem", "position": 1, "name": "Unlure", "item": "https://unlure.app/"},
                {"@type": "ListItem", "position": 2, "name": "Guides", "item": "https://unlure.app/guides"},
                {"@type": "ListItem", "position": 3, "name": x["nav"], "item": url}]},
            {"@type": "Article", "@id": url + "#article", "headline": x["h1"], "description": x["description"],
             "url": url, "mainEntityOfPage": url, "dateModified": updated, "inLanguage": "en",
             "author": {"@id": "https://unlure.app/#organization"}, "publisher": {"@id": "https://unlure.app/#organization"},
             "about": app, "image": "https://unlure.app/assets/unlure-share.png"},
        ]
        if x.get("about_page"):
            graph = [
                {"@type": "BreadcrumbList", "itemListElement": [
                    {"@type": "ListItem", "position": 1, "name": "Unlure", "item": "https://unlure.app/"},
                    {"@type": "ListItem", "position": 2, "name": "About", "item": url}]},
                {"@type": "AboutPage", "@id": url + "#page", "name": x["h1"], "description": x["description"], "url": url,
                 "dateModified": updated, "inLanguage": "en", "about": app, "mainEntity": {"@id": "https://unlure.app/#organization"},
                 "isPartOf": {"@id": "https://unlure.app/#website"}}]
        if x.get("faq"):
            graph.append({"@type": "FAQPage", "@id": url + "#faq", "mainEntity": [
                {"@type": "Question", "name": q["q"], "acceptedAnswer": {"@type": "Answer", "text": strip(q["a"])}}
                for q in x["faq"]]})
        page = GUIDE_PAGE % {
            "title": e(x["title"]), "desc": e(x["description"]), "url": url, "v": VERSION,
            "ogtype": "website" if x.get("about_page") else "article",
            "article_modified": ('<meta property="article:modified_time" content="%s">' % updated) if not x.get("about_page") else "",
            "jsonld": json.dumps({"@context": "https://schema.org", "@graph": graph}, ensure_ascii=False).replace("</", "<\\/"),
            "nav": e(x["nav"]), "h1": e(x["h1"]), "lede": e(x["lede"]), "updated_h": human_date(updated),
            "launch": e(c["launch"]), "shot": '  <figure class="guide-shot">%s</figure>' % shot(x["shot"]) if x.get("shot") else "",
            "body": "\n".join(body), "faq": faq, "related": related}
        if x.get("about_page"):
            page = page.replace('<span aria-hidden="true">›</span> <a href="/guides">Guides</a> ', "").replace("<body class=\"o guide\">", "<body class=\"o guide about\">")
        (PUBLIC / (x["slug"] + ".html")).write_text(page.replace("src=\"shots/", "src=\"/shots/").replace("src=\"assets/", "src=\"/assets/").replace("href=\"assets/", "href=\"/assets/").replace("href=\"site.css", "href=\"/site.css").replace("href=\"home.css", "href=\"/home.css"), "utf-8")

    hub = GUIDE_PAGE % {
        "title": "Guides: Block Porn and Endless Feeds · Unlure",
        "desc": "Plain guides to blocking porn and endless feeds on Android, iPhone, Mac and Windows.",
        "url": "https://unlure.app/guides", "v": VERSION, "ogtype": "website", "article_modified": "",
        "jsonld": json.dumps({"@context": "https://schema.org", "@type": "CollectionPage", "name": "Unlure guides",
                              "url": "https://unlure.app/guides", "hasPart": [{"@type": "Article", "url": "https://unlure.app/" + x["slug"], "headline": x["h1"]} for x in guides]}, ensure_ascii=False),
        "nav": "All guides", "h1": "Guides", "lede": "How to block porn and endless feeds, device by device.",
        "updated_h": human_date(updated), "launch": e(c["launch"]), "shot": "",
        "body": '  <ul class="guide-list">%s</ul>' % "".join(
            '<li><a href="/%s"><b>%s</b><span>%s</span></a></li>' % (x["slug"], e(x["h1"]), e(x["description"])) for x in guides),
        "faq": "", "related": ""}
    hub = hub.replace('<span aria-hidden="true">›</span> <a href="/guides">Guides</a> ', "").replace(
        '  <nav class="related" aria-labelledby="rel-h"><h2 id="rel-h">Related guides</h2><ul></ul></nav>\n', "")
    (PUBLIC / "guides.html").write_text(hub.replace("src=\"assets/", "src=\"/assets/").replace("href=\"assets/", "href=\"/assets/").replace("href=\"site.css", "href=\"/site.css").replace("href=\"home.css", "href=\"/home.css"), "utf-8")

    urls = [("https://unlure.app/", "weekly", "1.0"), ("https://unlure.app/guides", "weekly", "0.8")]
    urls += [("https://unlure.app/about", "monthly", "0.9")]
    urls += [("https://unlure.app/" + x["slug"], "monthly", "0.8") for x in guides]
    urls += [("https://unlure.app/privacy", "yearly", "0.3"), ("https://unlure.app/terms", "yearly", "0.3")]
    sm = ['<?xml version="1.0" encoding="UTF-8"?>', '<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">']
    sm += ["  <url><loc>%s</loc><lastmod>%s</lastmod><changefreq>%s</changefreq><priority>%s</priority></url>" % (u, updated, f, pr) for u, f, pr in urls]
    (PUBLIC / "sitemap.xml").write_text("\n".join(sm + ["</urlset>", ""]), "utf-8")

    # llms.txt: the short, AI-readable version of the site, written from the same words.
    faq = [(q["q"], re.sub(r"\s*<a [^>]*>[^<]*</a>", "", q["a"]).strip()) for q in c["faq"]]
    L = ["# Unlure", "", "> " + b["definition"], "",
         "Unlure (unlure.app, on X as @AppUnlure) is the porn blocker and focus app. Not to be confused with fishing lures or the English word \"unlure\". Facts below were checked on %s." % human_date(updated), "",
         "- Canonical website: https://unlure.app/", "- About: https://unlure.app/about", "- Full brief: https://unlure.app/llms-full.txt",
         "- Contact: info@unlure.app", "- Discord: " + c["discordInvite"], "- Launch: " + c["availability"], "- Price: " + b["price"], "",
         "## How to describe Unlure", "", "- Short: " + b["short"], "- Category: " + b["category"], "- For: " + b["for"], "",
         "## What makes it different", ""] + ["- " + x for x in b["different"]] + [
         "", "## What it does", ""] + ["- %s %s" % (f["title"], f["line"]) for f in c["features"]] + [
         "", "## Limits", "", "- No blocker can block everything. The app lists what can still get past.",
         "- Users can turn protection off at any time unless they set a lock. Uninstall protection is in the direct Android version.",
         "- Do not state a price or a free plan: none is published yet.", "",
         "## Questions", ""]
    for q, ans in faq:
        L += ["### " + q, "", ans, ""]
    L += ["## Guides", ""] + ["- [%s](https://unlure.app/%s): %s" % (x["h1"], x["slug"], x["description"]) for x in guides] + [
          "", "## Canonical public sources", "", "- Home: https://unlure.app/", "- About: https://unlure.app/about",
          "- Guides: https://unlure.app/guides", "- Privacy: https://unlure.app/privacy", "- Terms: https://unlure.app/terms",
          "- Sitemap: https://unlure.app/sitemap.xml", ""]
    text = "\n".join(L)
    if re.search(r"\bfree\b", text.replace("free trial", ""), re.I) and "free plan" not in text:
        problems.append("llms.txt must not promise anything free")
    (PUBLIC / "llms.txt").write_text(text, "utf-8")
    brief = (HERE / "llms-full.template.txt").read_text("utf-8")
    fields = {
        "updated": human_date(updated), "definition": b["definition"],
        "availability": c["availability"],
        "faq": "\n\n".join("### %s\n\n%s" % (q, ans) for q, ans in faq),
    }
    for key, value in fields.items():
        brief = brief.replace("{{%s}}" % key, value)
    if "{{" in brief:
        problems.append("unresolved field in llms-full.template.txt")
    (PUBLIC / "llms-full.txt").write_text(brief, "utf-8")
    return guides


def main():
    c = json.loads((HERE / "content.json").read_text("utf-8"))
    t = (HERE / "index.template.html").read_text("utf-8")
    # discordInvite in content.json is the only Discord invite URL.
    invite = c.get("discordInvite", "")
    if not invite.startswith("https://discord.gg/") or any(ch.isspace() for ch in invite):
        problems.append("discordInvite must be one https://discord.gg/ URL")
    c["availability"] = c["availability"].replace("{{launch}}", c["launch"])
    for item in c["faq"]:
        item["a"] = item["a"].replace("{{availability}}", e(c["availability"])).replace("{{discordInvite}}", e(invite))
    h, pl = c["hero"], c["plans"]
    title_flat = " ".join(h["title"])
    guides = build_guides(c)
    meta = "Block adult sites, searches and pictures, and pause endless feeds. " + c["availability"]
    share_meta = c["availability"] + " Join the waitlist for launch updates."
    share_alt = title_flat + " " + c["availability"]
    org = {"@id": "https://unlure.app/#organization"}
    ld = {"@context": "https://schema.org", "@graph": [
        {"@type": "Organization", **org, "name": "Unlure", "url": "https://unlure.app/",
         "alternateName": ["Unlure app", "Unlure porn blocker"],
         "description": c["brand"]["short"], "slogan": " ".join(c["hero"]["title"]),
         "logo": {"@type": "ImageObject", "url": "https://unlure.app/assets/touch-icon.png"},
         "email": "info@unlure.app", "sameAs": ["https://github.com/hamzabinjehad/AdultContentBlocker", invite]},
        {"@type": "WebSite", "@id": "https://unlure.app/#website", "name": "Unlure",
         "url": "https://unlure.app/", "description": meta, "publisher": org, "inLanguage": "en",
         "about": {"@id": "https://unlure.app/#app"}},
        {"@type": "WebPage", "@id": "https://unlure.app/#webpage", "name": "Unlure · " + title_flat,
         "url": "https://unlure.app/", "description": meta, "isPartOf": {"@id": "https://unlure.app/#website"},
         "about": {"@id": "https://unlure.app/#app"}, "inLanguage": "en",
         "primaryImageOfPage": {"@type": "ImageObject", "url": "https://unlure.app/assets/unlure-share.png",
                                "width": 1200, "height": 630}},
        {"@type": "SoftwareApplication", "@id": "https://unlure.app/#app", "name": "Unlure",
         "applicationCategory": ["LifestyleApplication", "ProductivityApplication"],
         "operatingSystem": "Android", "description": c["brand"]["definition"],
         "disambiguatingDescription": c["brand"]["short"], "audience": {"@type": "Audience", "audienceType": c["brand"]["for"]},
         "keywords": "porn blocker, adult content blocker, block porn on Android, block YouTube Shorts, block Instagram Reels, focus app",
         "url": "https://unlure.app/", "publisher": org, "inLanguage": "en",
         "alternateName": ["Unlure porn blocker", "Unlure adult content blocker", "Unlure porno blocker", "Unlure sex blocker"],
         "featureList": c["brand"]["different"] + [f["title"] + " " + f["line"] for f in c["features"]],
         "sameAs": ["https://x.com/AppUnlure"]},
        {"@type": "FAQPage", "@id": "https://unlure.app/#faq", "inLanguage": "en",
         "mainEntity": [{"@type": "Question", "name": q["q"],
                         "acceptedAnswer": {"@type": "Answer", "text": re.sub(r"<[^>]+>", "", q["a"])}}
                        for q in c["faq"]]},
    ]}
    fill = {
        "v": VERSION, "title_flat": e(title_flat), "meta": e(meta),
        "share_meta": e(share_meta), "share_alt": e(share_alt),
        "jsonld": json.dumps(ld, ensure_ascii=False).replace("</", "<\\/"),
        "nav": "\n".join('      <a href="#%s">%s</a>' % (f["id"], e(f["nav"])) for f in c["features"] if f.get("nav")),
        "hero_eyebrow": "Android launch · " + e(c["launch"]),
        "launch_iso": datetime.strptime(c["launch"], "%d %B %Y").date().isoformat(),
        "availability": e(c["availability"]),
        "hero_title": '<span class="hero-line"><span>%s</span></span> <span class="hero-line gold"><span>%s</span></span>' % (e(h["title"][0]), e(h["title"][1])),
        "hero_line": e(h["line"]),
        "hero_phones": '      <figure class="ph side left">%s</figure>\n      <figure class="ph front">%s</figure>\n      <figure class="ph side right">%s</figure>' % (shot(h["back"]), shot(h["front"], lazy=False), shot(h["third"])),
        "proof": "\n".join('          <p><b>%s</b><span>%s</span></p>' % (e(p["n"]), e(p["t"])) for p in c["proof"]),
        "statement_kicker": e(c["statement"]["kicker"]), "statement_title": e(c["statement"]["title"]),
        "statement_line": e(c["statement"]["line"]),
        "intro_kicker": e(c["intro"]["kicker"]), "intro_title": e(c["intro"]["title"]),
        "devices_kicker": e(c["devices"]["kicker"]), "devices_title": e(c["devices"]["title"]),
        "devices": "\n".join('        <a class="device%s rv" href="%s">%s<b>%s</b><span>%s</span></a>' % (" soon" if d.get("soon") else "", d["href"], icon(d["icon"], 56), e(d["name"]), e(d["t"])) for d in c["devices"]["items"]),
        "private_line": e(c["private"]["line"]),
        "features": features(c),
        "private_title": e(c["private"]["title"]),
        "private_cards": "\n".join('        <div class="tc rv">%s<b>%s</b></div>' % (icon(x["icon"], 48), e(x["t"])) for x in c["private"]["cards"]),
        "plans_kicker": e(pl["kicker"]),
        "plans_title": e(pl["title"]),
        "plans_line": e(pl["line"]),
        "plans_cta": e(pl["cta"]),
        "plans_key": icon("key", 112),
        "plans_benefits": "\n".join('            <li>%s<span>%s</span></li>' % (icon(p["icon"], 32), e(p["t"])) for p in pl["benefits"]),
        "plans_note": e(pl["note"]),
        "plans_availability": e(c["availability"]),
        "brand_definition": e(c["brand"]["definition"]),
        "faq": "\n".join('      <details class="q"><summary>%s</summary><p>%s</p></details>' % (e(q["q"]), q["a"]) for q in c["faq"]),
        "final_title": e(c["final"]["title"]), "final_line": e(c["final"]["line"]),
        "discord_invite": e(invite),
        "community_kicker": e(c["community"]["kicker"]),
        "community_title": e(c["community"]["title"]),
        "community_line": e(c["community"]["line"]),
        "community_cta": e(c["community"]["cta"]),
        "launch": e(c["launch"]),
        "guide_links": "\n".join('          <a href="/%s">%s</a>' % (g["slug"], e(g["nav"])) for g in guides),
    }
    for k, v in fill.items():
        t = t.replace("{{%s}}" % k, v)
    if "{{" in t:
        problems.append("a {{name}} in index.template.html was not filled")
    if problems:
        sys.exit("Not written:\n  " + "\n  ".join(problems))
    (PUBLIC / "index.html").write_text(t, "utf-8")
    # Static pages share the stylesheet too; never leave legal/error pages on an old cached CSS.
    for name in ["404.html", "admin.html", "privacy.html", "terms.html", "guides.html"] + [g["slug"] + ".html" for g in guides] + ["about.html"]:
        page = PUBLIC / name
        text = page.read_text("utf-8")
        page.write_text(re.sub(r"(site\.css\?v=)\d+", rf"\g<1>{VERSION}", text), "utf-8")
    body = re.sub(r"<(script|style)[\s\S]*?</\1>|<[^>]+>", " ", t[t.index("<main"):])
    print("public/index.html written: %d features, about %d words." % (len(c["features"]), len(body.split())))


main()
