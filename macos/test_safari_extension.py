#!/usr/bin/env python3
"""Static and staged checks for the macOS Safari Web Extension target.

The app cannot be loaded into Safari in CI (that needs a signed app and a user
enablement), but the target, its embedding, the signed scanner assets and the
manifest can all be checked here.
"""
from __future__ import annotations

import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parent
PROJECT = (ROOT / "Hisn.xcodeproj" / "project.pbxproj").read_text(encoding="utf-8")
INFO = (ROOT / "HisnSafariExtension" / "Info.plist").read_text(encoding="utf-8")
ENTITLEMENTS = (ROOT / "HisnSafariExtension" / "HisnSafariExtension.entitlements").read_text(
    encoding="utf-8")


class SafariExtensionTests(unittest.TestCase):
    def test_target_and_handler_are_a_safari_web_extension(self):
        self.assertIn("HisnSafariExtension", PROJECT)
        self.assertIn("com.apple.product-type.app-extension", PROJECT)
        self.assertIn("com.apple.Safari.web-extension", INFO)
        self.assertIn("SafariWebExtensionHandler", INFO)
        self.assertIn("SafariWebExtensionHandler.swift", PROJECT)
        self.assertIn("group.app.hisn", ENTITLEMENTS)

    def test_app_embeds_the_extension_in_plugins(self):
        self.assertIn("Embed Safari Extension", PROJECT)
        self.assertIn("Contents/PlugIns", PROJECT)
        # The app must depend on the extension, not merely list it in Products.
        self.assertIn("remoteInfo = HisnSafariExtension", PROJECT)

    def test_build_stages_the_verified_shared_scanner(self):
        self.assertIn("../ios/prepare_web_extension.py", PROJECT)
        self.assertIn("UNLOCALIZED_RESOURCES_FOLDER_PATH", PROJECT)
        self.assertNotIn("engine.bundle.js", PROJECT, "visual assets are staged, not copied by pbxproj")
        self.assertNotIn("seed/terms.json", PROJECT, "terms are staged, not copied by pbxproj")

    def test_staged_bundle_has_the_expected_scanner(self):
        with tempfile.TemporaryDirectory() as tmp:
            subprocess.run(
                [sys.executable, str(ROOT.parent / "ios" / "prepare_web_extension.py"),
                 "--output", tmp],
                cwd=ROOT, check=True, stdout=subprocess.DEVNULL)
            out = Path(tmp)
            manifest = json.loads((out / "manifest.json").read_text(encoding="utf-8"))
            self.assertEqual(manifest["manifest_version"], 3)
            self.assertEqual(manifest["background"]["page"], "background.html")
            self.assertTrue((out / "background.js").is_file())
            self.assertTrue((out / "content" / "scan.js").is_file())
            self.assertTrue((out / "content" / "visual.js").is_file())
            self.assertTrue((out / "lib" / "score.js").is_file())
            self.assertTrue((out / "seed" / "terms.json").is_file())
            self.assertTrue((out / "visual" / "engine.bundle.js").is_file())
            self.assertTrue((out / "icons" / "icon-128.png").is_file())

    def test_the_safari_copy_follows_the_app_edition(self):
        """Unlure's Mac ships Unlure's Safari copy; Hisn's ships the scanner alone."""
        sys.path.insert(0, str(ROOT))
        import generate_xcodeproj as generator
        edition = generator.app_edition()
        self.assertIn(edition, ("hisn", "unrot"))
        script = next(line for line in PROJECT.splitlines() if "prepare_web_extension.py" in line)
        if edition == "unrot":
            self.assertIn("--edition unrot", script)
            self.assertIn("HISN_SAFARI_DISPLAY_NAME = Unlure;", PROJECT)
        else:
            self.assertNotIn("--edition", script)
            self.assertIn('HISN_SAFARI_DISPLAY_NAME = "Hisn Safari";', PROJECT)
        self.assertIn("$(HISN_SAFARI_DISPLAY_NAME)", INFO)
        # The row's identifier must be the target's, or Safari reports nothing.
        row = (ROOT / "Hisn" / "UnrotSafari.swift").read_text(encoding="utf-8")
        self.assertIn(f'identifier = "{generator.SAFARI_BUNDLE_ID}"', row)

    def test_unlure_bundle_has_the_popup_settings_closed_page_and_gate(self):
        with tempfile.TemporaryDirectory() as tmp:
            subprocess.run(
                [sys.executable, str(ROOT.parent / "ios" / "prepare_web_extension.py"),
                 "--edition", "unrot", "--output", tmp],
                cwd=ROOT, check=True, stdout=subprocess.DEVNULL)
            out = Path(tmp)
            manifest = json.loads((out / "manifest.json").read_text(encoding="utf-8"))
            self.assertEqual(manifest["name"], "Unlure")
            self.assertEqual(manifest["action"]["default_popup"], "unrot/popup.html")
            self.assertEqual(manifest["options_ui"]["page"], "unrot/settings.html")
            # nativeMessaging is the iPhone app's link (UnlureSafariLink). The Mac handler stays
            # empty and answers nothing, so on a Mac the check-in gets no reply and the copy
            # keeps its own rule book.
            self.assertIn("nativeMessaging", manifest.get("permissions", []))
            handler = (ROOT / "HisnSafariExtension" / "SafariWebExtensionHandler.swift").read_text(encoding="utf-8")
            self.assertIn("completeRequest(returningItems: [],", handler,
                          "the Mac handler answers nothing, so the copy keeps its own rule book")
            for name in ("unrot/popup.html", "unrot/settings.html", "blocked.html", "blocked.js",
                         "content/short-video-gate.js", "content/short-video.js", "scanner.js",
                         "seed/terms.json", "visual/engine.bundle.js"):
                self.assertTrue((out / name).is_file(), name)
            gate = [entry["js"] for entry in manifest["content_scripts"]
                    if "content/short-video.js" in entry.get("js", [])]
            self.assertEqual(gate, [["content/short-video-gate.js", "content/short-video.js"]])
            self.assertIn("UNROT_NO_APP = true", (out / "background.js").read_text(encoding="utf-8"))


if __name__ == "__main__":
    unittest.main()
