#!/usr/bin/env python3
"""Stage a Safari scanner after verifying signed terms and bundled visual assets.

Canonical JS is copied only into generated build products, never maintained as
a source fork. No downloads, keys, browser activation or user data are involved.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import math
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT))
from network.publish import (Rejected, load_key, read_small, validate_manifest,
                             verify_signature, valid_domain)

RESOURCES = {
    "manifest.json": "ios/HisnWebExtension/manifest.json",
    "background.js": "ios/HisnWebExtension/background.js",
    "background.html": "ios/HisnWebExtension/background.html",
    "options.html": "ios/HisnWebExtension/options.html",
    "options.js": "ios/HisnWebExtension/options.js",
    "options.css": "ios/HisnWebExtension/options.css",
    "blocked.html": "ios/HisnWebExtension/blocked.html",
    "blocked.js": "ios/HisnWebExtension/blocked.js",
    "content/scan.js": "extension/content/scan.js",
    "content/feed.js": "extension/content/feed.js",
    "content/visual.js": "extension/content/visual.js",
    "content/visual-effects.js": "extension/content/visual-effects.js",
    "content/visual-gate.css": "extension/content/visual-gate.css",
    "content/social-media.css": "extension/content/social-media.css",
    "visual/capture.js": "extension/visual/capture.js",
    "visual/broker.js": "extension/visual/broker.js",
    "visual/fetch-capture.js": "extension/visual/fetch-capture.js",
    "visual/video-capture.js": "extension/visual/video-capture.js",
    "visual/verdict-cache.js": "extension/visual/verdict-cache.js",
    "visual/decisions.js": "extension/visual/decisions.js",
    "visual/queue.js": "extension/visual/queue.js",
    "visual/hybrid.js": "extension/visual/hybrid.js",
    "visual/gpu-worker.js": "extension/visual/gpu-worker.js",
    "lib/score.js": "extension/lib/score.js",
    "lib/intent.js": "extension/lib/intent.js",
    "lib/language.js": "extension/lib/language.js",
    "lib/normalize.js": "extension/lib/normalize.js",
    "icons/icon-32.png": "extension/icons/icon-32.png",
    "icons/icon-128.png": "extension/icons/icon-128.png",
}

# The Unrot edition (ios/UnrotWebExtension): the same scanner, plus Unrot's popup,
# its own rule book (limits, a pause, Focus, time per site), the pause and closed
# pages, Your day and Breathe. Canonical extension files, copied, never forked.
# A fixed allowlist like the one above: nothing is globbed into the bundle.
UNROT_OVERRIDES = {
    "manifest.json": "ios/UnrotWebExtension/manifest.json",
    "background.js": "ios/UnrotWebExtension/background.js",
    "background.html": "ios/UnrotWebExtension/background.html",
    # Hisn's Safari background is the scanner; Unrot's background imports it.
    "scanner.js": "ios/HisnWebExtension/background.js",
    "edition.js": "extension/unrot/edition.js",
    # Unrot's own closed page: Chrome's living one (unrot/blocked.js, unrot/blocked-life.js),
    # with a link into the app's closed page (unrot://closed).
    "blocked.html": "ios/UnrotWebExtension/blocked.html",
    "blocked.js": "ios/UnrotWebExtension/blocked.js",
    # Short videos: Safari has no registered scripts, so a gate holds content/short-video.js
    # back until the person chooses it in settings.
    "content/short-video-gate.js": "ios/UnrotWebExtension/short-video-gate.js",
}
# Hisn's Safari settings page: Unrot's own settings page (unrot/settings.html) takes its place.
UNROT_DROPS = ("options.html", "options.js", "options.css")
UNROT_RESOURCES = {
    "lib/distraction.js": "extension/lib/distraction.js",
    "lib/generation.js": "extension/lib/generation.js",
    "lib/i18n.js": "extension/lib/i18n.js",
    "lib/locale/ar.js": "extension/lib/locale/ar.js",
    "lib/locale/en.js": "extension/lib/locale/en.js",
    "lib/messages.js": "extension/lib/messages.js",
    "lib/native-link.js": "extension/lib/native-link.js",
    "lib/own-book.js": "extension/lib/own-book.js",
    "lib/pause.js": "extension/lib/pause.js",
    "lib/policy.js": "extension/lib/policy.js",
    "lib/settings.js": "extension/lib/settings.js",
    "lib/status.js": "extension/lib/status.js",
    "lib/toolbar-status.js": "extension/lib/toolbar-status.js",
    "lib/web-protection.js": "extension/lib/web-protection.js",
    "moment.js": "extension/moment.js",
    "moment.html": "extension/moment.html",
    "moment.css": "extension/moment.css",
    "worker/distraction.js": "extension/worker/distraction.js",
    "worker/own.js": "extension/worker/own.js",
    "worker/state.js": "extension/worker/state.js",
    "worker/unrot-page.js": "extension/worker/unrot-page.js",
    "worker/unrot.js": "extension/worker/unrot.js",
    "content/short-video.js": "extension/content/short-video.js",
    "unrot/alive.js": "extension/unrot/alive.js",
    "unrot/blocked-life.js": "extension/unrot/blocked-life.js",
    "unrot/settings.html": "extension/unrot/settings.html",
    "unrot/settings.js": "extension/unrot/settings.js",
    "unrot/settings.css": "extension/unrot/settings.css",
    "unrot/settings-model.js": "extension/unrot/settings-model.js",
    "unrot/glass-tree.webp": "extension/unrot/glass-tree.webp",
    "unrot/blocked.js": "extension/unrot/blocked.js",
    "unrot/breathe.html": "extension/unrot/breathe.html",
    "unrot/breathe.js": "extension/unrot/breathe.js",
    "unrot/calm-sites.js": "extension/unrot/calm-sites.js",
    "unrot/common.css": "extension/unrot/common.css",
    "unrot/day.html": "extension/unrot/day.html",
    "unrot/day.js": "extension/unrot/day.js",
    "unrot/own-pages.css": "extension/unrot/own-pages.css",
    "unrot/page.css": "extension/unrot/page.css",
    "unrot/page.js": "extension/unrot/page.js",
    "unrot/pages.css": "extension/unrot/pages.css",
    "unrot/popup-state.js": "extension/unrot/popup-state.js",
    # Today's tree (a tree a day, as in the apps) and the ring of adult switches.
    "unrot/tree.js": "extension/unrot/tree.js",
    "unrot/tree-view.js": "extension/unrot/tree-view.js",
    "unrot/protect.js": "extension/unrot/protect.js",
    "unrot/tree/glass_empty.webp": "extension/unrot/tree/glass_empty.webp",
    "unrot/tree/glass_dome.webp": "extension/unrot/tree/glass_dome.webp",
    "unrot/tree/tree_soil.webp": "extension/unrot/tree/tree_soil.webp",
    "unrot/tree/tree_sapling.webp": "extension/unrot/tree/tree_sapling.webp",
    "unrot/tree/tree_oak.webp": "extension/unrot/tree/tree_oak.webp",
    "unrot/tree/tree_pine.webp": "extension/unrot/tree/tree_pine.webp",
    "unrot/tree/tree_olive.webp": "extension/unrot/tree/tree_olive.webp",
    "unrot/tree/tree_cherry.webp": "extension/unrot/tree/tree_cherry.webp",
    "unrot/tree/tree_maple.webp": "extension/unrot/tree/tree_maple.webp",
    "unrot/tree/tree_lemon.webp": "extension/unrot/tree/tree_lemon.webp",
    "unrot/tree/tree_willow.webp": "extension/unrot/tree/tree_willow.webp",
    "unrot/tree/tree_dry.webp": "extension/unrot/tree/tree_dry.webp",
    "unrot/popup.css": "extension/unrot/popup.css",
    "unrot/popup.html": "extension/unrot/popup.html",
    "unrot/popup.js": "extension/unrot/popup.js",
    "unrot/welcome.html": "extension/unrot/welcome.html",
    "unrot/welcome.js": "extension/unrot/welcome.js",
    "unrot/glass-cracked.webp": "extension/unrot/glass-cracked.webp",
    "unrot/glass-gold.webp": "extension/unrot/glass-gold.webp",
    "unrot/glass-sapling.webp": "extension/unrot/glass-sapling.webp",
    "unrot/glass-seed.webp": "extension/unrot/glass-seed.webp",
    "unrot/glass-sprout.jpg": "extension/unrot/glass-sprout.jpg",
    "unrot/icons/toolbar-16.png": "extension/unrot/icons/toolbar-16.png",
    "unrot/icons/toolbar-32.png": "extension/unrot/icons/toolbar-32.png",
    "unrot/icons/toolbar-48.png": "extension/unrot/icons/toolbar-48.png",
    "unrot/icons/toolbar-128.png": "extension/unrot/icons/toolbar-128.png",
    "unrot/icons/bolt.webp": "extension/unrot/icons/bolt.webp",
    "unrot/icons/book.webp": "extension/unrot/icons/book.webp",
    "unrot/icons/chart.webp": "extension/unrot/icons/chart.webp",
    "unrot/icons/dial.webp": "extension/unrot/icons/dial.webp",
    "unrot/icons/eye.webp": "extension/unrot/icons/eye.webp",
    "unrot/icons/globe.webp": "extension/unrot/icons/globe.webp",
    "unrot/icons/hourglass.webp": "extension/unrot/icons/hourglass.webp",
    "unrot/icons/incognito.webp": "extension/unrot/icons/incognito.webp",
    "unrot/icons/lifebuoy.webp": "extension/unrot/icons/lifebuoy.webp",
    "unrot/icons/laptop.webp": "extension/unrot/icons/laptop.webp",
    "unrot/icons/leaf.webp": "extension/unrot/icons/leaf.webp",
    "unrot/icons/lock.webp": "extension/unrot/icons/lock.webp",
    "unrot/icons/medal.webp": "extension/unrot/icons/medal.webp",
    "unrot/icons/moon.webp": "extension/unrot/icons/moon.webp",
    "unrot/icons/notebook.webp": "extension/unrot/icons/notebook.webp",
    "unrot/icons/pause.webp": "extension/unrot/icons/pause.webp",
    "unrot/icons/people.webp": "extension/unrot/icons/people.webp",
    "unrot/icons/phone.webp": "extension/unrot/icons/phone.webp",
    "unrot/icons/rocket.webp": "extension/unrot/icons/rocket.webp",
    "unrot/icons/shield.webp": "extension/unrot/icons/shield.webp",
    "unrot/icons/sprout.webp": "extension/unrot/icons/sprout.webp",
    "unrot/icons/target.webp": "extension/unrot/icons/target.webp",
    "unrot/icons/watch.webp": "extension/unrot/icons/watch.webp",
    "unrot/icons/wave.webp": "extension/unrot/icons/wave.webp",
}
EDITIONS = ("hisn", "unrot", "unlure")
# Pictures and the two wording tables are larger than a JSON manifest; still bounded.
UNROT_MAX_BYTES = 512 * 1024

# Fixed runtime allowlist: model-manifest data can never introduce paths, build
# dependencies or external runtime downloads into the Safari extension bundle.
VISUAL_ASSETS = frozenset({
    "engine.bundle.js", "models/blazeface.json", "models/blazeface.bin",
    "models/gender.json", "models/gender.bin", "notices/human-models-MIT.txt",
    "notices/face-classification-MIT.txt", "notices/mediapipe-Apache-2.0.txt",
    "notices/tensorflowjs-Apache-2.0.txt",
    "notices/nsfwjs-LICENSE.txt", "notices/@vladmandic-human-LICENSE.txt",
    "notices/buffer-LICENSE.txt", "engine.bundle.js.LEGAL.txt",
    "wasm/tfjs-backend-wasm.wasm", "wasm/tfjs-backend-wasm-simd.wasm",
    "wasm/tfjs-backend-wasm-threaded-simd.wasm",
    # N017, the adult-picture model (Wingman Jr., Apache-2.0), half precision, about 19 MB.
    "models/n017/model.json", "notices/wingman-n017-Apache-2.0.md",
    *(f"models/n017/group1-shard{i}of5.bin" for i in range(1, 6)),
    # Marqo, the second opinion on borderline pictures (Apache-2.0), about 11 MB. Safari runs it
    # only in the GPU worker (visual/hybrid.js); WebAssembly is far too slow for it.
    "models/marqo/model.json", "notices/marqo-nsfw-Apache-2.0.md",
    *(f"models/marqo/group1-shard{i}of3.bin" for i in range(1, 4)),
})
# In the shared build inventory for the Android app only (FaceRes); verified, never staged.
ANDROID_ONLY_VISUAL = frozenset({"models/faceres.json", "models/faceres.bin",
                                 "notices/hse-facerec-Apache-2.0.txt"})
VISUAL_MAX_BYTES = 32 * 1024 * 1024


def verified_visual_resources(repo: Path = ROOT) -> dict[str, bytes]:
    """Verify the generated, pinned build assets; not an accuracy certification.

    Unlike signed blocklist terms, visual/assets.json is repository build
    metadata. Hash checks detect staging drift, not malicious source changes.
    """
    visual = repo / "extension/visual"
    metadata_raw = read_small(visual / "assets.json")
    try:
        metadata = json.loads(metadata_raw)
    except (ValueError, UnicodeError) as error:
        raise Rejected("invalid visual build metadata") from error
    if (not isinstance(metadata, dict) or metadata.get("schema") != 1
            or not isinstance(metadata.get("revision"), str)
            or len(metadata["revision"]) != 40
            or any(c not in "0123456789abcdef" for c in metadata["revision"])
            or not isinstance(metadata.get("artifacts"), dict)
            or set(metadata["artifacts"]) - ANDROID_ONLY_VISUAL != VISUAL_ASSETS):
        raise Rejected("unexpected visual build asset inventory")
    result = {"visual/assets.json": metadata_raw}
    for name, entry in metadata["artifacts"].items():
        if name in ANDROID_ONLY_VISUAL:
            continue
        raw = read_small(visual / name, VISUAL_MAX_BYTES)
        if (not raw or not isinstance(entry, dict)
                or type(entry.get("bytes")) is not int or len(raw) != entry["bytes"]
                or hashlib.sha256(raw).hexdigest() != entry.get("sha256")):
            raise Rejected(f"visual asset hash or byte count mismatch: {name}")
        result[f"visual/{name}"] = raw
    for model in ("blazeface", "gender"):
        try:
            graph = json.loads(result[f"visual/models/{model}.json"])
            paths = [name for group in graph["weightsManifest"] for name in group["paths"]]
        except (ValueError, UnicodeError, KeyError, TypeError) as error:
            raise Rejected("malformed bundled model manifest") from error
        if paths != [f"{model}.bin"]:
            raise Rejected("unexpected visual model shard path")
    try:
        graph = json.loads(result["visual/models/n017/model.json"])
        paths = [name for group in graph["weightsManifest"] for name in group["paths"]]
    except (ValueError, UnicodeError, KeyError, TypeError) as error:
        raise Rejected("malformed bundled model manifest") from error
    if paths != [f"group1-shard{i}of5.bin" for i in range(1, 6)]:
        raise Rejected("unexpected visual model shard path")
    try:
        graph = json.loads(result["visual/models/marqo/model.json"])
        paths = [name for group in graph["weightsManifest"] for name in group["paths"]]
    except (ValueError, UnicodeError, KeyError, TypeError) as error:
        raise Rejected("malformed bundled model manifest") from error
    if paths != [f"group1-shard{i}of3.bin" for i in range(1, 4)]:
        raise Rejected("unexpected visual model shard path")
    return result


def verified_terms(repo: Path = ROOT) -> tuple[bytes, int]:
    key, _ = load_key(repo / "blocklist/public_key.hex")
    raw = read_small(repo / "seed/manifest.json")
    verify_signature(raw, read_small(repo / "seed/manifest.json.sig", 256), key)
    manifest, version, _, _ = validate_manifest(raw, "domains_core.txt")
    entry = manifest["artifacts"].get("terms.json")
    if entry is None:
        raise Rejected("signed manifest does not include scanner terms")
    content = read_small(repo / "seed/terms.json")
    if len(content) != entry["bytes"] or hashlib.sha256(content).hexdigest() != entry["sha256"]:
        raise Rejected("signed scanner terms hash or byte count mismatch")
    if content != read_small(repo / "extension/seed/terms.json"):
        raise Rejected("canonical extension terms differ from the signed seed")
    try:
        terms = json.loads(content)
    except (ValueError, UnicodeError) as error:
        raise Rejected("invalid scanner terms JSON") from error
    if (not isinstance(terms, dict) or type(terms.get("version")) is not int
            or terms["version"] != version):
        raise Rejected("scanner terms version mismatch")
    positives = terms.get("terms")
    negatives = terms.get("negatives")
    if not isinstance(positives, list) or not positives or not isinstance(negatives, list):
        raise Rejected("empty or malformed scanner term lists")
    for group in [positives, negatives]:
        for term in group:
            if (not isinstance(term, dict) or not isinstance(term.get("t"), str) or not term["t"]
                    or len(term["t"]) > 256 or type(term.get("w")) not in [int, float]
                    or not math.isfinite(term["w"]) or term["w"] == 0
                    or (group is positives and term["w"] < 0)):
                raise Rejected("malformed scanner term")
    exempt = terms.get("exempt_domains")
    if not isinstance(exempt, list) or any(not isinstance(host, str) or not valid_domain(host) for host in exempt):
        raise Rejected("malformed scanner exempt domains")
    return content, version


INTENT_MAX_BYTES = 64 * 1024 * 1024


def verified_intent(repo: Path = ROOT) -> bytes:
    """The meaning judge's model (extension/lib/intent.js), checked against its recorded hash.

    Like the visual assets, extension/intent/intent.json is repository build metadata:
    the check detects staging drift, not a malicious source change.
    """
    try:
        info = json.loads(read_small(repo / "extension/intent/intent.json"))
    except (ValueError, UnicodeError) as error:
        raise Rejected("invalid intent model record") from error
    if (not isinstance(info, dict) or type(info.get("bytes")) is not int
            or not isinstance(info.get("sha256"), str) or len(info["sha256"]) != 64):
        raise Rejected("malformed intent model record")
    content = read_small(repo / "extension/intent/intent.bin", INTENT_MAX_BYTES)
    if len(content) != info["bytes"] or hashlib.sha256(content).hexdigest() != info["sha256"]:
        raise Rejected("intent model hash or byte count mismatch")
    if content[:5] != b"HINT1":
        raise Rejected("intent model has an unknown format")
    return content


def edition_resources(edition: str = "hisn") -> dict[str, str]:
    """Every staged file and where it comes from, for one edition."""
    if edition not in EDITIONS:
        raise Rejected(f"unknown edition: {edition}")
    if edition == "hisn":
        return dict(RESOURCES)
    kept = {name: source for name, source in RESOURCES.items() if name not in UNROT_DROPS}
    return {**kept, **UNROT_RESOURCES, **UNROT_OVERRIDES}


def stage(output: Path, repo: Path = ROOT, edition: str = "hisn") -> dict:
    terms, version = verified_terms(repo)
    # Verify every source before emitting any files. Never recursively include
    # development tests, signing inputs, Chrome policy or native-host machinery.
    contents = {name: read_small(repo / source, UNROT_MAX_BYTES)
                for name, source in edition_resources(edition).items()}
    contents.update(verified_visual_resources(repo))
    contents["seed/terms.json"] = terms
    contents["intent/intent.bin"] = verified_intent(repo)
    output.mkdir(parents=True, exist_ok=True)
    for name, raw in contents.items():
        destination = output / name
        destination.parent.mkdir(parents=True, exist_ok=True)
        destination.write_bytes(raw)
    metadata = {"schema": 1, "version": version,
                "resources": {name: {"sha256": hashlib.sha256(raw).hexdigest(), "bytes": len(raw)}
                              for name, raw in sorted(contents.items())}}
    (output / "scanner-metadata.json").write_text(json.dumps(metadata, sort_keys=True))
    return metadata


# Chrome-only manifest keys and permissions Safari has no use for. Everything else,
# every file and every rule list, is the Chrome Unlure build byte for byte.
SAFARI_DROPS_KEYS = ("key", "minimum_chrome_version", "incognito", "update_url")
SAFARI_DROPS_PERMISSIONS = ("offscreen", "nativeMessaging")
SAFARI_BACKGROUND = """<!doctype html>
<meta charset="utf-8">
<!-- Safari on iPhone: the Chrome worker, run as a module in a background page.
     A page also gives the picture check a document to work in (no offscreen in Safari). -->
<script type="module" src="background.js"></script>
"""


def stage_chrome_copy(output: Path, repo: Path = ROOT) -> dict:
    """The Chrome Unlure extension, unchanged, as a Safari web extension.

    Built by extension/prepare_unpacked.py --edition unrot (the same folder
    loaded in Chrome and Helium), then three Safari adjustments: the service
    worker runs in a background page, the Chrome-only offscreen and native
    messaging permissions go (no Mac app on a phone; the worker's own
    no-app path runs, as in Chrome without the app), and Chrome-only keys go."""
    import importlib.util
    import shutil
    import tempfile
    spec = importlib.util.spec_from_file_location("unpacked", repo / "extension/prepare_unpacked.py")
    unpacked = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(unpacked)
    with tempfile.TemporaryDirectory() as work:
        built = unpacked.prepare(Path(work).resolve() / "unlure", source=repo / "extension", edition="unrot")
        manifest = json.loads((built / "manifest.json").read_bytes())
        for key in SAFARI_DROPS_KEYS:
            manifest.pop(key, None)
        manifest["permissions"] = [name for name in manifest.get("permissions", [])
                                   if name not in SAFARI_DROPS_PERMISSIONS]
        manifest["background"] = {"page": "background.html", "persistent": False}
        if "options_page" in manifest:
            manifest["options_ui"] = {"page": manifest.pop("options_page"), "open_in_tab": True}
        (built / "manifest.json").write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
        if (built / "background.html").exists():
            raise Rejected("the Chrome build already has a background.html")
        (built / "background.html").write_text(SAFARI_BACKGROUND, encoding="utf-8")
        output.mkdir(parents=True, exist_ok=True)
        shutil.copytree(built, output, dirs_exist_ok=True)
    return manifest


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--edition", choices=EDITIONS, default="hisn",
                        help="hisn (default): the scanner alone. unrot: the scanner with Unrot's popup, rules and pages. "
                             "unlure: the Chrome Unlure extension itself, adjusted only where Safari differs")
    args = parser.parse_args()
    if args.edition == "unlure":
        stage_chrome_copy(args.output)
    else:
        stage(args.output, edition=args.edition)
    print(f"Verified and staged the {args.edition} Safari extension (no activation)")


if __name__ == "__main__":
    main()
