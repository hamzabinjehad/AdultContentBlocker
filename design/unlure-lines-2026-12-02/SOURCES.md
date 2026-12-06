# Unlure: lines from books (2 Dec 2026)

127 lines from 25 public-domain books, in `android/app/src/general/assets/lines/lines.tsv`.
Every line is checked word for word against the book by `tools/unlure-lines/check_lines.py`.

## How they were found

1. **Goodreads, for what people love.** About 2,000 popular quotes were read from 23 Goodreads
   tags (self-control, discipline, temptation, lust, habits, willpower, attention, distraction,
   time-management, focus, desire, addiction, chastity, stoicism, perseverance, idleness,
   pleasure, passions, self-mastery, character, virtue...), 3 pages each.
2. **The books, for what is true.** Each Goodreads quote was matched against the full text of
   about 40 public-domain books. Most popular "classic" quotes are not in the book as written:
   "You have power over your mind - not outside events" (6,117 likes, credited to *Meditations*)
   does not appear in Marcus Aurelius; "Thou hast made us for thyself, O Lord" is a modern
   rewording of Augustine; Seneca's "It is not the man who has too little that is poor" is a
   paraphrase of Gummere's "It is not the man who has too little, but the man who craves more,
   that is poor". Only the book's own wording went in.
3. **Reading the books.** Most lines came from going straight to the passages that fit Unlure:
   Seneca's letters on pleasure and time (1, 2, 7, 39, 51, 116), Epictetus on fighting an
   "appearance" (Discourses II, 18), William James's chapter on Habit, Thoreau's "Higher Laws",
   Augustine's Book VIII, à Kempis on temptation (Book I, 13), Smiles on self-control.

## Rules for a line

* The book is in the public domain, in a translation that is too (all printed before 1930).
* The text is the book's own; only typography changes (italic marks dropped, `--` as an em dash,
  the first letter capitalised when a line starts inside a sentence, a drop-capital word in
  ordinary case). The checker enforces exactly this.
* A line Epictetus's translator lists as "attributed" says so in its place: `Fragment XV (attributed)`.
* Lines that read wrong out of context were left out (Wilde's "The only way to get rid of a
  temptation is to yield to it" is Lord Henry's corruption of Dorian, not advice).
* No modern books: their quotes are under copyright, and a paid app showing many of them is a
  risk. Short quotes from modern books (Atomic Habits, Dopamine Nation...) would need the owner's
  decision first.

## Topics

`urge` (Urges), `habit` (Habits), `time` (Time), `focus` (Focus), `self` (Self-mastery),
`fall` (After a slip). A line may carry two.

## Re-checking

```
python3 -I tools/unlure-lines/check_lines.py ~/unlure-books --fetch
```

Downloads the books into the folder once (Gutenberg mirror; Seneca from Wikisource, slowly:
Wikisource rate-limits), then checks every line. gutenberg.org itself was down for maintenance
on 2 Dec 2026; the mirror at mirror.csclub.uwaterloo.ca worked.

## Where they show

* Today: one line a day (`BookLines.daily`), under the day's cards; tap opens the page.
* "From books" page (Today → More → From books, route `lines`): topic chips, search over words,
  authors and book titles (every word, any order, word prefixes), tap a line to share it.
