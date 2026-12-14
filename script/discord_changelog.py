#!/usr/bin/env python3
"""Build the public Unlure Discord changelog payload.

GitHub release notes in this repo include signing details and other internal
text. Discord receives only the body under a ``## For testers`` heading, or
the fields typed into a manual run. The webhook URL and the release body are
read from the environment, never from the command line.

    python3 script/discord_changelog.py --out payload.json
    python3 script/discord_changelog.py --check-webhook
"""
from __future__ import annotations

import argparse
import json
import os
import re
import sys
import urllib.parse
from pathlib import Path

DESCRIPTION_LIMIT = 4096
EMBED_BUDGET = 6000
COLOR = 0xE7C684
FOOTER = "Found a bug? Tell us in 🐞│bug-reports."
SECTION_LABELS = {"**What's new**", "**What to test**"}

_TESTER_HEADING = re.compile(r"^##[ \t]+for[ \t]+testers[ \t]*:?[ \t]*$", re.IGNORECASE)
_NEXT_H2 = re.compile(r"^##[ \t]+\S")
_HASH_HEADING = re.compile(r"^#{1,6}[ \t]+(\S.*?)\s*$")
_VERSION = re.compile(r"[0-9A-Za-z][0-9A-Za-z._+\-() ]{0,59}\Z")
_MD_LINK = re.compile(r"\[([^\]\n]*)\]\(([^)\s]+)\)")
_PRIVATE_URL = re.compile(
    r"(?i)(?:https?://)?(?:www\.)?"
    r"(?:github\.com|raw\.githubusercontent\.com|objects\.githubusercontent\.com|"
    r"api\.github\.com|gist\.github\.com|codeload\.github\.com)"
    r"/[^\s<>()\[\]]+"
)
_HEX = re.compile(
    r"(?<![0-9A-Za-z])(?:[0-9a-fA-F]{64}|[0-9a-fA-F]{40}|[0-9a-fA-F]{32})(?![0-9A-Za-z])"
)
_FINGERPRINT = re.compile(
    r"(?<![0-9A-Za-z])(?:[0-9A-Fa-f]{2}:){7,}[0-9A-Fa-f]{2}(?![0-9A-Za-z:])"
)
_SECRET_LINE = re.compile(
    r"(?i)(\bhisn\b|hisn_|keystore|\.jks\b|storepass|keypass|signing identity|"
    r"notarytool|begin (?:rsa |openssh |encrypted )?private key|begin certificate)"
)
_LABEL_ONLY = re.compile(
    r"(?i)^\s*(?:sha-?256|sha-?1|sha-?512|md5|checksum|fingerprint|commit(?:\s+id)?|hash)\s*:?\s*$"
)
_PRIVATE_HOSTS = {
    "github.com",
    "www.github.com",
    "raw.githubusercontent.com",
    "objects.githubusercontent.com",
    "api.github.com",
    "gist.github.com",
    "codeload.github.com",
}
_DISCORD_HOSTS = {
    "discord.com",
    "discordapp.com",
    "canary.discord.com",
    "ptb.discord.com",
}
_ERRORS = {
    "empty": "A version is required.",
    "link": "The version must be a version number, not a link.",
    "chars": "The version should look like 1.6.0.",
    "whats_new": "The manual post needs a What's new section.",
    "mode": "The changelog mode is not manual or release.",
    "title": "The public title does not fit Discord's limits.",
}


class Skip(Exception):
    def __init__(self, reason: str) -> None:
        self.reason = reason


def discord_len(text: str) -> int:
    """Discord counts UTF-16 code units, not Unicode code points."""
    return len(text.encode("utf-16-le")) // 2


def _lines(body: str) -> list[str]:
    text = (body or "").replace("\ufeff", "").replace("\r\n", "\n").replace("\r", "\n")
    return text.split("\n")


def _is_fence(line: str) -> bool:
    return line.lstrip().startswith("```")


def extract_tester_section(body: str) -> str | None:
    """Text under ``## For testers``, or None when that heading is absent.

    The match is case-insensitive. An optional colon is allowed. The section
    ends at the next level-2 heading. Headings inside fenced code are ignored.
    A present but empty section returns an empty string.
    """
    lines = _lines(body)
    in_fence = False
    start = None
    for index, line in enumerate(lines):
        if _is_fence(line):
            in_fence = not in_fence
            continue
        if in_fence:
            continue
        if _TESTER_HEADING.match(line):
            start = index + 1
            break
    if start is None:
        return None
    end = len(lines)
    in_fence = False
    for index in range(start, len(lines)):
        line = lines[index]
        if _is_fence(line):
            in_fence = not in_fence
            continue
        if not in_fence and _NEXT_H2.match(line):
            end = index
            break
    return "\n".join(lines[start:end]).strip()


def _canonical_label(title: str) -> str | None:
    text = title.strip()
    for _ in range(3):
        text = text.strip().rstrip(":").strip()
        for marker in ("**", "__"):
            if text.startswith(marker) and text.endswith(marker) and len(text) > 4:
                text = text[len(marker):-len(marker)]
                break
        else:
            break
    text = text.replace("\u2019", "'").replace("\u2018", "'")
    key = re.sub(r"\s+", " ", text).lower()
    if key in {"what's new", "whats new"}:
        return "What's new"
    if key == "what to test":
        return "What to test"
    return None


def present_public_text(text: str) -> str:
    """Turn markdown headings into Discord bold labels. Fenced code is kept."""
    out = []
    in_fence = False
    for line in _lines(text):
        if _is_fence(line):
            in_fence = not in_fence
            out.append(line)
            continue
        if not in_fence:
            hashed = _HASH_HEADING.match(line.strip())
            if hashed:
                title = hashed.group(1).strip()
                out.append(f"**{_canonical_label(title) or title}**")
                continue
            label = _canonical_label(line.strip())
            if label:
                out.append(f"**{label}**")
                continue
        out.append(line)
    return "\n".join(out).strip()


def _is_private_url(url: str) -> bool:
    candidate = (url or "").strip().strip("<>").rstrip(".,);:!?")
    if not candidate:
        return False
    if "://" not in candidate:
        candidate = "https://" + candidate
    host = (urllib.parse.urlparse(candidate).hostname or "").lower()
    return host in _PRIVATE_HOSTS


def _redact_line(line: str) -> tuple[str, int]:
    removed = 0

    def replace_md(match: re.Match[str]) -> str:
        nonlocal removed
        label, url = match.group(1), match.group(2).strip()
        if not _is_private_url(url):
            return match.group(0)
        removed += 1
        if not label.strip() or _is_private_url(label):
            return ""
        return label

    line = _MD_LINK.sub(replace_md, line)

    def replace_url(match: re.Match[str]) -> str:
        nonlocal removed
        raw = match.group(0)
        trimmed = raw.rstrip(".,);:!?")
        suffix = raw[len(trimmed):]
        if _is_private_url(trimmed):
            removed += 1
            return suffix
        return raw

    line = _PRIVATE_URL.sub(replace_url, line)
    line, hexes = _HEX.subn("", line)
    removed += hexes
    line, prints = _FINGERPRINT.subn("", line)
    removed += prints
    line = re.sub(r"[ \t]{2,}", " ", line).rstrip()
    return line, removed


def redact_private(text: str) -> tuple[str, int]:
    """Drop repository links, hashes, and lines that carry internal names.

    Returns the cleaned text and how many removals happened. The count is only
    a signal for the job summary; the removed text is never returned.
    """
    removed = 0
    kept: list[str] = []
    for line in _lines(text):
        if _SECRET_LINE.search(line):
            removed += 1
            continue
        cleaned, count = _redact_line(line)
        removed += count
        if not cleaned.strip():
            if count:
                continue
            kept.append("")
            continue
        if _LABEL_ONLY.match(cleaned):
            removed += 1
            continue
        kept.append(cleaned)
    collapsed = re.sub(r"\n{3,}", "\n\n", "\n".join(kept)).strip()
    return collapsed, removed


def drop_empty_sections(description: str) -> str:
    chunks: list[str] = []
    heading: str | None = None
    body: list[str] = []

    def flush() -> None:
        text = "\n".join(body).strip()
        if heading and text:
            chunks.append(f"{heading}\n{text}")
        elif heading is None and text:
            chunks.append(text)

    for line in description.split("\n"):
        stripped = line.strip()
        if stripped in SECTION_LABELS:
            flush()
            heading = stripped
            body = []
            continue
        body.append(line)
    flush()
    return "\n\n".join(chunks).strip()


def typed_text(value: str) -> str:
    """Manual inputs may carry real newlines or the two characters backslash-n."""
    text = value or ""
    text = text.replace("\\r\\n", "\n").replace("\\n", "\n").replace("\\r", "\n")
    return text.replace("\r\n", "\n").replace("\r", "\n")


def public_version(raw: str) -> str:
    text = " ".join((raw or "").split())
    if len(text) >= 2 and text[0] in {"v", "V"} and text[1].isdigit():
        text = text[1:].strip()
    if not text:
        raise ValueError("empty")
    lowered = text.lower()
    if "://" in text or "github.com" in lowered or "/" in text or "@" in text:
        raise ValueError("link")
    if not _VERSION.fullmatch(text):
        raise ValueError("chars")
    return text


def _prefix_for_units(text: str, units: int) -> str:
    if units <= 0:
        return ""
    used = 0
    chars: list[str] = []
    for char in text:
        width = discord_len(char)
        if used + width > units:
            break
        chars.append(char)
        used += width
    return "".join(chars)


def truncate_discord(text: str, limit: int) -> str:
    """Shorten text to Discord's UTF-16 limit, ending on a break when we can."""
    cleaned = text.strip()
    if discord_len(cleaned) <= limit:
        return cleaned
    ellipsis = "…"
    budget = limit - discord_len(ellipsis)
    if budget < 1:
        return _prefix_for_units(ellipsis, limit)
    cut = _prefix_for_units(cleaned, budget)
    boundary = cut
    for separator in ("\n\n", "\n", " "):
        index = cut.rfind(separator)
        if index != -1 and discord_len(cut[:index]) >= max(1, budget // 2):
            boundary = cut[:index]
            break
    boundary = boundary.rstrip()
    if boundary.count("**") % 2 == 1:
        boundary = boundary[:boundary.rfind("**")].rstrip()
    if not boundary:
        boundary = cut.rstrip()
    if discord_len(boundary) + discord_len(ellipsis) > limit:
        boundary = _prefix_for_units(boundary, budget).rstrip()
    return boundary + ellipsis


def fit_description(title: str, description: str) -> str:
    overhead = discord_len(title) + discord_len(FOOTER)
    room = min(DESCRIPTION_LIMIT, EMBED_BUDGET - overhead)
    if room < 1:
        raise ValueError("title")
    return truncate_discord(description, room)


def build_payload(version: str, description: str) -> dict:
    title = f"📦 Unlure {version}"
    if discord_len(title) > 256:
        raise ValueError("title")
    fitted = fit_description(title, description)
    embed = {
        "title": title,
        "description": fitted,
        "color": COLOR,
        "footer": {"text": FOOTER},
    }
    total = discord_len(title) + discord_len(fitted) + discord_len(FOOTER)
    if discord_len(fitted) > DESCRIPTION_LIMIT or total > EMBED_BUDGET:
        raise RuntimeError("embed exceeds Discord's limits")
    return {"allowed_mentions": {"parse": []}, "embeds": [embed]}


def _clean_part(text: str) -> tuple[str, int]:
    cleaned, removed = redact_private(present_public_text(text))
    return cleaned.strip(), removed


def render_parts(parts: list[tuple[str | None, str]]) -> str:
    chunks = []
    for heading, body in parts:
        body = body.strip()
        if not body:
            continue
        if heading:
            chunks.append(f"**{heading}**\n{body}")
        else:
            chunks.append(body)
    return "\n\n".join(chunks).strip()


def build_from_env(env: os._Environ[str] | dict[str, str]) -> tuple[dict, int]:
    mode = (env.get("CHANGELOG_MODE") or "manual").strip().lower()
    version = public_version(env.get("CHANGELOG_VERSION") or "")
    removed = 0
    if mode == "release":
        section = extract_tester_section(env.get("CHANGELOG_RELEASE_BODY") or "")
        if section is None:
            raise Skip("no-section")
        description, removed = _clean_part(section)
        description = drop_empty_sections(description)
        if not description:
            raise Skip("redacted-empty" if removed else "empty")
    elif mode == "manual":
        whats_new = typed_text(env.get("CHANGELOG_WHATS_NEW") or "").strip()
        if not whats_new:
            raise ValueError("whats_new")
        whats, whats_removed = _clean_part(whats_new)
        test_text, test_removed = _clean_part(typed_text(env.get("CHANGELOG_WHAT_TO_TEST") or ""))
        note, note_removed = _clean_part(typed_text(env.get("CHANGELOG_DOWNLOAD_NOTE") or ""))
        removed = whats_removed + test_removed + note_removed
        description = render_parts([
            ("What's new", whats),
            ("What to test", test_text),
            (None, note),
        ])
        if not description:
            raise Skip("redacted-empty" if removed else "empty")
    else:
        raise ValueError("mode")
    return build_payload(version, description), removed


def webhook_is_discord(url: str) -> bool:
    parts = urllib.parse.urlparse((url or "").strip())
    host = (parts.hostname or "").lower()
    return (
        parts.scheme == "https"
        and host in _DISCORD_HOSTS
        and (parts.path or "").startswith("/api/webhooks/")
        and not parts.username
        and not parts.password
        and " " not in (url or "")
    )


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Build a public Unlure Discord changelog payload.")
    parser.add_argument("--out", help="Where to write the webhook JSON.")
    parser.add_argument("--check-webhook", action="store_true", help="Check DISCORD_CHANGELOG_WEBHOOK only.")
    args = parser.parse_args(argv)
    if args.check_webhook:
        return 0 if webhook_is_discord(os.environ.get("DISCORD_CHANGELOG_WEBHOOK", "")) else 1
    if not args.out:
        print("An output path is required.", file=sys.stderr)
        return 1
    try:
        payload, removed = build_from_env(os.environ)
    except Skip as skip:
        print(f"skip {skip.reason}")
        return 2
    except ValueError as exc:
        code = exc.args[0] if exc.args else ""
        print(_ERRORS.get(str(code), "The changelog post could not be built."), file=sys.stderr)
        return 1
    Path(args.out).write_text(json.dumps(payload, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"post redacted={removed}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
