"""Small, dependency-free contracts for the generated Unlure website."""
from html.parser import HTMLParser
import json
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import unittest
from urllib.parse import urlsplit

ROOT = Path(__file__).resolve().parents[1]
PUBLIC = ROOT / "public"


class Page(HTMLParser):
    def __init__(self):
        super().__init__()
        self.ids = []
        self.references = []
        self.assets = []
        self.targets = []

    def handle_starttag(self, tag, attrs):
        a = dict(attrs)
        if a.get("id"):
            self.ids.append(a["id"])
        for key in ("aria-describedby", "aria-labelledby"):
            self.references.extend(a.get(key, "").split())
        if tag == "label" and a.get("for"):
            self.references.append(a["for"])
        for key in ("src", "href"):
            value = a.get(key, "")
            if value and not value.startswith(("#", "http:", "https:", "mailto:", "tel:")):
                self.assets.append(value)
        if a.get("target") == "_blank":
            self.targets.append(a.get("rel", ""))


class SiteContracts(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.html = (PUBLIC / "index.html").read_text("utf-8")
        cls.page = Page()
        cls.page.feed(cls.html)

    def test_ids_and_accessibility_references_resolve(self):
        self.assertEqual(len(self.page.ids), len(set(self.page.ids)), "Duplicate HTML id")
        missing = set(self.page.references) - set(self.page.ids)
        self.assertFalse(missing, f"Broken label/ARIA references: {sorted(missing)}")

    def test_local_assets_exist(self):
        missing = []
        for value in self.page.assets:
            path = urlsplit(value).path
            candidate = PUBLIC / path.lstrip("/")
            if path.startswith("/") and "." not in path.rsplit("/", 1)[-1] and path != "/":
                candidate = PUBLIC / (path.lstrip("/") + ".html")  # Cloudflare serves /privacy from privacy.html
            if not candidate.is_file():
                missing.append(value)
        self.assertFalse(missing, f"Missing local assets: {missing}")

    def test_external_blank_links_do_not_get_opener_access(self):
        self.assertTrue(self.page.targets)
        self.assertTrue(all("noopener" in rel.split() for rel in self.page.targets))

    def test_waitlist_has_live_feedback_and_a_reset(self):
        for element_id in ("wl-live", "wl-msg", "wl-confirmed", "wl-typo", "wl-reset", "wl-copy"):
            self.assertIn(f'id="{element_id}"', self.html)
        self.assertRegex(self.html, r'id="wl-live"[^>]*aria-live="polite"')
        self.assertRegex(self.html, r'id="wl-msg"[^>]*aria-live="polite"')

    def test_asset_versions_match_the_generator(self):
        version = re.search(r'^VERSION = "(\d+)"', (ROOT / "build.py").read_text("utf-8"), re.M).group(1)
        for name in ("index.html", "404.html", "admin.html", "privacy.html", "terms.html"):
            text = (PUBLIC / name).read_text("utf-8")
            self.assertIn(f"site.css?v={version}", text, name)
        self.assertIn(f"site.js?v={version}", self.html)

    def test_motion_and_form_states_have_css(self):
        css = (PUBLIC / "site.css").read_text("utf-8")
        for selector in (".wl-note.bad", ".wl-typo", ".wl-reset", '[data-state="copied"]',
                         '[aria-invalid="true"]', "prefers-reduced-motion: reduce"):
            self.assertIn(selector, css)

    def test_unlimited_lists_real_benefits_and_store_management(self):
        section = self.html.split('id="unlimited"', 1)[1].split("</section>", 1)[0]
        for text in ("Unlure Unlimited", "Unlimited Focus", "Every app rule", "Full history", "Sunday report",
                     "Manage or cancel in the store where you joined.",
                     "Android is coming soon, with launch planned for January 2027. Mac, iPhone, Windows and browser extensions are coming soon."):
            self.assertIn(text, section)
        self.assertNotIn("Coming", section)
        self.assertNotIn("multi-device", section.lower())
        self.assertNotIn("Unlimited Focus, every app rule, your full history", section, "benefits must not be repeated as a second sentence")
        self.assertNotIn('class="where2"', section, "four decorative platform tiles were replaced by one availability line")
        css = (PUBLIC / "site.css").read_text("utf-8")
        for obsolete in (".plans2", ".plan2", ".price2", ".where2", ".pf2"):
            self.assertNotIn(obsolete, css, f"unused premium CSS remains: {obsolete}")
        self.assertRegex(css, r"\.unlimited-availability \{[^}]*color: var\(--sub\)",
                         "launch dates are essential information, not faint decoration")
        self.assertIn('href="https://unlure.app/#unlimited"', (ROOT.parent / "extension/unrot/settings.html").read_text("utf-8"))

    def test_android_is_the_only_launch_platform(self):
        graph = json.loads(re.search(r'<script type="application/ld\+json">(.*?)</script>', self.html, re.S).group(1))["@graph"]
        app = next(item for item in graph if item["@type"] == "SoftwareApplication")
        self.assertEqual(app["operatingSystem"], "Android")
        self.assertIn("Android coming soon", self.html)
        platforms = self.html.split('class="platforms" aria-label="Coming soon">')[1].split('</ul>')[0]
        for name in ("Android", "Mac", "iPhone", "Windows", "Browser extension"):
            self.assertIn(f">{name}</a>", platforms)
            self.assertIn(f"<b>{name}</b>", self.html)
        self.assertIn('href="/porn-blocker-extension"', platforms)
        self.assertIn('class="device soon rv" href="/porn-blocker-mac"', self.html)
        self.assertNotIn("data-launch=", self.html)
        self.assertNotRegex(self.html.split("</head>")[0].split("<script")[0], r"Android|Mac|1 January 2027")
        mac = (PUBLIC / "porn-blocker-mac.html").read_text("utf-8")
        self.assertIn("Unlure for Mac is coming soon", mac)
        self.assertIn("Android coming soon", mac)
        for name in ("llms.txt", "llms-full.txt", "about.html", "index.html"):
            self.assertIn("Android is coming soon, with launch planned for January 2027. Mac, iPhone, Windows and browser extensions are coming soon.",
                          (PUBLIC / name).read_text("utf-8"), name)
        for path in [*PUBLIC.glob("*.html"), *PUBLIC.glob("llms*.txt"), PUBLIC / "site.js"]:
            page = path.read_text("utf-8")
            self.assertNotRegex(page, r"Android and Mac (?:on|from|launch)|Mac: 1 January|early 2027|Android, macOS", path.name)
            self.assertNotIn("{{", page, path.name)

    def test_build_rejects_a_corrupt_unlimited_image(self):
        with tempfile.TemporaryDirectory() as tmp:
            public = Path(tmp) / "public"
            shutil.copytree(PUBLIC, public)
            (public / "assets" / "key.webp").write_bytes(b"not a WebP image")
            result = subprocess.run(
                [sys.executable, str(ROOT / "build.py"), str(public)],
                cwd=ROOT, capture_output=True, text=True, check=False,
            )
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("invalid WebP icon: public/assets/key.webp", result.stderr)

    def test_search_and_ai_discovery_files_are_connected(self):
        self.assertIn('name="robots" content="index,follow,max-image-preview:large', self.html)
        self.assertIn('hreflang="x-default"', self.html)
        match = re.search(r'<script type="application/ld\+json">(.*?)</script>', self.html, re.S)
        self.assertIsNotNone(match)
        schema = json.loads(match.group(1))
        types = {item["@type"] for item in schema["@graph"]}
        self.assertEqual(types, {"Organization", "WebSite", "WebPage", "SoftwareApplication", "FAQPage"})
        self.assertIn('content="https://unlure.app/assets/unlure-share.png?v=', self.html)
        self.assertIn('property="og:image:secure_url"', self.html)
        self.assertIn('property="og:image:alt"', self.html)
        self.assertIn('name="twitter:image:alt"', self.html)
        self.assertTrue((PUBLIC / "assets" / "unlure-share.png").is_file())
        self.assertIn('type="text/plain" href="https://unlure.app/llms.txt"', self.html)
        llms = (PUBLIC / "llms.txt").read_text("utf-8")
        self.assertIn("Canonical website: https://unlure.app/", llms)
        self.assertIn("No blocker can block everything.", llms)
        self.assertIn("https://unlure.app/sitemap.xml", (PUBLIC / "robots.txt").read_text("utf-8"))
        self.assertIn("2026-12-13", (PUBLIC / "sitemap.xml").read_text("utf-8"))
        robots = (PUBLIC / "robots.txt").read_text("utf-8")
        self.assertIn("User-agent: OAI-SearchBot", robots)
        self.assertIn("User-agent: ChatGPT-User", robots)
        full = (PUBLIC / "llms-full.txt").read_text("utf-8")
        self.assertIn("## Frequently asked questions", full)
        self.assertIn("No blocker can block everything.", full)
        self.assertIn("https://unlure.app/llms-full.txt", llms)
        for phrase in ("adult content blocker", "porno blocker", "sex blocker", "undeletable blocker"):
            self.assertIn(phrase, self.html.lower())
        self.assertIn("optional uninstall protection", self.html)
        self.assertNotIn("undeleteable", self.html.lower())

    def test_home_statement_uses_content_height(self):
        css = (PUBLIC / "home.css").read_text("utf-8")
        rule = css.split(".o .statement {", 1)[1].split("}", 1)[0]
        self.assertIn("min-height: 0", rule)
        self.assertIn("margin-bottom: 0", rule)

    def test_no_placeholder_links_or_hidden_scroll_statement(self):
        self.assertNotIn('href="#"', self.html)
        self.assertIn("data-word-reveal", self.html)
        css = (PUBLIC / "site.css").read_text("utf-8")
        self.assertIn(".js .reveal-word", css)

    def test_platforms_follow_email_and_allow_multiple_choices(self):
        first = self.html.split('id="wl-1"', 1)[1].split("</form>", 1)[0]
        second = self.html.split('id="wl-2"', 1)[1].split("</form>", 1)[0]
        self.assertNotIn('name="platforms"', first)
        self.assertNotIn("hero-platforms", self.html)
        self.assertIn("Choose all that apply", second)
        self.assertEqual(second.count('type="checkbox" name="platforms"'), 5)
        self.assertIn(".top #wl-2 .wl-plat", (PUBLIC / "site.css").read_text("utf-8"))
        worker = (ROOT / "src" / "index.js").read_text("utf-8")
        self.assertIn("data.platforms.filter", worker)
        self.assertIn("platforms.join(',')", worker)

    def test_discord_community_uses_one_invite(self):
        url = "https://discord.gg/BCTGCeadJS"
        raw = (ROOT / "content.json").read_text("utf-8")
        content = json.loads(raw)
        self.assertEqual(content["discordInvite"], url)
        self.assertEqual(raw.count(url), 1, "the invite URL lives only in content.json")
        for name in ("build.py", "index.template.html", "public/home.css", "public/site.css"):
            self.assertNotIn(url, (ROOT / name).read_text("utf-8"), name)
        self.assertEqual(self.html.count(f'href="{url}"'), 3)
        for snippet in self.html.split(f'href="{url}"')[1:]:
            head = snippet[:160]
            self.assertIn('target="_blank"', head)
            self.assertIn('rel="noopener"', head)
        footer = self.html.split("<footer>", 1)[1]
        self.assertIn(">Discord community<span class=\"sr\">: join now", footer)
        self.assertIn("Join the Discord community now", self.html)
        self.assertIn("The community is open now.", self.html)
        self.assertIn('href="#community"', self.html)
        self.assertNotIn('id="countdown"', self.html)
        self.assertIn("Is there a community?", self.html)
        section = self.html.split('id="community"', 1)[1].split("</section>", 1)[0]
        self.assertIn("You don’t have to do this alone.", section)
        self.assertIn("Free, private, and moderated.", section)
        self.assertNotRegex(section, r"January|2027|Android and Mac")
        faq = self.html.split("<summary>Is there a community?</summary>", 1)[1].split("</details>", 1)[0]
        self.assertNotRegex(faq, r"January|2027|Android and Mac")
        self.assertIn(url, (PUBLIC / "llms.txt").read_text("utf-8"))

    def test_rejected_marketing_claims_are_not_rendered(self):
        llms = (PUBLIC / "llms.txt").read_text("utf-8")
        for text in ("Open source", "3 days free", "Three days free", "Join free", "Free to join"):
            self.assertNotIn(text, self.html)
            self.assertNotIn(text, llms)

    def test_every_feature_is_a_bento_tile_with_safe_motion(self):
        # Opal-style home (12 Dec 2026): each feature is one tile in the bento grid.
        for feature_id in ("block", "lock", "time", "focus", "help", "tree"):
            self.assertRegex(self.html, rf'<article class="tile (?:wide|half)[^"]*" id="{feature_id}"')
        self.assertIn('class="bento-grid"', self.html)
        self.assertIn('href="home.css?v=', self.html)
        self.assertIn("data-word-reveal", self.html)
        css = (PUBLIC / "site.css").read_text("utf-8")
        home = (PUBLIC / "home.css").read_text("utf-8")
        self.assertIn(".js .reveal-word { opacity: .4; }", css)
        self.assertIn("prefers-reduced-motion", home)

    def test_preview_scripts_forward_to_the_existing_worker(self):
        package = json.loads((ROOT / "package.json").read_text("utf-8"))
        self.assertIn("wrangler dev", package["scripts"]["dev"])
        self.assertIn("build.py", package["scripts"]["build"])


if __name__ == "__main__":
    unittest.main()
