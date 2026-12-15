# The meaning judge: how the text model is made

The apps ship one small model file, `extension/intent/intent.bin`. It reads a passage
and answers lure (the text is adult content or invites to it), about (it talks about
the subject: recovery, rulings, health, news) or neutral. The code that runs it is
`extension/lib/intent.js` and, on Android, `core/IntentModel.java` and
`core/IntentScreen.java`. This folder is the recipe that produces the file.

Nothing here runs in the apps or in the test suites. The training text is not in the
repository and must not be added to it: half of it is adult text.

## What the model is

A table lookup and one small matrix product, so it needs no ML runtime and runs the
same in JavaScript and Java:

- every word gets a row when it is one of the 50,000 commonest, plus rows for its
  letter groups of 3 to 5 (hashed), so a misspelt or unseen word still lands near
  its relatives;
- every pair of neighbouring words gets a hashed row, so "quit porn" and "free porn"
  are different evidence;
- the rows are averaged and a 64-unit layer turns the average into the three answers.

Tables are stored as 8-bit numbers. `feat.py` is the reference for how text becomes
rows; `export.py` writes the file and `blocklist/terms/intent_cases.json`, the
numbers both ports are tested against.

## Steps

Work in an empty folder outside the repository, with a `data/` folder in it, and run
the scripts from there (Python 3.11; `torch`, `pandas`, `pyarrow`, `zstandard`,
`transformers`, `sentencepiece`).

1. Fetch the text. The dataset names and files are at the top of `assemble.py`;
   `fetch_forums.py` and `fetch_wiki.py` fetch recovery-forum posts and encyclopedia
   pages. Wikipedia throttles hard, so that one runs slowly on purpose.
2. `assemble.py` cuts everything into passages and writes `data/passages.jsonl`, and
   whole held-out pages to `data/pages_test.json`.
3. `translate.py` makes Arabic copies of English passages from both sides, so Arabic
   has stories and chat lures as well as recovery talk.
4. `train.py 64 out/v5 5` trains. It first trains twice on halves of the data to find
   mislabelled passages (a plain paragraph inside an erotic story, an innocent-looking
   video title) and drops them, then trains the final model. `synth.py` adds written
   examples the public data lacks.
5. `export.py out/v5.pt <repo>/extension/intent/intent.bin <repo>/blocklist/terms/intent_cases.json v5`
   writes the model, its record (`intent.json`, the hash the builds check) and the
   fixture.
6. `pageeval.js` scores whole pages with the production JavaScript; `fetch_live_pages.py`
   fetches real public pages to score.

After step 5 run `extension/test/run.sh`, `extension/eval/run.sh` and
`android/test-core.sh`. The fixture changes with the model, so both ports are checked
against the new numbers.

## Size

The file is 26 MB (`train.py 64 ...`). `NB=150000 NB2=100000 train.py 32 ...` gives a 10 MB
file that scores the same on the large held-out sets (7 Dec 2026) but wrongly blocked one of
30 live pages and one of the written cases; short titles are where it is weaker. Use it only
if a platform cannot hold the larger one.

## What went wrong on the way (so it is not repeated)

- One "erotica" set was mixed with ordinary stories. The model learned that fiction
  is lure. Check what a dataset holds before labelling all of it.
- Adult video titles are often innocent ("Sunday afternoon"). Left labelled as lure,
  they teach that short text is suspicious. The cleaning pass drops them.
- Recovery forums say "porn" constantly and adult titles rarely do, so the model
  learned that the word itself means discussion and read "Watch free porn videos" as
  talk. `synth.site_text` adds what adult sites say about themselves, and
  `synth.about_text` the matching headings that only name the subject.
- With adult titles as the only text in most languages, every ordinary Russian or
  Hindi page read as lure. Ordinary text in 20 languages fixed it. Test other
  languages before shipping any new model.
- A passage is an average and can be steered by pasting recovery words into a
  listing. The decision rule (`decideText`) therefore also looks at lure share and
  at sentences one at a time, and keeps the word scorer's promotion cluster as a
  hard block.

## Known limits

- One short passage with no listed word (a single sexting message, a short audio
  advert) is not blocked unless the judge is very sure: a clean kiss scene scores
  much the same. These are the `challenge` cases in `extension/eval/corpus/intent.json`.
- Stories in languages other than English and Arabic are weak: there was no such
  training text. Listings and site wording in those languages rely on the term list.
- The model is word-based, not a language model. It reads proportion and wording,
  not grammar or irony.
