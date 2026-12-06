#!/usr/bin/env python3
"""Checks every line in Unlure's book lines (android/app/src/general/assets/lines/lines.tsv)
against the public-domain book it names, letter for letter.

    python3 -I tools/unlure-lines/check_lines.py <book-cache-dir> [--fetch] [--file <tsv>]

--file checks another file in the same format, such as pending_permission.tsv (lines waiting for
the author's or publisher's permission, which the app does not load).

The cache holds one plain-text file per book key (<key>.txt). With --fetch, missing books are
downloaded: Project Gutenberg texts from a Gutenberg mirror (gutenberg.org itself refuses scripts
at times), Seneca's letters from Wikisource. Nothing is sent anywhere but those two sites.

Allowed differences, and only these (they are typography, not wording):
  * the book's _italic_ marks are dropped and its "--" is shown as an em dash;
  * runs of spaces and line breaks count as one space;
  * the first letter may be capitalised, since a line may start inside a sentence, and a first
    word the book prints in capitals (a drop capital, as in Bacon's essays) may be shown in
    ordinary case.
Every other letter, word and punctuation mark must be the book's own.

It also refuses: unknown book keys, unknown topics, unbalanced quotation marks, empty text,
and the same line twice. Exit code 0 means every line was found.
"""
import json, re, sys, time, urllib.parse, urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
TSV = ROOT / 'android/app/src/general/assets/lines/lines.tsv'
TOPICS = {'urge', 'habit', 'time', 'focus', 'self', 'fall'}
MIRROR = 'https://mirror.csclub.uwaterloo.ca/gutenberg'
AGENT = {'User-Agent': 'UnlureLinesCheck/1.0 (book quote checker)'}


def get(url):
    return urllib.request.urlopen(urllib.request.Request(url, headers=AGENT), timeout=90).read()


def fetch_gutenberg(num, dest):
    path = '/'.join(num[:-1]) + '/' + num if len(num) > 1 else '0/' + num
    for suffix in ('-0.txt', '.txt', '-8.txt'):
        try:
            dest.write_bytes(get(f'{MIRROR}/{path}/{num}{suffix}'))
            return
        except Exception:
            continue
    raise SystemExit(f'could not download Gutenberg book {num}')


def fetch_wikisource(title, dest):
    parts = []
    for n in range(1, 125):
        url = 'https://en.wikisource.org/w/api.php?' + urllib.parse.urlencode(dict(
            action='parse', page=f'{title}/Letter {n}', prop='text', format='json', formatversion=2))
        for attempt in range(5):
            try:
                html = json.loads(get(url))['parse']['text']
                break
            except Exception:
                time.sleep(20)
        else:
            raise SystemExit(f'could not download {title}, letter {n}')
        html = re.sub(r'<sup.*?</sup>', '', html, flags=re.S)
        text = re.sub(r'<[^>]+>', '', re.sub(r'</p>|<br ?/?>', '\n', html))
        import html as h
        parts.append(f'\n\n=== LETTER {n} ===\n' + h.unescape(text))
        time.sleep(3)
    dest.write_text(''.join(parts), encoding='utf-8')


def fetch_easypeasy(lang, dest):
    import html as h
    book = json.loads(get(f'https://easypeasymethod.org/books/{lang}/book.json'))
    parts = []
    for c in book['chapters']:
        t = re.sub(r'</p>|<br ?/?>|</li>|</h\d>', '\n', c['html'])
        parts.append(f"\n\n=== {c['title']} ===\n" + h.unescape(re.sub(r'<[^>]+>', '', t)))
    dest.write_text(''.join(parts), encoding='utf-8')


def norm(s):
    s = s.replace('\r', '').replace('​', '').replace('_', '').replace('--', '—')
    return re.sub(r'\s+', ' ', s)


def body(s):
    a = re.search(r'\*\*\* ?START OF.*?\*\*\*', s)
    b = re.search(r'\*\*\* ?END OF', s)
    return s[a.end() if a else 0: b.start() if b else len(s)]


def main():
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    cache = Path(sys.argv[1])
    cache.mkdir(parents=True, exist_ok=True)
    fetch = '--fetch' in sys.argv
    tsv = Path(sys.argv[sys.argv.index('--file') + 1]) if '--file' in sys.argv else TSV
    lines = tsv.read_text(encoding='utf-8').split('\n')
    if lines[0] != '#unlure-lines\t1':
        raise SystemExit('lines.tsv: bad header')
    books, texts, problems, seen = {}, {}, [], set()
    count = 0
    for i, line in enumerate(lines[1:], start=2):
        if not line:
            continue
        f = line.split('\t')
        if f[0] == 'B':
            if len(f) != 7:
                problems.append(f'line {i}: a book needs 7 fields')
                continue
            books[f[1]] = f[6]
        elif f[0] == 'Q':
            count += 1
            if len(f) != 5:
                problems.append(f'line {i}: a line needs 5 fields')
                continue
            key, place, topics, text = f[1], f[2], f[3], f[4]
            if key not in books:
                problems.append(f'line {i}: unknown book {key}')
                continue
            if not place or not text:
                problems.append(f'line {i}: empty place or text')
            if not set(topics.split(',')) <= TOPICS:
                problems.append(f'line {i}: unknown topic in {topics}')
            if text in seen:
                problems.append(f'line {i}: the same line twice')
            seen.add(text)
            if text.count('"') % 2 or text.count('“') != text.count('”'):
                problems.append(f'line {i}: unbalanced quotation marks')
            if key not in texts:
                src = books[key]
                dest = cache / f'{key}.txt'
                if not dest.exists():
                    if not fetch:
                        raise SystemExit(f'{dest} is missing; run with --fetch')
                    kind, ref = src.split(':', 1)
                    {'gutenberg': fetch_gutenberg, 'wikisource': fetch_wikisource,
                     'easypeasy': fetch_easypeasy}[kind](ref, dest)
                texts[key] = norm(body(dest.read_text(encoding='utf-8', errors='replace')))
            book = texts[key]
            t = norm(text)
            if t in book or t[0].lower() + t[1:] in book:
                continue
            first, _, rest = t.partition(' ')
            if first.upper() + ' ' + rest in book:
                continue
            problems.append(f'line {i}: not found word for word in {key}: {text[:80]}')
        else:
            problems.append(f'line {i}: unknown kind {f[0]}')
    for p in problems:
        print(p)
    print(f'{count} lines from {len(books)} books; {len(problems)} problems')
    sys.exit(1 if problems else 0)


if __name__ == '__main__':
    main()
