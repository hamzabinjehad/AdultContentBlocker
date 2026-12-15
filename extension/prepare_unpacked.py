#!/usr/bin/env python3
"""Prepare a fresh browser-specific unpacked extension without changing source.

    python3 extension/prepare_unpacked.py --out dist/hisn-unpacked-chrome-1.0.1

The destination must not already exist. This preserves manifest bytes (including
the pinned development key), unlike the Web Store package. A browser may write
its own cache into the prepared folder; prepare a NEW folder for another browser
or when that cache prevents loading. Existing folders are never repaired/deleted.
"""

from __future__ import annotations

import argparse
import fnmatch
import hashlib
from html.parser import HTMLParser
import json
import os
from pathlib import Path, PurePosixPath
import re
import shutil
import stat
import sys
from urllib.parse import unquote, urlsplit

SOURCE = Path(__file__).resolve().parent
SKIP_DIRECTORIES = {"test", "eval", "keys", "scripts", "dist", "__MACOSX", "node_modules"}
SKIP_FILES = {"package.sh", "check_package.py", "prepare_unpacked.py", "id_rsa", "id_ed25519"}
VISUAL_BUILD_FILES = {"visual/engine.js", "visual/build.mjs", "visual/package.json", "visual/pnpm-lock.yaml"}
# FaceRes (the women/men settings' model) ships in the browser extension too since 2026-11-28:
# it separates women from men far better than the 64x64 classifier (AUC 0.97 against 0.80,
# docs/ANDROID_VISUAL_ACCURACY_2026-11-19.md) for 7 MB more. visual/broker.js uses it when present.
# Nothing recorded by the engine build is held back from this package any more.
ANDROID_ONLY_VISUAL = set()
SKIP_SUFFIXES = {".py", ".pyc", ".sh", ".pem", ".key", ".p12", ".pfx", ".crx", ".zip",
                 ".mobileprovision", ".provisionprofile"}
# intent/intent.bin: the meaning judge's model (lib/intent.js), fetched by the worker at run time.
REQUIRED_DYNAMIC = ("content/feed.js", "content/scan.js", "content/short-video.js", "content/social-media.css", "seed/terms.json",
                    "intent/intent.bin")
VISUAL_REQUIRED = (
    "content/visual.js", "content/visual-effects.js", "content/visual-gate.css", "visual/capture.js", "visual/broker.js", "visual/verdict-cache.js", "visual/offscreen.html",
    "visual/offscreen.js", "visual/offscreen-sender.js", "visual/engine.bundle.js", "visual/engine.bundle.js.LEGAL.txt", "visual/assets.json",
    "visual/models/blazeface.json", "visual/models/gender.json",
    "visual/models/faceres.json", "visual/models/faceres.bin", "visual/notices/hse-facerec-Apache-2.0.txt",
    "visual/notices/human-models-MIT.txt", "visual/notices/face-classification-MIT.txt",
    "visual/notices/mediapipe-Apache-2.0.txt", "visual/notices/nsfwjs-LICENSE.txt",
    "visual/notices/@vladmandic-human-LICENSE.txt", "visual/notices/tensorflowjs-Apache-2.0.txt",
    "visual/notices/buffer-LICENSE.txt",
    "visual/wasm/tfjs-backend-wasm.wasm", "visual/wasm/tfjs-backend-wasm-simd.wasm",
    "visual/wasm/tfjs-backend-wasm-threaded-simd.wasm",
)
MODULE_IMPORT = re.compile(
    r"^\s*(?:import|export)\s+(?:[^;\"']*?\bfrom\s*)?[\"']([^\"']+)[\"']",
    re.MULTILINE,
)
DYNAMIC_IMPORT = re.compile(r"\bimport\(\s*[\"']([^\"']+)[\"']\s*\)")


class PreparationError(ValueError):
    """The folder cannot safely be prepared or is structurally incomplete."""


class PageAssets(HTMLParser):
    def __init__(self):
        super().__init__()
        self.assets = []

    def handle_starttag(self, tag, attrs):
        attribute = {"script": "src", "link": "href", "img": "src"}.get(tag)
        if attribute and (value := dict(attrs).get(attribute)):
            self.assets.append(value)


def _skip(path: Path, directory: bool) -> bool:
    name = path.name
    # _locales is the one legitimate Chromium localization resource directory.
    if name.startswith(".") or (name.startswith("_") and name != "_locales"):
        return True
    if directory:
        return name in SKIP_DIRECTORIES
    return name in SKIP_FILES or path.suffix.lower() in SKIP_SUFFIXES


def _inventory(source: Path, prefix="") -> list[str]:
    files = []
    for entry in sorted(source.iterdir()):
        mode = entry.lstat().st_mode
        # Never follow an unknown link, including a link named like excluded
        # tooling/cache. Excluded ordinary directories are not traversed.
        if stat.S_ISLNK(mode):
            raise PreparationError(f"source contains a symlink: {entry}")
        directory = stat.S_ISDIR(mode)
        if _skip(entry, directory):
            continue
        relative = f"{prefix}/{entry.name}" if prefix else entry.name
        if relative in VISUAL_BUILD_FILES or relative in ANDROID_ONLY_VISUAL:
            continue
        if directory:
            files.extend(_inventory(entry, relative))
        elif stat.S_ISREG(mode):
            files.append(relative)
        else:
            raise PreparationError(f"source contains a non-regular entry: {entry}")
    return files


def _copy_file(source: Path, target: Path) -> None:
    # Reject a file replaced by a symlink after validation where supported.
    # This user-invoked copy assumes the source tree is not changed concurrently.
    if source.is_symlink():
        raise PreparationError(f"source contains a symlink: {source}")
    flags = os.O_RDONLY | getattr(os, "O_NOFOLLOW", 0)
    with os.fdopen(os.open(source, flags), "rb") as src:
        if not stat.S_ISREG(os.fstat(src.fileno()).st_mode):
            raise PreparationError(f"source is not a regular file: {source}")
        with target.open("xb") as dst:
            shutil.copyfileobj(src, dst)


def _path_without_symlinks(path: Path) -> Path:
    absolute = Path(os.path.abspath(path))
    for component in (absolute, *absolute.parents):
        if component.is_symlink():
            raise PreparationError(f"symlink path is not supported: {component}")
    return absolute


def validate_visual_assets(read_bytes, files, enabled=False) -> None:
    """Detect incomplete or corrupted local model builds, not authenticity.

    The build manifest is not signed. Its hashes bind the prepared files to the
    recorded build output; they do not establish who produced those files.
    The byte reader also permits checking an archive without extracting it.
    """
    files = set(files)
    if not enabled and not ({"visual/broker.js", "content/visual.js", "visual/assets.json"} & files):
        return
    for name in VISUAL_REQUIRED:
        if name not in files:
            raise PreparationError(f"missing bundled visual resource: {name}")
    try:
        manifest = json.loads(read_bytes("visual/assets.json"))
    except (OSError, ValueError, KeyError) as exc:
        raise PreparationError(f"invalid visual/assets.json: {exc}") from exc
    if not isinstance(manifest, dict) or manifest.get("schema") != 1:
        raise PreparationError("visual/assets.json must use schema 1")
    artifacts = manifest.get("artifacts")
    if not isinstance(artifacts, dict) or not artifacts:
        raise PreparationError("visual/assets.json has no recorded artifacts")
    for relative, record in artifacts.items():
        if not isinstance(relative, str) or not relative or "\\" in relative:
            raise PreparationError("invalid visual artifact path")
        parts = PurePosixPath(relative).parts
        if relative.startswith("/") or ".." in parts or relative != PurePosixPath(relative).as_posix():
            raise PreparationError(f"visual artifact escapes bundle: {relative}")
        name = f"visual/{relative}"
        # Recorded by the shared engine build, deliberately not shipped here.
        if name in ANDROID_ONLY_VISUAL:
            continue
        if name not in files:
            raise PreparationError(f"missing recorded visual artifact: {name}")
        if not isinstance(record, dict):
            raise PreparationError(f"invalid visual artifact record: {relative}")
        digest, size = record.get("sha256"), record.get("bytes")
        if not isinstance(digest, str) or not re.fullmatch(r"[a-f0-9]{64}", digest):
            raise PreparationError(f"invalid visual artifact checksum: {relative}")
        if type(size) is not int or not 0 < size <= 50_000_000:
            raise PreparationError(f"invalid visual artifact size: {relative}")
        data = read_bytes(name)
        if len(data) != size or hashlib.sha256(data).hexdigest() != digest:
            raise PreparationError(f"visual artifact differs from recorded build: {relative}")
    required_records = {"engine.bundle.js", "engine.bundle.js.LEGAL.txt", "models/blazeface.json", "models/gender.json"}
    required_records.update(name.removeprefix("visual/") for name in VISUAL_REQUIRED if name.startswith("visual/notices/"))
    for model in ("blazeface", "gender"):
        try:
            definition = json.loads(read_bytes(f"visual/models/{model}.json"))
            groups = definition["weightsManifest"]
            if not isinstance(groups, list) or not groups:
                raise ValueError("weightsManifest is missing")
            shards = [shard for group in groups for shard in group["paths"]]
            if not shards or any(not isinstance(shard, str) or not re.fullmatch(
                    r"[a-zA-Z0-9_.-]+\.bin", shard) for shard in shards):
                raise ValueError("invalid model weight paths")
        except (OSError, ValueError, TypeError, KeyError) as exc:
            raise PreparationError(f"invalid bundled visual model {model}: {exc}") from exc
        required_records.update(f"models/{shard}" for shard in shards)
    missing = required_records - artifacts.keys()
    if missing:
        raise PreparationError(f"visual build has no checksum for: {', '.join(sorted(missing))}")


def validate(folder: Path, files=None) -> None:
    """Check bundled dependencies, not browser permissions or protection state.

    The import check handles the static/literal imports used by this extension;
    it is deliberately not a JavaScript parser or a guarantee about future
    computed runtime imports. Hisn's dynamically injected scripts are explicit.
    """
    try:
        manifest = json.loads((folder / "manifest.json").read_bytes())
    except (OSError, ValueError) as exc:
        raise PreparationError(f"invalid or missing manifest.json: {exc}") from exc
    if not isinstance(manifest, dict) or manifest.get("manifest_version") != 3:
        raise PreparationError("manifest must describe a Manifest V3 extension")
    if not isinstance(manifest.get("name"), str) or not manifest["name"]:
        raise PreparationError("manifest name is missing")
    if not isinstance(manifest.get("version"), str) or not manifest["version"]:
        raise PreparationError("manifest version is missing")
    if not isinstance(manifest.get("key"), str) or not manifest["key"]:
        raise PreparationError("local manifest key is required to preserve the extension identity")
    files = set(_inventory(folder) if files is None else files)
    validate_visual_assets(lambda name: (folder / name).read_bytes(), files,
                           enabled="offscreen" in manifest.get("permissions", []))

    def require(reference, owner="", wildcard=False):
        if not isinstance(reference, str) or not reference:
            raise PreparationError(f"invalid resource reference in {owner or 'manifest'}")
        url = urlsplit(reference)
        if url.scheme or url.netloc or "\\" in reference:
            raise PreparationError(f"resource must be bundled locally: {reference}")
        decoded = unquote(url.path)
        path = PurePosixPath(decoded)
        if path.is_absolute() or ".." in path.parts and not owner:
            raise PreparationError(f"resource escapes extension: {reference}")
        joined = os.path.normpath(str(PurePosixPath(owner).parent / path)).replace(os.sep, "/")
        if joined == ".." or joined.startswith("../"):
            raise PreparationError(f"resource escapes extension: {reference}")
        if wildcard and any(char in joined for char in "*?["):
            if not any(fnmatch.fnmatchcase(name, joined) for name in files):
                raise PreparationError(f"resource pattern has no bundled files: {joined}")
        elif joined not in files:
            raise PreparationError(f"missing bundled resource: {joined}")

    worker = manifest.get("background", {}).get("service_worker")
    require(worker)
    action = manifest.get("action", {})
    for page in (action.get("default_popup"), manifest.get("options_page"),
                 manifest.get("options_ui", {}).get("page")):
        if page:
            require(page)
    for icons in (manifest.get("icons", {}), action.get("default_icon", {})):
        for resource in (icons.values() if isinstance(icons, dict) else [icons]):
            require(resource)
    for script in manifest.get("content_scripts", []):
        for resource in script.get("js", []) + script.get("css", []):
            require(resource)
    for rule in manifest.get("declarative_net_request", {}).get("rule_resources", []):
        require(rule.get("path"))
    for resource_set in manifest.get("web_accessible_resources", []):
        for resource in resource_set.get("resources", []):
            require(resource, wildcard=True)
    for resource in REQUIRED_DYNAMIC:
        require(resource)
    default_locale = manifest.get("default_locale")
    if default_locale:
        if not isinstance(default_locale, str) or "/" in default_locale or "\\" in default_locale:
            raise PreparationError("invalid manifest default_locale")
        require(f"_locales/{default_locale}/messages.json")

    for relative in sorted(files):
        path = folder / relative
        if relative.endswith(".html"):
            parser = PageAssets()
            parser.feed(path.read_text(encoding="utf-8"))
            for resource in parser.assets:
                require(resource, relative)
        elif relative.endswith(".js"):
            code = path.read_text(encoding="utf-8")
            for resource in MODULE_IMPORT.findall(code) + DYNAMIC_IMPORT.findall(code):
                if not resource.startswith(("./", "../")):
                    raise PreparationError(f"non-relative module import in {relative}: {resource}")
                require(resource, relative)


EDITIONS = ("hisn", "unrot")
# What moment.html, moment.css and moment.js load from unrot/ (moment.js
# imports unrot/blocked.js for places and the breath).
HISN_KEEPS_FROM_UNROT = ("unrot/common.css", "unrot/pages.css", "unrot/blocked.js",
                         "unrot/glass-sprout.jpg", "unrot/icons/*.webp")


def _apply_edition(output: Path, edition: str) -> None:
    """Turn a copied tree into one product. Hisn drops the Unrot folder; Unrot
    merges its manifest overlay (name, icon, popup, its own key and id) and
    replaces edition.js. The shared code is identical in both."""
    unrot = output / "unrot"
    if edition == "hisn":
        # The moment page (worker/distraction.js is shared, so Hisn shows it
        # too) is drawn with Unrot's page look and objects. Keep exactly what
        # it loads; drop the popup, settings, block page and in-page script.
        if unrot.exists():
            for path in sorted(unrot.rglob("*"), reverse=True):
                relative = path.relative_to(output).as_posix()
                if path.is_dir():
                    if not any(path.iterdir()):
                        path.rmdir()
                elif not any(fnmatch.fnmatchcase(relative, keep) for keep in HISN_KEEPS_FROM_UNROT):
                    path.unlink()
            if unrot.exists() and not any(unrot.iterdir()):
                unrot.rmdir()
        return
    manifest_path = output / "manifest.json"
    manifest = json.loads(manifest_path.read_bytes())
    overlay = json.loads((unrot / "manifest.overlay.json").read_bytes())
    for key, value in overlay.items():
        if key.startswith("_"):
            continue
        if isinstance(value, dict) and isinstance(manifest.get(key), dict):
            manifest[key] = {**manifest[key], **value}
        else:
            manifest[key] = value
    manifest_path.write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
    shutil.copyfile(unrot / "edition.js", output / "edition.js")
    # Unrot's block page takes the place of Hisn's: every rule already points
    # at /blocked.html, so the page is swapped instead of a hundred redirects.
    # It is kept as .page in the source so the shared tree never has two pages
    # claiming the same address.
    page = unrot / "blocked.page"
    if page.exists():
        shutil.copyfile(page, output / "blocked.html")
        page.unlink()
    (unrot / "manifest.overlay.json").unlink()
    (unrot / "edition.js").unlink()


def prepare(output: Path, source: Path = SOURCE, edition: str = "hisn") -> Path:
    source = _path_without_symlinks(Path(source))
    output = _path_without_symlinks(Path(output))
    if not source.is_dir():
        raise PreparationError(f"source is not a directory: {source}")
    if output == source or source in output.parents or output in source.parents:
        raise PreparationError("output must not overlap the source directory")
    if os.path.lexists(output):
        raise PreparationError(f"output already exists; choose a fresh folder: {output}")
    # Validate the filtered copy plan before creating any destination. Unknown
    # symlinks fail; browser caches/tooling are neither read nor copied.
    files = _inventory(source)
    validate(source, files)
    output.parent.mkdir(parents=True, exist_ok=True)
    try:
        output.mkdir(exist_ok=False)
    except FileExistsError as exc:
        raise PreparationError(f"output already exists; choose a fresh folder: {output}") from exc
    # No deletion/overwrite on failure, and no atomic transaction claim. A
    # failed copy retains its fresh partial folder with a clear error message.
    try:
        for relative in files:
            target = output / relative
            target.parent.mkdir(parents=True, exist_ok=True)
            _copy_file(source / relative, target)
        if edition not in EDITIONS:
            raise PreparationError(f"unknown edition: {edition}")
        _apply_edition(output, edition)
        validate(output)
        return output
    except (OSError, ValueError, TypeError, AttributeError) as exc:
        raise PreparationError(f"preparation failed; partial output retained at {output}: {exc}") from exc


def main(argv=None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out", required=True, type=Path, help="fresh, nonexistent output folder")
    parser.add_argument("--edition", choices=EDITIONS, default="hisn",
                        help="hisn (default) or unrot: its own name, icon, popup and extension id")
    args = parser.parse_args(argv)
    try:
        output = prepare(args.out, edition=args.edition)
    except (PreparationError, OSError, ValueError, TypeError, AttributeError) as exc:
        print(f"cannot prepare unpacked extension: {exc}", file=sys.stderr)
        return 1
    print(f"Prepared clean unpacked extension: {output}")
    print("Load this folder with Load unpacked. Manifest key and source files were preserved.")
    print("For another browser, prepare a different fresh folder; do not reuse browser-written caches.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
