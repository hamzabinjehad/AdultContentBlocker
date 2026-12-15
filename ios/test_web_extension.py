import hashlib
from html.parser import HTMLParser
import json
from pathlib import Path
import subprocess
import tempfile
import unittest

from cryptography.hazmat.primitives import serialization
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey

import prepare_web_extension as scanner
from network.publish import Rejected


class SafariWebExtensionTests(unittest.TestCase):
    def fixture(self, root, payload=None):
        key = Ed25519PrivateKey.generate()
        public = key.public_key().public_bytes(serialization.Encoding.Raw, serialization.PublicFormat.Raw)
        (root / "blocklist").mkdir()
        (root / "seed").mkdir()
        (root / "extension/seed").mkdir(parents=True)
        (root / "blocklist/public_key.hex").write_text(public.hex())
        payload = payload if payload is not None else {
            "version": 1, "terms": [{"t": "fixture", "w": 4}],
            "negatives": [{"t": "medical", "w": -2}], "exempt_domains": ["wikipedia.org"]}
        raw = json.dumps(payload, separators=(",", ":")).encode()
        (root / "seed/terms.json").write_bytes(raw)
        (root / "extension/seed/terms.json").write_bytes(raw)
        manifest = json.dumps({"schema": 1, "version": 1, "core_domain_count": 1,
            "artifacts": {"domains_core.txt": {"sha256": "0" * 64, "bytes": 1},
                          "terms.json": {"sha256": hashlib.sha256(raw).hexdigest(), "bytes": len(raw)}}}).encode()
        (root / "seed/manifest.json").write_bytes(manifest)
        (root / "seed/manifest.json.sig").write_text(key.sign(manifest).hex())
        return raw

    def test_verified_terms_accepts_only_signed_matching_seed(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            raw = self.fixture(root)
            self.assertEqual(scanner.verified_terms(root), (raw, 1))
            (root / "seed/terms.json").write_bytes(raw + b" ")
            with self.assertRaises(Rejected): scanner.verified_terms(root)

    def test_scanner_rejects_bad_signature_and_canonical_extension_drift(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            self.fixture(root)
            signature = (root / "seed/manifest.json.sig").read_text()
            (root / "seed/manifest.json.sig").write_text("00" * 64)
            with self.assertRaises(Rejected): scanner.verified_terms(root)
            (root / "seed/manifest.json.sig").write_text(signature)
            (root / "extension/seed/terms.json").write_text("{}")
            with self.assertRaises(Rejected): scanner.verified_terms(root)

    def test_signed_empty_malformed_wrong_version_terms_are_rejected(self):
        valid = {"version": 1, "terms": [{"t": "fixture", "w": 4}],
                 "negatives": [], "exempt_domains": []}
        for patch in [{"terms": []}, {"terms": None}, {"version": 2}, {"version": True},
                      {"terms": [{"t": "fixture", "w": True}]},
                      {"terms": [{"t": "fixture", "w": -2}]},
                      {"terms": [{"t": "fixture", "w": float("inf")}]},
                      {"terms": [{"t": "", "w": 2}]},
                      {"negatives": [{"t": "medical", "w": 0}]},
                      {"exempt_domains": ["wikipedia.org/path"]}]:
            with self.subTest(patch=patch), tempfile.TemporaryDirectory() as temporary:
                root = Path(temporary)
                self.fixture(root, dict(valid, **patch))
                with self.assertRaises(Rejected): scanner.verified_terms(root)

    def test_intent_model_is_staged_only_when_it_matches_its_record(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            (root / "extension/intent").mkdir(parents=True)
            model = b"HINT1" + b"\x00" * 64
            (root / "extension/intent/intent.bin").write_bytes(model)
            record = {"sha256": hashlib.sha256(model).hexdigest(), "bytes": len(model)}
            (root / "extension/intent/intent.json").write_text(json.dumps(record))
            self.assertEqual(scanner.verified_intent(root), model)
            (root / "extension/intent/intent.bin").write_bytes(model + b"\x00")
            with self.assertRaises(Rejected): scanner.verified_intent(root)
            other = b"OTHER" + b"\x00" * 64
            (root / "extension/intent/intent.bin").write_bytes(other)
            (root / "extension/intent/intent.json").write_text(json.dumps(
                {"sha256": hashlib.sha256(other).hexdigest(), "bytes": len(other)}))
            with self.assertRaises(Rejected): scanner.verified_intent(root)
            (root / "extension/intent/intent.json").write_text("{}")
            with self.assertRaises(Rejected): scanner.verified_intent(root)

    def test_staged_resources_equal_canonical_sources_and_metadata(self):
        with tempfile.TemporaryDirectory() as temporary:
            output = Path(temporary)
            metadata = scanner.stage(output)
            visual = scanner.verified_visual_resources()
            self.assertEqual(set(metadata["resources"]), set(scanner.RESOURCES) | {"seed/terms.json", "intent/intent.bin"} | set(visual))
            for name, entry in metadata["resources"].items():
                raw = (output / name).read_bytes()
                self.assertGreater(len(raw), 0)
                self.assertEqual(len(raw), entry["bytes"])
                self.assertEqual(hashlib.sha256(raw).hexdigest(), entry["sha256"])
                source = scanner.RESOURCES.get(name, f"extension/{name}" if name.startswith(("visual/", "intent/")) else "seed/terms.json")
                self.assertEqual(raw, (scanner.ROOT / source).read_bytes())
            self.assertFalse((output / "rules").exists())
            self.assertFalse((output / "public_key.hex").exists())
            self.assertFalse((output / "visual/node_modules").exists())
            self.assertFalse((output / "visual/engine.js").exists())
            self.assertFalse((output / "visual/offscreen.html").exists())
            self.assertFalse((output / "visual/package.json").exists())

    def test_unrot_edition_stages_the_scanner_and_every_file_its_pages_import(self):
        import re
        with tempfile.TemporaryDirectory() as temporary:
            output = Path(temporary)
            metadata = scanner.stage(output, edition="unrot")
            resources = scanner.edition_resources("unrot")
            visual = scanner.verified_visual_resources()
            self.assertEqual(set(metadata["resources"]), set(resources) | {"seed/terms.json", "intent/intent.bin"} | set(visual))
            for name, source in resources.items():
                self.assertEqual((output / name).read_bytes(), (scanner.ROOT / source).read_bytes(), name)
            # The scanner is Hisn's own background, byte for byte, and the edition is Unrot.
            self.assertEqual((output / "scanner.js").read_bytes(),
                             (scanner.ROOT / "ios/HisnWebExtension/background.js").read_bytes())
            self.assertIn('"unrot"', (output / "edition.js").read_text())
            # Every relative import and every page's script, style and picture is in the bundle.
            missing = []
            for path in output.rglob("*"):
                if path.suffix == ".js" and "visual" not in path.parts:
                    for match in re.finditer(r"""(?:import|export)\s[^;]*?from\s+["'](\.[^"']+)["']|import\s+["'](\.[^"']+)["']""",
                                             path.read_text(errors="ignore")):
                        target = (path.parent / (match.group(1) or match.group(2))).resolve()
                        if not target.is_file(): missing.append((path.name, match.group(1) or match.group(2)))
                if path.suffix == ".html":
                    for match in re.finditer(r'(?:src|href)="([^"#:]+)"', path.read_text()):
                        if not (path.parent / match.group(1)).resolve().is_file(): missing.append((path.name, match.group(1)))
            self.assertEqual(missing, [])
            # Chrome-only machinery never ships to Safari.
            for name in ["rules", "public_key.hex", "worker/native.js", "worker/rules.js", "worker/scanners.js",
                         "options.html", "options.js", "options.css", "options.html.bak"]:
                self.assertFalse((output / name).exists(), name)
            # Unlure's own settings page takes the place of Hisn's options page.
            for name in ["unrot/settings.html", "unrot/settings.js", "unrot/settings.css", "unrot/settings-model.js",
                         "unrot/blocked-life.js", "content/short-video.js", "content/short-video-gate.js"]:
                self.assertTrue((output / name).is_file(), name)
            harness = output / "unrot_web_extension.test.js"
            harness.write_bytes((scanner.ROOT / "ios/unrot_web_extension.test.js").read_bytes())
            jsc = "/System/Library/Frameworks/JavaScriptCore.framework/Versions/A/Helpers/jsc"
            result = subprocess.run([jsc, "-m", harness.name], cwd=output, capture_output=True, text=True, timeout=120)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn("Unlure Safari extension checks passed", result.stdout)

    def test_unrot_manifest_adds_only_the_popup_alarms_the_app_link_and_the_page_script(self):
        hisn = json.loads((scanner.ROOT / scanner.RESOURCES["manifest.json"]).read_text())
        unrot = json.loads((scanner.ROOT / scanner.UNROT_OVERRIDES["manifest.json"]).read_text())
        self.assertEqual(unrot["manifest_version"], 3)
        self.assertEqual(unrot["background"], hisn["background"])
        # nativeMessaging reaches the Unlure app's own handler on the same phone (UnlureSafariLink).
        self.assertEqual(unrot["permissions"], ["storage", "alarms", "nativeMessaging"])
        self.assertEqual(unrot["host_permissions"], hisn["host_permissions"])
        self.assertEqual(unrot["content_scripts"][:2], hisn["content_scripts"])
        self.assertEqual(unrot["content_scripts"][2], {"matches": ["http://*/*", "https://*/*"],
            "js": ["unrot/calm-sites.js", "unrot/page.js"], "css": ["unrot/page.css"],
            "run_at": "document_start", "all_frames": False})
        self.assertEqual(unrot["action"]["default_popup"], "unrot/popup.html")
        self.assertEqual(unrot["options_ui"], {"page": "unrot/settings.html", "open_in_tab": True})
        # Short videos: a static script on the five sites, held back by its gate until chosen.
        self.assertEqual(len(unrot["content_scripts"]), 4)
        self.assertEqual(unrot["content_scripts"][3], {
            "matches": ["*://*.youtube.com/*", "*://*.instagram.com/*", "*://*.facebook.com/*",
                        "*://*.snapchat.com/*", "*://*.tiktok.com/*"],
            "js": ["content/short-video-gate.js", "content/short-video.js"],
            "run_at": "document_start", "all_frames": False})
        self.assertIn("blocked.html", unrot["web_accessible_resources"][0]["resources"])
        self.assertEqual(unrot["content_security_policy"], hisn["content_security_policy"])
        for key in ["key", "declarative_net_request"]: self.assertNotIn(key, unrot)
        for permission in ["offscreen", "scripting", "tabs"]:
            self.assertNotIn(permission, unrot["permissions"])
        with self.assertRaises(Rejected): scanner.edition_resources("other")

    def test_unrot_short_video_sites_match_chrome(self):
        import re
        unrot = json.loads((scanner.ROOT / scanner.UNROT_OVERRIDES["manifest.json"]).read_text())
        source = (scanner.ROOT / "extension/worker/scanners.js").read_text()
        chrome = re.search(r'id: "hisn-short-video".*?matches: \[([^\]]*)\]', source, re.S).group(1)
        chrome_sites = re.findall(r'"([^"]+)"', chrome)
        # Chrome's in-page sites, plus TikTok, which Chrome closes with a network rule instead.
        self.assertEqual(unrot["content_scripts"][3]["matches"], chrome_sites + ["*://*.tiktok.com/*"])
        gate = (scanner.ROOT / "ios/UnrotWebExtension/short-video-gate.js").read_text()
        self.assertIn("blockShortVideo === true", gate)
        self.assertIn('"blocked.html?reason=shortvideo"', gate)
        self.assertIn("HisnShortVideoGate", (scanner.ROOT / "extension/content/short-video.js").read_text())

    def test_unrot_closed_page_is_chromes_living_page_with_the_app_link(self):
        class Page(HTMLParser):
            def __init__(self):
                super().__init__()
                self.ids, self.scripts, self.links = {}, [], []

            def handle_starttag(self, tag, attrs):
                attrs = dict(attrs)
                if "id" in attrs: self.ids[attrs["id"]] = (tag, attrs)
                if tag == "script": self.scripts.append(attrs.get("src"))
                if tag == "a": self.links.append(attrs.get("href"))

        safari, chrome = Page(), Page()
        safari.feed((scanner.ROOT / "ios/UnrotWebExtension/blocked.html").read_text())
        chrome.feed((scanner.ROOT / "extension/unrot/blocked.page").read_text())
        # Every element Chrome's page script and the jar's life reach for is here too.
        self.assertEqual(set(chrome.ids) - set(safari.ids), set())
        self.assertEqual(safari.ids["unrot-blocked"][0], "body")
        self.assertIn("u-live", safari.ids["art"][1]["class"])
        # Today's tree stays whole on a closed page: the apps' jar in layers, never the cracked glass.
        self.assertIn("tree-jar", safari.ids["art"][1]["class"])
        self.assertIn("tj-tree", safari.ids["jar"][1]["class"])
        self.assertNotIn("glass-cracked", (scanner.ROOT / "ios/UnrotWebExtension/blocked.html").read_text())
        for name in ["unrot/tree.js", "unrot/tree-view.js", "unrot/tree/glass_empty.webp", "unrot/tree/glass_dome.webp",
                     "unrot/icons/lifebuoy.webp"]:
            self.assertIn(name, scanner.UNROT_RESOURCES)
        self.assertEqual(safari.scripts, ["unrot/blocked.js", "unrot/blocked-life.js", "blocked.js"])
        self.assertIn("unrot://closed", safari.links)
        # The breath is the app's flower, from the shared script: never a second drawing.
        self.assertIn("export function drawFlower", (scanner.ROOT / "extension/unrot/blocked.js").read_text())
        self.assertNotIn("canvas", (scanner.ROOT / "ios/UnrotWebExtension/blocked.js").read_text())

    def test_unrot_settings_page_keeps_safari_to_what_works_there(self):
        html = (scanner.ROOT / "extension/unrot/settings.html").read_text()
        script = (scanner.ROOT / "extension/unrot/settings.js").read_text()
        # Pictures and people have a view of their own on both platforms now.
        self.assertIn('id="safariLook"', html)
        self.assertIn('data-view="look"', html)
        for field in ["personBlur", "personRegion", "personEffect", "personMedia"]:
            self.assertIn(f'data-field="{field}"', html)
        # The lists and strictness are the app's on iPhone: never offered in Safari.
        self.assertIn('state.appPresent !== true && !safari()', script)
        self.assertIn('state?.platform === "safari"', script)

    def test_manifest_is_minimal_static_mv3_scanner_without_chrome_policies(self):
        manifest = json.loads((scanner.ROOT / scanner.RESOURCES["manifest.json"]).read_text())
        self.assertEqual(manifest["manifest_version"], 3)
        self.assertEqual(manifest["background"], {"page": "background.html", "persistent": False})
        self.assertEqual(manifest["content_scripts"][0]["js"],
                         ["content/feed.js", "content/scan.js", "visual/capture.js", "content/visual-effects.js", "content/visual.js"])
        self.assertEqual(manifest["content_scripts"][0]["run_at"], "document_start")
        self.assertEqual(manifest["content_scripts"][0]["css"], ["content/visual-gate.css"])
        # The whole-post rule is a stylesheet delivered only to the social feeds
        # it names, never to every page.
        self.assertEqual(len(manifest["content_scripts"]), 2)
        social = manifest["content_scripts"][1]
        self.assertEqual(social["css"], ["content/social-media.css"])
        self.assertNotIn("js", social)
        self.assertEqual(social["run_at"], "document_start")
        self.assertEqual(social["all_frames"], False)
        self.assertIn("*://*.instagram.com/*", social["matches"])
        self.assertIn("*://bsky.app/*", social["matches"])
        self.assertFalse(any("x.com" in pattern or "twitter.com" in pattern
                             or "youtube.com" in pattern for pattern in social["matches"]))
        self.assertNotIn("key", manifest)
        self.assertNotIn("declarative_net_request", manifest)
        self.assertNotIn("nativeMessaging", manifest.get("permissions", []))
        self.assertNotIn("offscreen", manifest.get("permissions", []))
        self.assertEqual(manifest["permissions"], ["storage"])
        self.assertEqual(manifest["action"]["default_popup"], "options.html")
        background = (scanner.ROOT / scanner.RESOURCES["background.html"]).read_text()
        self.assertIn('type="module" src="background.js"', background)

    def visual_fixture(self, root):
        folder = root / "extension/visual"
        folder.mkdir(parents=True)
        artifacts = {}
        for name in scanner.VISUAL_ASSETS:
            raw = (json.dumps({"weightsManifest": [{"paths": [Path(name).stem + ".bin"]}]}).encode()
                   if name in {"models/blazeface.json", "models/gender.json"}
                   else json.dumps({"weightsManifest": [{"paths": [f"group1-shard{i}of5.bin" for i in range(1, 6)]}]}).encode()
                   if name == "models/n017/model.json"
                   else json.dumps({"weightsManifest": [{"paths": [f"group1-shard{i}of3.bin" for i in range(1, 4)]}]}).encode()
                   if name == "models/marqo/model.json" else b"fixture visual data")
            destination = folder / name
            destination.parent.mkdir(parents=True, exist_ok=True)
            destination.write_bytes(raw)
            if name in scanner.VISUAL_ASSETS:
                artifacts[name] = {"sha256": hashlib.sha256(raw).hexdigest(), "bytes": len(raw)}
        metadata = {"schema": 1, "revision": "a" * 40, "artifacts": artifacts}
        (folder / "assets.json").write_text(json.dumps(metadata))
        return folder, metadata

    def test_visual_asset_hash_drift_is_rejected(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            folder, _ = self.visual_fixture(root)
            self.assertIn("visual/engine.bundle.js", scanner.verified_visual_resources(root))
            (folder / "models/gender.bin").write_bytes(b"changed model")
            with self.assertRaises(Rejected): scanner.verified_visual_resources(root)

    def test_visual_inventory_cannot_add_build_dependencies_or_paths(self):
        for key in ("../../outside.js", "node_modules/package/index.js", "models/remote.bin"):
            with self.subTest(key=key), tempfile.TemporaryDirectory() as temporary:
                root = Path(temporary)
                folder, metadata = self.visual_fixture(root)
                metadata["artifacts"][key] = {"bytes": 1, "sha256": "0" * 64}
                (folder / "assets.json").write_text(json.dumps(metadata))
                with self.assertRaises(Rejected): scanner.verified_visual_resources(root)

    def test_n017_manifest_cannot_fetch_unbundled_shards(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            folder, metadata = self.visual_fixture(root)
            raw = json.dumps({"weightsManifest": [{"paths": ["https://example.com/n017.bin"]}]}).encode()
            (folder / "models/n017/model.json").write_bytes(raw)
            metadata["artifacts"]["models/n017/model.json"] = {"bytes": len(raw), "sha256": hashlib.sha256(raw).hexdigest()}
            (folder / "assets.json").write_text(json.dumps(metadata))
            with self.assertRaises(Rejected): scanner.verified_visual_resources(root)

    def test_visual_model_manifest_cannot_fetch_unbundled_shards(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            folder, metadata = self.visual_fixture(root)
            raw = json.dumps({"weightsManifest": [{"paths": ["https://example.com/model.bin"]}]}).encode()
            (folder / "models/blazeface.json").write_bytes(raw)
            metadata["artifacts"]["models/blazeface.json"] = {
                "bytes": len(raw), "sha256": hashlib.sha256(raw).hexdigest()}
            (folder / "assets.json").write_text(json.dumps(metadata))
            with self.assertRaises(Rejected): scanner.verified_visual_resources(root)

    def test_visual_notices_and_verified_build_are_required(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            folder, _ = self.visual_fixture(root)
            (folder / "notices/nsfwjs-LICENSE.txt").unlink()
            with self.assertRaises((Rejected, FileNotFoundError)): scanner.verified_visual_resources(root)

    def test_safari_options_document_scope_and_opt_in(self):
        html = (scanner.ROOT / scanner.RESOURCES["options.html"]).read_text()
        self.assertIn('id="inspectVisual" disabled', html)
        self.assertNotIn('id="inspectVisual" checked', html)
        self.assertIn("separate from the app commitment", html)
        self.assertIn("unreadable is not the same as safe", html)
        self.assertIn("Face detection is not whole-body detection", html)
        css = (scanner.ROOT / scanner.RESOURCES["options.css"]).read_text()
        self.assertIn("prefers-color-scheme:dark", css)
        self.assertIn("min-height:44px", css)
        self.assertIn("@media (min-width:760px)", css)
        self.assertIn("[dir=rtl]", css)
        self.assertNotIn("min-width:280px", css)

    def test_safari_options_keep_accessible_separate_opt_in_controls(self):
        class Document(HTMLParser):
            def __init__(self):
                super().__init__()
                self.ids, self.radios, self.labels, self.controls = [], [], [], {}

            def handle_starttag(self, tag, attrs):
                attrs = dict(attrs)
                if "id" in attrs:
                    self.ids.append(attrs["id"])
                    self.controls[attrs["id"]] = (tag, attrs)
                if tag == "input" and attrs.get("name") == "personBlur":
                    self.radios.append(attrs)
                if tag == "label" and "for" in attrs:
                    self.labels.append(attrs["for"])

        document = Document()
        html = (scanner.ROOT / scanner.RESOURCES["options.html"]).read_text()
        document.feed(html)
        self.assertEqual(len(document.ids), len(set(document.ids)))
        self.assertEqual([radio["value"] for radio in document.radios], ["off", "female", "male", "all"])
        self.assertTrue(all("disabled" in radio and "checked" not in radio for radio in document.radios))
        self.assertEqual(document.controls["personBlur"][0], "fieldset")
        self.assertEqual(document.controls["personBlur"][1]["aria-describedby"], "faceDetail")
        self.assertIn("inspectVisual", document.labels)
        self.assertIn("disabled", document.controls["inspectVisual"][1])
        for control in ["language", "openSettings", "retrySettings"]:
            self.assertEqual(document.controls[control][1]["type"], "button")
        self.assertIn("hidden", document.controls["openSettings"][1])
        self.assertIn("hidden", document.controls["retrySettings"][1])
        self.assertIn("not an adult-content label", html)
        self.assertIn("These choices do not grant website access", html)
        self.assertIn("does not inspect other apps or every iPhone/iPad browser", html)
        for status in ["engineStatus", "saveStatus"]:
            self.assertEqual(document.controls[status][1]["role"], "status")
            self.assertEqual(document.controls[status][1]["aria-live"], "polite")

    def test_safari_bridge_runtime_contract_with_javascriptcore(self):
        jsc = Path("/System/Library/Frameworks/JavaScriptCore.framework/Versions/A/Helpers/jsc")
        if not jsc.is_file():
            self.skipTest("JavaScriptCore shell is available on macOS only")
        with tempfile.TemporaryDirectory() as temporary:
            output = Path(temporary)
            scanner.stage(output)
            harness = output / "web_extension.test.js"
            harness.write_bytes((scanner.ROOT / "ios/web_extension.test.js").read_bytes())
            result = subprocess.run([str(jsc), "-m", str(harness)],
                                    cwd=output, capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn("Safari bridge contract checks passed", result.stdout)


if __name__ == "__main__":
    unittest.main()
