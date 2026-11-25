#!/usr/bin/env python3
"""
Tests for the blocklist pipeline.

The most valuable test here is `test_collapse_lookup_invariant`. The builder
deletes subdomains whose parent is already listed, and the clients recover them
by walking up the domain at lookup time. Those two halves live in different
languages, in different repos-worth of code, and if they ever disagree the
result is a silent hole: domains that look blocked in the list but resolve fine
on the device. So the invariant is asserted directly.

    python3 -m pytest test_build.py -q      (or just: python3 test_build.py)
"""

import json
import os
import re
import subprocess
import sys
import unittest
import tempfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))

from build import (                                    # noqa: E402
    apply_never_block,
    clean,
    core_fill_signal,
    fetch_source,
    collapse_subdomains,
    parse_adblock,
    parse_hosts,
    parse_plain,
    select_core_fill,
    write_dnr_rules,
    write_keyword_rules,
)


def client_lookup(host: str, blocked: set[str]) -> bool:
    """
    Faithful port of BlocklistStore.isBlocked (Swift) / the DNR requestDomains
    semantics: a host matches if it, or any of its parent domains, is listed.
    """
    parts = host.lower().split(".")
    for i in range(len(parts) - 1):
        if ".".join(parts[i:]) in blocked:
            return True
    return False


class TestParsers(unittest.TestCase):

    def test_imported_source_is_relative_to_config(self):
        with tempfile.TemporaryDirectory() as directory:
            base = Path(directory)
            (base / "snapshot.txt").write_text("blocked.example\n", encoding="utf-8")
            self.assertEqual(fetch_source({"path": "snapshot.txt"}, base),
                             "blocked.example\n")
            with self.assertRaises(FileNotFoundError):
                fetch_source({"path": "missing.txt"}, base)

    def test_hosts_format(self):
        text = (
            "# comment\n"
            "0.0.0.0 bad.example\n"
            "127.0.0.1 other.example  # trailing\n"
            "0.0.0.0 a.test b.test\n"
            "203.0.113.5 notablocklistentry.example\n"   # not a sink IP
            "\n"
        )
        got = parse_hosts(text)
        self.assertEqual(got, {"bad.example", "other.example", "a.test", "b.test"})
        self.assertNotIn("notablocklistentry.example", got)

    def test_plain_format(self):
        self.assertEqual(
            parse_plain("one.example\n# note\n\nTWO.example\nthree.example.\n"),
            {"one.example", "two.example", "three.example"},
        )

    def test_adblock_format(self):
        text = (
            "! title\n"
            "||blocked.example^\n"
            "||with-options.example^$third-party\n"
            "||path.example/foo\n"
            "@@||allowed.example^\n"        # exception — must be ignored
            "/regex-rule/\n"
        )
        got = parse_adblock(text)
        self.assertEqual(got,
                         {"blocked.example", "with-options.example", "path.example"})
        self.assertNotIn("allowed.example", got)

    def test_clean_rejects_junk(self):
        # Note: .example/.test/.invalid/.local are RFC 2606 reserved names and
        # are deliberately dropped by clean(), so real-looking TLDs are used here.
        got = clean({
            "good.co", "www.stripped.co", "localhost",
            "no-dot", "bad_underscore.co", "-leading.co",
            "thing.local", "UPPER.co",
        })
        self.assertIn("good.co", got)
        self.assertIn("stripped.co", got)               # www. removed
        self.assertIn("upper.co", got)                  # lowercased
        for bad in ("localhost", "no-dot", "bad_underscore.co",
                    "-leading.co", "thing.local"):
            self.assertNotIn(bad, got)

    def test_clean_drops_reserved_tlds(self):
        """RFC 2606 names in an upstream list are noise, never real targets."""
        got = clean({"a.example", "b.test", "c.invalid", "d.local", "real.co"})
        self.assertEqual(got, {"real.co"})


class TestSafetyRail(unittest.TestCase):

    def test_suffix_tier_protects_whole_subtree(self):
        kept, removed = apply_never_block(
            {"apple.com", "ocsp.apple.com", "evil.example"},
            suffixes=["apple.com"], apexes=[])
        self.assertEqual(kept, {"evil.example"})
        self.assertIn("ocsp.apple.com", removed)

    def test_apex_tier_leaves_subdomains_blockable(self):
        """The bug this tier exists to prevent: a shared CDN apex in the suffix
        tier would silently unblock every adult site hosted on that CDN."""
        kept, removed = apply_never_block(
            {"cloudfront.net", "d1abc.cloudfront.net"},
            suffixes=[], apexes=["cloudfront.net"])
        self.assertEqual(removed, ["cloudfront.net"])
        self.assertIn("d1abc.cloudfront.net", kept)

    def test_rail_beats_upstream(self):
        """No upstream source may cause a lockout, whatever it claims."""
        poisoned = {"apple.com", "github.com", "icloud.com"}
        kept, _ = apply_never_block(
            poisoned,
            suffixes=["apple.com", "icloud.com"], apexes=["github.com"])
        self.assertEqual(kept, set())


class TestCollapse(unittest.TestCase):

    def test_children_dropped_when_parent_present(self):
        got = collapse_subdomains(
            {"example.com", "a.example.com", "b.a.example.com", "other.com"})
        self.assertEqual(got, {"example.com", "other.com"})

    def test_orphan_subdomain_survives(self):
        got = collapse_subdomains({"cdn.example.com", "other.com"})
        self.assertIn("cdn.example.com", got)

    def test_collapse_lookup_invariant(self):
        """
        THE load-bearing test.

        Everything the builder throws away must still be caught by the client's
        parent-walk. If this ever fails, the published list silently under-
        blocks and no other test in the suite would notice.
        """
        original = {
            "example.com", "a.example.com", "b.a.example.com",
            "cdn.other.com", "deep.cdn.other.com",
            "standalone.net",
            "d1abc.cloudfront.net",
        }
        collapsed = collapse_subdomains(original)

        for host in original:
            with self.subTest(host=host):
                self.assertTrue(
                    client_lookup(host, collapsed),
                    f"{host} was dropped by collapse and is not recovered by lookup",
                )

    def test_collapse_does_not_overreach(self):
        """Collapsing must not start matching things that were never listed."""
        collapsed = collapse_subdomains({"example.com"})
        self.assertFalse(client_lookup("notexample.com", collapsed))
        self.assertFalse(client_lookup("example.com.evil.net", collapsed))
        self.assertTrue(client_lookup("sub.example.com", collapsed))


class TestDNRRules(unittest.TestCase):

    def test_rules_are_wellformed_and_ids_unique(self):
        import tempfile
        domains = [f"d{i}.example" for i in range(2500)]
        with tempfile.NamedTemporaryFile(suffix=".json") as fh:
            n = write_dnr_rules(Path(fh.name), domains, "block", limit=10_000)
            rules = json.loads(Path(fh.name).read_text())

        self.assertEqual(n, len(rules))
        ids = [r["id"] for r in rules]
        self.assertEqual(len(ids), len(set(ids)), "duplicate rule ids")

        # Chrome guarantees only 30,000 static rules across enabled rulesets.
        self.assertLess(len(rules), 30_000)

        for r in rules:
            self.assertIn(r["action"]["type"], ("block", "redirect"))
            self.assertTrue(r["condition"]["requestDomains"])
            self.assertTrue(r["condition"]["resourceTypes"])

    def test_over_the_limit_fails_instead_of_trimming(self):
        """A trimmed list looked like a whole one to every later check."""
        import tempfile
        domains = [f"d{i}.example" for i in range(5000)]
        with tempfile.NamedTemporaryFile(suffix=".json") as fh:
            with self.assertRaises(SystemExit) as caught:
                write_dnr_rules(Path(fh.name), domains, "block", limit=1500)
        self.assertIn("5,000", str(caught.exception))

    def test_at_the_limit_every_domain_is_covered(self):
        import tempfile
        domains = [f"d{i}.example" for i in range(1500)]
        with tempfile.NamedTemporaryFile(suffix=".json") as fh:
            write_dnr_rules(Path(fh.name), domains, "block", limit=1500)
            rules = json.loads(Path(fh.name).read_text())
        covered = {d for r in rules for d in r["condition"]["requestDomains"]}
        self.assertEqual(covered, set(domains))


class TestRealArtifacts(unittest.TestCase):
    """Sanity checks against the actual built dist/, when it exists."""

    dist = Path(__file__).parent.parent / "dist"

    def setUp(self):
        if not (self.dist / "manifest.json").exists():
            self.skipTest("no dist/ built")
        self.manifest = json.loads((self.dist / "manifest.json").read_text())

    def test_known_domains_are_blocked(self):
        domains = set(
            line for line in (self.dist / "domains.packed").read_text().splitlines()
            if line
        )
        for host in ("pornhub.com", "www.pornhub.com", "xvideos.com"):
            with self.subTest(host=host):
                self.assertTrue(client_lookup(host, domains), f"{host} not blocked")

    def test_critical_infrastructure_is_not_blocked(self):
        domains = set(
            line for line in (self.dist / "domains.packed").read_text().splitlines()
            if line
        )
        for host in ("apple.com", "ocsp.apple.com", "github.com",
                     "raw.githubusercontent.com", "icloud.com",
                     "cloudflare-dns.com", "letsencrypt.org",
                     "cloudfront.net", "amazonaws.com"):
            with self.subTest(host=host):
                self.assertFalse(client_lookup(host, domains),
                                 f"{host} would be blocked — lockout risk")

    def test_manifest_covers_every_artifact(self):
        for name in self.manifest["artifacts"]:
            self.assertTrue((self.dist / name).exists(), f"{name} missing")


class TestKeywordRules(unittest.TestCase):

    def _rule(self, term="sex", kind="token", never=()):
        import tempfile
        with tempfile.NamedTemporaryFile(suffix=".json") as fh:
            write_keyword_rules(Path(fh.name), [{"t": term, "kind": kind}], list(never), [], 1)
            rules = json.loads(Path(fh.name).read_text())
        return rules[0]["condition"] if rules else None

    def _regex(self, term="sex", kind="token", never=()):
        return re.compile(self._rule(term, kind, never)["regexFilter"], re.IGNORECASE)

    def test_token_terms_match_the_hostname_only(self):
        """A short, ambiguous term blocks a SITE named with it, not every URL
        that mentions it: `adult adhd`, `summa cum laude`, `?sex=female`."""
        rx = self._regex()
        for url in ["https://sex.example.com/", "https://hot-sex.example/", "https://sex-4u.example/x",
                    "http://www.sex.example:8080/", "https://sex123.example/"]:
            self.assertTrue(rx.search(url), url)
        for url in ["https://www.google.com/search?q=hot%20sex", "https://example.com/sex/videos",
                    "https://forms.example/?sex=female", "https://www.essex.gov.uk/",
                    "https://example.com/sextant", "https://sextant.example/"]:
            self.assertIsNone(rx.search(url), url)
        adult = self._regex("adult")
        self.assertIsNone(adult.search("https://www.google.com/search?q=adult%20adhd"))
        self.assertIsNone(adult.search("https://books.example/genres/young-adult"))

    def test_substring_terms_still_match_anywhere(self):
        self.assertEqual(self._rule("porn", "substring")["urlFilter"], "porn")

    def test_innocent_continuations_are_guarded(self):
        """milf is not Milford; porn is not Pornic."""
        rx = self._regex("milf", "substring", never=["milford"])
        self.assertTrue(rx.search("https://example.com/?q=milf"))
        self.assertTrue(rx.search("https://milfs.example/"))
        self.assertIsNone(rx.search("https://ci.milford.ct.us/"))
        self.assertIsNone(rx.search("https://www.milfordsound.org/"))
        self.assertTrue(rx.search("https://milford-milf.example/"), "only the innocent word is excused")

    def test_innocent_words_around_the_term_are_guarded(self):
        """erotic is not atherosclerotic; porn is not agapornis — the term
        sits in the MIDDLE of these, so the guard looks backwards."""
        rx = self._regex("erotic", "substring",
                         never=["sclerotic", "atherosclerotic", "zeroticket"])
        for url in ["https://www.webmd.com/heart/atherosclerotic-disease",
                    "https://med.example/arteriosclerotic", "https://zerotickets.com/"]:
            self.assertIsNone(rx.search(url), url)
        for url in ["https://erotic.example/", "https://free-erotic.net/",
                    "https://example.com/?q=erotic", "https://autoerotic.example/",
                    "https://sclerotic-and-erotic.example/"]:
            self.assertTrue(rx.search(url), url)

        both = self._regex("porn", "substring", never=["pornic", "agapornis"])
        for url in ["https://aves.es/agapornis-roseicollis", "https://www.pornic.fr/"]:
            self.assertIsNone(both.search(url), url)
        for url in ["https://x.example/?q=porn", "https://agapornis-porn.example/",
                    "https://bestpornsite.io/"]:
            self.assertTrue(both.search(url), url)

    def test_non_ascii_terms_never_reach_chrome(self):
        self.assertIsNone(self._rule("سكس", "substring"))

    def test_no_unicode_classes(self):
        """\\p{L} and friends compile past DNR's per-regex memory limit, and
        Chrome silently drops the rule — every token keyword rule was dead."""
        import tempfile
        with tempfile.NamedTemporaryFile(suffix=".json") as fh:
            write_keyword_rules(Path(fh.name), [{"t": "sex", "kind": "token"}], [], [], 1)
            rx = json.loads(Path(fh.name).read_text())[0]["condition"]["regexFilter"]
        self.assertNotIn("\\p{", rx)
        self.assertLess(len(rx), 120)

    def setUp(self):
        from publish_guard import problems
        self.problems = problems
        self.prev = {"version": 40, "domain_count": 5_200_000, "core_domain_count": 117_000,
                     "dnr_rule_count": 236,
                     "sources": [{"id": "core-a", "ok": True, "domains": 64_000},
                                 {"id": "ut1", "ok": True, "domains": 4_600_000}]}

    def new(self, **over):
        n = json.loads(json.dumps(self.prev))
        n["version"] = 41
        n.update(over)
        return n

    def test_a_normal_next_build_passes(self):
        self.assertEqual(self.problems(self.prev, self.new(), {"core-a"}), [])

    def test_version_must_increase(self):
        self.assertTrue(self.problems(self.prev, self.new(version=40), {"core-a"}))
        self.assertTrue(self.problems(self.prev, self.new(version=5), {"core-a"}),
                        "a counter reset to the seed would freeze every client")

    def test_losing_the_big_source_is_refused(self):
        n = self.new(domain_count=600_000,
                     sources=[{"id": "core-a", "ok": True, "domains": 64_000},
                              {"id": "ut1", "ok": False, "domains": 0}])
        self.assertTrue(any("domain_count" in p for p in self.problems(self.prev, n, {"core-a"})))

    def test_a_core_source_that_returned_nothing_is_refused(self):
        n = self.new(sources=[{"id": "core-a", "ok": True, "domains": 0},
                              {"id": "ut1", "ok": True, "domains": 4_600_000}])
        self.assertTrue(any("core source" in p for p in self.problems(self.prev, n, {"core-a"})))

    def test_a_collapsing_source_is_refused(self):
        n = self.new(sources=[{"id": "core-a", "ok": True, "domains": 64_000},
                              {"id": "ut1", "ok": True, "domains": 1_000_000}])
        self.assertTrue(any("ut1" in p for p in self.problems(self.prev, n, {"core-a"})))

    def test_an_empty_browser_ruleset_is_refused(self):
        self.assertTrue(self.problems(self.prev, self.new(dnr_rule_count=0), {"core-a"}))

    def test_oversized_files_are_refused(self):
        self.assertTrue(self.problems(self.prev, self.new(), {"core-a"},
                                      {"domains.packed.deflate": 150 * 2**20}))


class TestClientConfig(unittest.TestCase):
    """The two clients' update configuration, pinned to each other and to the
    build.

    Both clients download from a base URL that is hard-coded in their own
    language, and the publish workflow pushes to THIS repository's `lists`
    branch. Nothing else compares the three. When they disagree, updates fail
    silently on every install — "keeping current list", forever — which is
    exactly the failure the threat model rates worse than being switched off.
    """

    repo = Path(__file__).parent.parent

    def _js_base(self):
        # The worker was split into modules; the update endpoint lives beside
        # the code that fetches it, not in the entry-point wiring.
        src = (self.repo / "extension" / "worker" / "lists.js").read_text(encoding="utf-8")
        m = re.search(r'const LIST_BASE = "([^"]+)"', src)
        self.assertIsNotNone(m, "LIST_BASE not found in extension/worker/lists.js")
        return m.group(1)

    def _swift_base(self):
        src = (self.repo / "macos" / "Hisn" / "ListUpdater.swift").read_text(encoding="utf-8")
        m = re.search(r'URL\(string:\s*"([^"]+)"\)', src)
        self.assertIsNotNone(m, "base URL not found in ListUpdater.swift")
        return m.group(1)

    def test_both_clients_download_from_the_same_place(self):
        self.assertEqual(self._js_base(), self._swift_base(),
                         "the extension and the app would install different lists")

    def test_update_base_is_a_lists_branch(self):
        base = self._js_base()
        self.assertRegex(base, r"^https://raw\.githubusercontent\.com/[^/]+/[^/]+/lists$",
                         "clients must read the `lists` branch the publish workflow writes")

    def test_update_base_is_this_repository(self):
        """The publish workflow pushes to `${GITHUB_REPOSITORY}`'s `lists`
        branch, so the clients must read from the repository they are built
        from. The two clients agreeing with each other was pinned long before
        this was — and both agreed, for months, on a repository that did not
        exist, so every update on every install ended in a 404."""
        slug = os.environ.get("GITHUB_REPOSITORY", "")
        if not slug:
            url = subprocess.run(["git", "-C", str(self.repo), "remote", "get-url", "origin"],
                                 capture_output=True, text=True).stdout.strip()
            m = re.search(r"github\.com[:/]([^/]+/[^/]+?)(?:\.git)?$", url)
            self.assertIsNotNone(m, f"cannot tell which GitHub repository this is from {url!r}")
            slug = m.group(1)
        self.assertEqual(self._js_base().lower(),
                         f"https://raw.githubusercontent.com/{slug}/lists".lower(),
                         "clients would fetch lists from a repository the workflow never publishes to")

    def test_the_update_host_can_never_be_blocked(self):
        """If one upstream list names the update host, every install blocks the
        very download that would fix it."""
        host = re.match(r"https://([^/]+)/", self._js_base()).group(1)
        cfg = json.loads((self.repo / "blocklist" / "sources.json").read_text())
        self.assertIn(host, cfg["never_block_suffix"])

    def test_native_host_admits_the_unpacked_extension(self):
        """The unpacked extension's id is derived from the manifest `key`; the
        app writes it into the native-messaging manifest's allowed_origins.
        If the two disagree nothing errors anywhere — Chrome just never
        delivers the heartbeat, and the extension fails closed for no visible
        reason. (Moved from the Swift suite, whose test host cannot read the
        source tree in ~/Documents without a privacy prompt.)"""
        import base64
        import hashlib
        manifest = json.loads((self.repo / "extension" / "manifest.json").read_text())
        digest = hashlib.sha256(base64.b64decode(manifest["key"])).hexdigest()[:32]
        ext_id = "".join("abcdefghijklmnop"[int(c, 16)] for c in digest)
        import plistlib
        ids = plistlib.loads((self.repo / "macos" / "Hisn" / "Info.plist").read_bytes())["HisnExtensionIDs"]
        self.assertIn(ext_id, ids, "extension/manifest.json's key no longer derives an id "
                      "the app admits — native messaging would silently stop")
        # Unrot is its own extension with its own key; the same app admits it.
        overlay = json.loads((self.repo / "extension" / "unrot" / "manifest.overlay.json").read_text())
        digest = hashlib.sha256(base64.b64decode(overlay["key"])).hexdigest()[:32]
        unrot_id = "".join("abcdefghijklmnop"[int(c, 16)] for c in digest)
        self.assertIn(unrot_id, ids, "extension/unrot/manifest.overlay.json's key no longer derives an id "
                      "the app admits — the Unrot extension could not reach the app")

    def test_generation_artifacts_are_what_the_build_produces(self):
        """Every artifact a client asks for as part of a generation must be one
        build.py writes and lists in the manifest, or updates fail on
        `missing:<name>` at every install."""
        build = (self.repo / "blocklist" / "build.py").read_text(encoding="utf-8")
        produced = set(re.findall(r'"([a-z_]+\.(?:json|packed|txt|index)(?:\.deflate)?)"', build))
        js = (self.repo / "extension" / "lib" / "generation.js").read_text(encoding="utf-8")
        js_wanted = set(re.findall(r'"([a-z_]+\.json)"', js.split("GENERATION_ARTIFACTS")[1].split("]")[0]))
        swift = (self.repo / "macos" / "Hisn" / "ListUpdater.swift").read_text(encoding="utf-8")
        swift_wanted = set(re.findall(r'"([a-z_.]+)"', swift.split("generationFiles")[1].split("]")[0]))
        for name in js_wanted | swift_wanted - {"manifest.json", "manifest.json.sig"}:
            self.assertIn(name, produced, f"{name} is requested by a client but not built")


class TestCoreFill(unittest.TestCase):
    """The bundled core is budgeted; the fill must be explainable, not arbitrary."""

    def cfg(self, **overrides):
        base = {
            "core_capacity": 10,
            "core_fill": {
                "sources": ["fill-a", "fill-b"],
                "min_sources": 2,
                "adult_tlds": ["xxx"],
                "adult_tokens": ["porn", "sex"],
            },
            "never_block_suffix": [],
            "never_block_apex": [],
        }
        base.update(overrides)
        return base

    def select(self, core, raw, cfg=None):
        return select_core_fill(core, raw, cfg or self.cfg(),
                                {"core-a": "core", "fill-a": "extended", "fill-b": "extended"})

    def test_a_domain_must_be_corroborated_and_carry_a_signal(self):
        raw = {
            "core-a": {"news.example"},
            "fill-a": {"porn-one.example", "quiet.example"},
            "fill-b": {"porn-one.example", "quiet.example"},
        }
        selected, stats = self.select({"news.example"}, raw)
        self.assertEqual(selected, {"porn-one.example"},
                         "two adult lists agreeing is not enough without an adult signal; "
                         "one list alone is never enough")
        self.assertEqual(stats["eligible"], 1)

    def test_an_existing_core_parent_covers_the_candidate(self):
        raw = {"core-a": {"example.net"}, "fill-a": {"sub.example.net"},
               "fill-b": {"sub.example.net"}}
        selected, _ = self.select({"example.net"}, raw)
        self.assertEqual(selected, set())

    def test_capacity_is_respected_and_the_overflow_is_counted_not_hidden(self):
        raw = {
            "core-a": {"news.example"},
            "fill-a": {f"porn{i}.example" for i in range(20)},
            "fill-b": {f"porn{i}.example" for i in range(20)},
        }
        selected, stats = self.select({"news.example"}, raw,
                                      self.cfg(core_capacity=6))
        self.assertEqual(len(selected), 5)
        self.assertGreater(stats["deferred"], 0)
        self.assertEqual(stats["selected"] + stats["deferred"], stats["eligible"])
        self.assertEqual(len(selected), stats["selected"])

    def test_selection_is_deterministic(self):
        raw = {
            "core-a": {"news.example"},
            "fill-a": {"b-porn.example", "a-porn.example", "c.xxx"},
            "fill-b": {"b-porn.example", "a-porn.example", "c.xxx"},
        }
        first, _ = self.select({"news.example"}, raw)
        second, _ = self.select({"news.example"}, raw)
        self.assertEqual(first, second)
        self.assertEqual(first, {"a-porn.example", "b-porn.example", "c.xxx"})

    def test_signal_prefers_an_adult_tld_then_an_idn_then_a_token(self):
        fill = self.cfg()["core_fill"]
        self.assertEqual(core_fill_signal("shop.xxx", fill), 4)
        self.assertEqual(core_fill_signal("xn--abc.example", fill), 3)
        self.assertEqual(core_fill_signal("pornshop.example", fill), 2)
        self.assertEqual(core_fill_signal("quiet.example", fill), 0)

    def test_a_malformed_fill_configuration_fails_loudly(self):
        for cfg in (self.cfg(core_capacity=0),
                    self.cfg(core_fill={"sources": [], "min_sources": 2,
                                        "adult_tlds": ["xxx"], "adult_tokens": ["porn"]}),
                    self.cfg(core_fill={"sources": ["fill-a"], "min_sources": 0,
                                        "adult_tlds": ["xxx"], "adult_tokens": ["porn"]}),
                    self.cfg(core_fill={"sources": ["fill-a"], "min_sources": 2,
                                        "adult_tlds": [], "adult_tokens": ["porn"]})):
            with self.subTest(cfg=cfg), self.assertRaises(SystemExit):
                self.select({"news.example"},
                            {"fill-a": {"porn.example"}, "fill-b": {"porn.example"}}, cfg)


if __name__ == "__main__":
    unittest.main(verbosity=2)
