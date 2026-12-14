"""The public Discord note is only the tester section, never the release notes around it."""
import io
import json
import os
import unittest
from contextlib import redirect_stderr, redirect_stdout
from pathlib import Path
from unittest import mock

import discord_changelog as changelog

ROOT = Path(__file__).resolve().parents[1]
WORKFLOW = ROOT / ".github/workflows/discord-changelog.yml"
DOC = ROOT / "docs/DISCORD_CHANGELOG.md"

INTERNAL = """## Internal

keystore: keys/android/demo.jks
Hisn signing identity stays in GitHub.
SHA-256: abababababababababababababababababababababababababababababababab
https://github.com/hamzabinjehad/AdultContentBlocker/releases/download/v1/app.apk
commit abcdabcdabcdabcdabcdabcdabcdabcdabcdabcd

## For testers

### What's new
The home screen opens faster.

### What to test
Install over your current build and open the home screen.

https://unlure.app

## Also internal

AFTER_TOKEN keystore and Hisn must stay here.
"""


class ExtractTests(unittest.TestCase):
    def test_extracts_section_and_stops_at_the_next_heading(self):
        section = changelog.extract_tester_section(INTERNAL)
        self.assertIn("The home screen opens faster.", section)
        self.assertIn("open the home screen.", section)
        self.assertNotIn("keystore", section)
        self.assertNotIn("AFTER_TOKEN", section)
        self.assertNotIn("Hisn", section)
        self.assertNotIn("abababababababababababababababababababababababababababababababab", section)
        self.assertNotIn("github.com", section.lower())

    def test_heading_match_is_case_insensitive_and_allows_a_colon(self):
        for heading in ("## for testers", "## FOR TESTERS", "## For Testers:", "##  For testers"):
            section = changelog.extract_tester_section(f"{heading}\nPublic line.\n")
            self.assertEqual(section, "Public line.")

    def test_missing_or_longer_heading_posts_nothing(self):
        self.assertIsNone(changelog.extract_tester_section("## Internal\nkeystore\n"))
        self.assertIsNone(changelog.extract_tester_section(""))
        self.assertIsNone(changelog.extract_tester_section("## For testers please read\nPublic line.\n"))

    def test_empty_section_is_blank_and_crlf_is_normalized(self):
        self.assertEqual(changelog.extract_tester_section("## For testers\n\n## Next\nsecret\n"), "")
        section = changelog.extract_tester_section("## For testers\r\nPublic line.\r\n## Next\r\nsecret\r\n")
        self.assertEqual(section, "Public line.")

    def test_a_heading_inside_a_fence_is_not_the_section(self):
        body = (
            "## Notes\n"
            "```\n"
            "## For testers\n"
            "fenced example\n"
            "```\n"
            "## For testers\n"
            "Real public line.\n"
            "## Tail\n"
            "keystore\n"
        )
        self.assertEqual(changelog.extract_tester_section(body), "Real public line.")
        fenced_only = "```\n## For testers\nnot public\n```\n"
        self.assertIsNone(changelog.extract_tester_section(fenced_only))


class RedactTests(unittest.TestCase):
    def test_internal_tokens_inside_the_section_are_removed(self):
        text = "\n".join([
            "### What's new",
            "Faster start.",
            "Hisn internal name on this line.",
            "keystore: keys/android/demo.jks",
            "SHA-256: abababababababababababababababababababababababababababababababab",
            "Asset: https://github.com/hamzabinjehad/AdultContentBlocker/releases/download/v1/app.apk",
            "Notes: [the repo](https://github.com/hamzabinjehad/AdultContentBlocker)",
            "Fingerprint AA:BB:CC:DD:EE:FF:11:22 stays out.",
            "A phone MAC AA:BB:CC:DD:EE:FF can stay.",
            "Guide: https://unlure.app/help",
        ])
        cleaned, removed = changelog.redact_private(changelog.present_public_text(text))
        self.assertGreater(removed, 0)
        self.assertIn("Faster start.", cleaned)
        self.assertIn("https://unlure.app/help", cleaned)
        self.assertIn("AA:BB:CC:DD:EE:FF", cleaned)
        for banned in (
            "Hisn",
            "keystore",
            "abababababababababababababababababababababababababababababababab",
            "github.com",
            "AA:BB:CC:DD:EE:FF:11:22",
        ):
            self.assertNotIn(banned, cleaned)

    def test_release_payload_contains_only_the_public_section(self):
        payload, removed = changelog.build_from_env({
            "CHANGELOG_MODE": "release",
            "CHANGELOG_VERSION": "v1.6.0",
            "CHANGELOG_WHATS_NEW": "MANUAL_TOKEN must not be posted",
            "CHANGELOG_RELEASE_BODY": INTERNAL,
        })
        blob = json.dumps(payload)
        self.assertEqual(removed, 0)
        self.assertIn("The home screen opens faster.", blob)
        self.assertIn("https://unlure.app", blob)
        self.assertNotIn("MANUAL_TOKEN", blob)
        self.assertNotIn("AFTER_TOKEN", blob)
        self.assertNotIn("keystore", blob)
        self.assertNotIn("Hisn", blob)
        self.assertNotIn("github.com", blob.lower())
        self.assertNotIn("ababab", blob)


class PayloadTests(unittest.TestCase):
    def _manual(self, **env):
        base = {
            "CHANGELOG_MODE": "manual",
            "CHANGELOG_VERSION": "1.6.0",
            "CHANGELOG_WHATS_NEW": "The home screen opens faster.",
        }
        base.update(env)
        return changelog.build_from_env(base)

    def test_message_shape(self):
        payload, removed = self._manual(
            CHANGELOG_WHAT_TO_TEST="Open the home screen.",
            CHANGELOG_DOWNLOAD_NOTE="The build is in the tester thread.",
        )
        self.assertEqual(removed, 0)
        self.assertEqual(set(payload), {"allowed_mentions", "embeds"})
        self.assertEqual(payload["allowed_mentions"], {"parse": []})
        embed = payload["embeds"][0]
        self.assertEqual(set(embed), {"title", "description", "color", "footer"})
        self.assertEqual(embed["title"], "📦 Unlure 1.6.0")
        self.assertEqual(embed["color"], 0xE7C684)
        self.assertEqual(embed["footer"], {"text": "Found a bug? Tell us in 🐞│bug-reports."})
        self.assertIn("**What's new**\nThe home screen opens faster.", embed["description"])
        self.assertIn("**What to test**\nOpen the home screen.", embed["description"])
        self.assertIn("The build is in the tester thread.", embed["description"])
        self.assertNotIn("http", embed["description"])
        self.assertNotIn("url", embed)

    def test_optional_sections_are_omitted_when_blank(self):
        payload, _ = self._manual(CHANGELOG_WHAT_TO_TEST="  ", CHANGELOG_DOWNLOAD_NOTE="")
        description = payload["embeds"][0]["description"]
        self.assertIn("**What's new**", description)
        self.assertNotIn("What to test", description)

    def test_backslash_n_in_the_actions_form_becomes_a_newline(self):
        payload, _ = self._manual(CHANGELOG_WHATS_NEW="Faster start.\\nOpen the home screen.")
        description = payload["embeds"][0]["description"]
        self.assertIn("Faster start.\nOpen the home screen.", description)

    def test_manual_post_ignores_the_release_body(self):
        payload, _ = self._manual(CHANGELOG_RELEASE_BODY=INTERNAL)
        blob = json.dumps(payload)
        self.assertIn("The home screen opens faster.", blob)
        self.assertNotIn("keystore", blob)
        self.assertNotIn("AFTER_TOKEN", blob)

    def test_shell_text_stays_literal(self):
        nasty = "hello $(touch /tmp/unlure-changelog-pwn) `id`"
        payload, _ = self._manual(CHANGELOG_WHATS_NEW=nasty)
        self.assertIn(nasty, payload["embeds"][0]["description"])
        self.assertFalse(Path("/tmp/unlure-changelog-pwn").exists())

    def test_version_strips_one_leading_v_and_rejects_links(self):
        payload, _ = self._manual(CHANGELOG_VERSION="  V1.6.0 ")
        self.assertEqual(payload["embeds"][0]["title"], "📦 Unlure 1.6.0")
        with self.assertRaises(ValueError) as link:
            changelog.public_version("https://github.com/hamzabinjehad/AdultContentBlocker")
        self.assertEqual(link.exception.args[0], "link")
        with self.assertRaises(ValueError) as chars:
            changelog.public_version("$(id)")
        self.assertEqual(chars.exception.args[0], "chars")
        with self.assertRaises(ValueError):
            changelog.public_version("   ")

    def test_description_stays_inside_discord_limits(self):
        payload, _ = self._manual(CHANGELOG_WHATS_NEW="a" * 5000)
        description = payload["embeds"][0]["description"]
        self.assertLessEqual(changelog.discord_len(description), changelog.DESCRIPTION_LIMIT)
        self.assertTrue(description.endswith("…"))
        embed = payload["embeds"][0]
        total = (
            changelog.discord_len(embed["title"])
            + changelog.discord_len(description)
            + changelog.discord_len(embed["footer"]["text"])
        )
        self.assertLessEqual(total, changelog.EMBED_BUDGET)

        words = changelog.truncate_discord("hello " * 900, 4096)
        self.assertTrue(words.endswith("…"))
        self.assertTrue(words[:-1].rstrip().endswith("hello"))

        raw_emoji = "😀" * 3000
        self.assertLess(len(raw_emoji), 4096)
        self.assertGreater(changelog.discord_len(raw_emoji), 4096)
        emoji = changelog.truncate_discord(raw_emoji, 4096)
        self.assertLessEqual(changelog.discord_len(emoji), 4096)
        self.assertTrue(emoji.endswith("…"))

        paired = changelog.truncate_discord("a" * 3000 + "**" + "b" * 3000, 4096)
        self.assertEqual(paired.count("**") % 2, 0)
        self.assertLessEqual(changelog.discord_len(paired), 4096)

    def test_exact_limit_is_not_rewritten(self):
        self.assertEqual(changelog.truncate_discord("a" * 4096, 4096), "a" * 4096)


    def test_preamble_and_trailing_lines_stay_public(self):
        body = (
            "## For testers\n"
            "Hello testers.\n\n"
            "### What's new\n"
            "Faster.\n\n"
            "### What to test\n"
            "Open it.\n\n"
            "Ask in the thread.\n"
            "## Hidden\n"
            "keystore\n"
        )
        payload, _ = changelog.build_from_env({
            "CHANGELOG_MODE": "release",
            "CHANGELOG_VERSION": "1.6.0",
            "CHANGELOG_RELEASE_BODY": body,
        })
        description = payload["embeds"][0]["description"]
        self.assertIn("Hello testers.", description)
        self.assertIn("**What's new**\nFaster.", description)
        self.assertIn("**What to test**\nOpen it.", description)
        self.assertIn("Ask in the thread.", description)
        self.assertNotIn("keystore", description)
        self.assertNotIn("###", description)

    def test_a_secret_only_note_is_not_posted(self):
        with self.assertRaises(changelog.Skip) as caught:
            changelog.build_from_env({
                "CHANGELOG_MODE": "manual",
                "CHANGELOG_VERSION": "1.6.0",
                "CHANGELOG_WHATS_NEW": "Hisn keystore note",
            })
        self.assertEqual(caught.exception.reason, "redacted-empty")


class CliTests(unittest.TestCase):
    def _run(self, env, out):
        clean = {key: value for key, value in os.environ.items() if not key.startswith("CHANGELOG_")}
        clean.update(env)
        with mock.patch.dict(os.environ, clean, clear=True):
            return changelog.main(["--out", str(out)])

    def test_skip_prints_a_safe_reason_and_writes_nothing(self):
        out = Path(os.environ.get("TMPDIR", "/tmp")) / "unlure-discord-skip.json"
        if out.exists():
            out.unlink()
        stdout, stderr = io.StringIO(), io.StringIO()
        with redirect_stdout(stdout), redirect_stderr(stderr):
            code = self._run({
                "CHANGELOG_MODE": "release",
                "CHANGELOG_VERSION": "v1.6.0",
                "CHANGELOG_RELEASE_BODY": "## Internal\nkeystore secret-token\n",
            }, out)
        self.assertEqual(code, 2)
        self.assertEqual(stdout.getvalue().strip(), "skip no-section")
        self.assertNotIn("secret-token", stdout.getvalue() + stderr.getvalue())
        self.assertFalse(out.exists())

    def test_manual_without_whats_new_fails_without_echoing_input(self):
        out = Path(os.environ.get("TMPDIR", "/tmp")) / "unlure-discord-empty.json"
        stdout, stderr = io.StringIO(), io.StringIO()
        with redirect_stdout(stdout), redirect_stderr(stderr):
            code = self._run({
                "CHANGELOG_MODE": "manual",
                "CHANGELOG_VERSION": "1.6.0",
                "CHANGELOG_WHATS_NEW": "   ",
                "CHANGELOG_RELEASE_BODY": "do-not-print-this-body",
            }, out)
        self.assertEqual(code, 1)
        self.assertIn("What's new", stderr.getvalue())
        self.assertNotIn("do-not-print-this-body", stdout.getvalue() + stderr.getvalue())
        self.assertFalse(out.exists())

    def test_webhook_check_accepts_only_discord_webhook_urls(self):
        self.assertTrue(changelog.webhook_is_discord(
            "https://discord.com/api/webhooks/123/token"))
        self.assertTrue(changelog.webhook_is_discord(
            "https://discordapp.com/api/webhooks/123/token"))
        self.assertFalse(changelog.webhook_is_discord(
            "https://example.com/api/webhooks/123/token"))
        self.assertFalse(changelog.webhook_is_discord(
            "http://discord.com/api/webhooks/123/token"))
        self.assertFalse(changelog.webhook_is_discord(
            "https://discord.com/api/users/@me"))
        self.assertFalse(changelog.webhook_is_discord(
            "https://user:pass@discord.com/api/webhooks/123/token"))
        self.assertFalse(changelog.webhook_is_discord(""))


class ContractTests(unittest.TestCase):
    def test_workflow_and_doc_stay_public_and_dateless(self):
        workflow = WORKFLOW.read_text(encoding="utf-8")
        doc = DOC.read_text(encoding="utf-8")
        self.assertIn("DISCORD_CHANGELOG_WEBHOOK", workflow)
        self.assertIn("DISCORD_CHANGELOG_WEBHOOK", doc)
        self.assertIn("contents: read", workflow)
        self.assertNotIn("contents: write", workflow)
        self.assertEqual(workflow.count("github.event.release.body"), 1)
        self.assertIn(
            "CHANGELOG_RELEASE_BODY: ${{ github.event.release.body }}",
            workflow,
        )
        for banned in (
            "github.event.release.html_url",
            "github.event.release.assets",
            "github.sha",
            "target_commitish",
        ):
            self.assertNotIn(banned, workflow)
        self.assertNotRegex(workflow, r"run:.*\$\{\{")
        self.assertRegex(workflow, r"types:\s*\[published\]")
        self.assertIn("## For testers", doc)
        self.assertIn("Android first, more platforms soon", doc)
        self.assertNotRegex(workflow, r"20\d{2}")
        self.assertNotRegex(doc, r"20\d{2}")
        self.assertNotRegex(doc, r"(?i)\b(january|february|march|april|june|july|august|september|october|november|december)\b")


if __name__ == "__main__":
    unittest.main()
