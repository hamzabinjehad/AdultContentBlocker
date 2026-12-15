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

## Added 8 Dec 2026: lines on temptation and getting up again

58 new lines (185 in all, from 37 books), aimed at what the first set lacked: lust and craving,
the fantasy that runs ahead of the act, the "only this once / tomorrow" trap, and getting up after
a slip. Every one was found by reading the passage in a Gutenberg text (mirror.csclub.uwaterloo.ca),
not taken from a quote site. 42 of the 58 are 150 characters or shorter.

| Book (translation) | Lines |
|---|---|
| The Dhammapada (Max Müller, 1881) | 8 |
| The Imitation of Christ (Benham) | 7 |
| Epictetus, Discourses + Encheiridion 34 (Long) | 6 |
| Augustine, Confessions VIII and X (Pusey) | 5 |
| Spinoza, Ethics IV–V (Elwes, 1883) | 4 |
| Seneca, Minor Dialogues: On the Happy Life, On the Shortness of Life (Aubrey Stewart, 1889) | 4 |
| Marcus Aurelius, Meditations (Long) | 3 |
| Epictetus, Golden Sayings (Crossley) | 3 |
| Shakespeare, Sonnet 129 | 3 |
| Stevenson, Jekyll and Hyde (Jekyll's own statement) | 3 |
| Shakespeare, Venus and Adonis (Adonis's answer, lines 799–804) | 2 |
| Shakespeare, Hamlet III.4 ("Refrain tonight…", "Assume a virtue…") | 2 |
| Bhagavad Gita, The Song Celestial (Edwin Arnold, 1885) | 2 |
| William James, Talks to Teachers, ch. XV The Will (1899) | 2 |
| Pascal, Pensées 358 (Trotter) | 1 |
| Milton, Comus | 1 |
| Brother Lawrence, Practice of the Presence of God (Revell edition) | 1 |
| Tolstoy, afterword to The Kreutzer Sonata (Tucker, 1890) | 1 |

Topics of the new lines: urge 38, fall 13, self 9, habit 6, focus 4, time 2 (a line may carry two).

Looked at and left out:

* **Tolstoy, The Devil** (Maude, 1926): the hero's struggle is described well, but the story ends
  in his suicide right after he recalls "his struggle, temptation, fall, and renewed struggle".
  Not a book to send a person in a hard moment to. **Father Sergius** turns on cutting off a finger,
  and the **Kreutzer Sonata** itself is told by a man who killed his wife and despises women; only one
  line from Tolstoy's own afterword went in. Most of the afterword argues against marriage itself.
* **Measure for Measure**: "'Tis one thing to be tempted, Escalus, Another thing to fall" and
  "O cunning enemy, that, to catch a saint, With saints dost bait thy hook!" are Angelo's, who falls
  at once: irony, like Wilde's line.
* **Plato**: the Phaedrus charioteer and his two horses needs the whole myth to make sense;
  Sophocles' "mad and furious master" (Republic I) was already in.
* **Brother Lawrence** on Gutenberg #5657 is a 2002 modern rewording (copyrighted); the line came from
  the older Revell translation, #13871.
* **Seneca's Morals** (Gutenberg #56075) is L'Estrange's 1678 abstract, not a translation; the
  Stewart translation (#64576) was used instead.
* **Pascal 171** ("The only thing which consoles us for our miseries is diversion…") reads "this it
  the greatest" in the Gutenberg text, a misprint we may not correct, so it stayed out.
* The **Gita** in Arnold's verse capitalises every line start ("If one Ponders…", "Let him regain His
  kingdom!"); the checker keeps the book's capitals, so these two lines read a little oddly.
* "Our doubts are traitors" (Measure for Measure) is often given to Isabella; in the play it is
  Lucio's, and it is about courage, not temptation, so it stayed out.
* **Jekyll and Hyde** and **Hamlet** were read only for lines said in earnest: Jekyll's
  lines are from his own closing confession, and Hamlet's are his plea to his mother, not irony.

### Removed after review (8 Dec 2026)

Nine of the new lines were taken out again: they shame the reader, need the story around them, or read oddly alone. Golden Sayings Fragment XI; Imitation I, XIX ("Grant that this day…") and I, XXII; Confessions X ("continency"); both Gita lines (and so the book); two of the three Jekyll lines; James on "the bottle". 49 new lines stay, 176 in all from 36 books.
