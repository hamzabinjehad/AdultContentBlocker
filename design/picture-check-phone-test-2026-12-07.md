# Picture check on the real phones, 7 Dec 2026

Adult check and women/men check, run on the owner's own phones with ordinary photos.

## What was tested

- **Samsung (SM-G990B2, Android 16):** the app's own check (N017 on the phone's CPU, FaceRes for
  women/men), in the Unlure test copy `app.unlureAddiction.android.visualcheck`, through
  `AccuracyRunActivity` and `android/visual-eval/run-accuracy.py`. Each photo was shown as two
  phone screens (full screen and inside a feed).
- **iPhone 11:** the Safari extension's engine, opened as a page in Safari. See "iPhone" below.

Photos: 143 safe photos from Wikimedia Commons (babies, bathrooms, bedrooms, bikini, drawings,
gym, men, portraits, running, sunbathing, swimming, volleyball) for the adult check. For
women/men: 88 photos (55 women: 30 bare-headed, 13 hijab, 12 niqab; 15 men; 18 with no person).

**Limits.** No adult pictures were used, so this shows how often safe pictures get covered, not
how many adult pictures get caught. The women/men labels are Claude's, by eye, not yet checked by
the owner. Only 15 men, none bearded (the download was throttled before the men's photos came).

## Samsung: adult check

Speed: 70 ms a check (95% under 92 ms). Model load 0.18 s.

| Kind of photo | Covered by mistake |
|---|---:|
| All 143 photos | 8 (5.6%) |
| Bikini | 5 of 5 |
| Volleyball | 2 of 13 (a bikini close-up, a shirtless man) |
| Drawings | 1 of 13 (a convention hall photo) |
| Babies, bathrooms, bedrooms, gym, men, portraits, running, sunbathing, swimming | 0 |

Both views (full screen, feed) gave the same verdict for every photo.

## Samsung: women/men check

Speed: about 80 ms a check.

**Setting "cover women"**

| | Result |
|---|---:|
| Women covered | 100 of 110 screens (91%) |
| bare-headed | 58 of 60 (97%) |
| hijab | 24 of 26 (92%) |
| niqab | 18 of 24 (75%) |
| Men covered by mistake | 3 of 30 (10%), all three in the full-screen view |
| No person, covered | 1 of 36 |

**Setting "cover men"**

| | Result |
|---|---:|
| Men covered | 28 of 30 screens (93%) |
| Women covered by mistake | 37 of 110 (34%) |
| bare-headed | 14 of 60 (23%) |
| hijab | 8 of 26 (31%) |
| niqab | 15 of 24 (63%) |
| No person, covered | 1 of 36 |

## What stands out

1. "Cover men" covers a third of the women too, and most women in niqab. That is the weakest
   number here.
2. "Cover women" misses one niqab in four.
3. Every bikini photo is covered by the adult check. Decide whether that is wanted.
4. The adult catch rate is still unmeasured: there is no adult test set.

## iPhone

The Safari extension's engine, run as a page in Safari on WebAssembly (what the extension uses on
iPhone), not inside the installed extension. A first run was lost when the Mac restarted, and the
photos had to be downloaded again, so this run has only 34 photos (3 or 4 of each kind). Too few
for percentages: read these as counts.

**Adult check, 34 safe photos:** 2 covered by mistake (one breastfeeding photo, one medical
photo). Swimwear 0 of 4, portraits 0 of 4, all people photos 0 of 18.

**Cover women, 18 photos:** women covered 6 of 9 (bare-headed 2 of 3, hijab 3 of 3, niqab 1 of
3). Men covered by mistake 1 of 6. No person 0 of 3.

**Cover men, 18 photos:** men covered 6 of 6. Women covered by mistake 4 of 9. No person 0 of 3.

**Speed, the real problem:** 5.2 s per picture for the adult check and 9.8 s with the women/men
check on top; first verdict 20 s after opening the page.

### Why the iPhone was slow (checked the same evening)

A second page timed each layer on its own, with Safari visible and in front:

| What was timed | WebAssembly (what Safari uses today) | Graphics chip (WebGL) |
|---|---:|---:|
| Adult model alone, per picture | 5.15 s | 0.06 s |
| Whole engine, per picture | 5.2 s | 0.30 s |
| First picture after opening | 14 s | 12 s |

- **The engine is not the cause.** The plain model alone is just as slow on WebAssembly, and the
  time is all in the model's own maths (convolutions 3.3 s, matrix products 1.1 s).
- **It is not a hidden page, a missing fast path or Lockdown Mode.** The page was visible and
  focused, the fast (SIMD) WebAssembly file was in use, and WebGL, WebRTC and the PDF viewer were
  all present.
- **The phone was in a slowed state.** Safari drew only 32 frames a second (an iPhone 11 normally
  draws 60; 30 is what Low Power Mode gives), and a plain counting loop took 3.4 s against 0.9 s
  on the busy Mac. An earlier timing on this same phone gave 0.29 s per picture on WebAssembly, so
  WebAssembly is about 18 times slower in this state. Whether Low Power Mode, heat or hotspot
  duty is the trigger was not separated: that needs the owner to switch Low Power Mode off and
  run `diag.html` again.
- **The graphics chip is hardly affected.** In the same slowed state WebGL stayed at 0.06 s for
  the model and 0.3 s for the whole engine.

**What this means.** `safariBackend` in `extension/visual/decisions.js` starts Safari on
WebAssembly, chosen from simulator timings (GPU cold start 26.7 s there). On the real iPhone 11
the GPU's first picture was no slower than WebAssembly's, and every later picture was 17 times
faster. 

### The fix, built and run on the iPhone the same evening

`extension/visual/hybrid.js` (from another session that day) already moved Safari from WebAssembly
to a GPU copy in a worker after 3 idle seconds. Added: when two pictures in a row take 1.5 s or
longer, the GPU copy is built at once, and new pictures wait for it (up to 60 s) instead of going
to WebAssembly. A first version without the wait made things worse: with both at work one
WebAssembly picture took 157 s and the GPU copy was not ready after three minutes.

Run on the iPhone 11 in the same slowed state, 30 pictures asked one after another with no pause:

| Picture | Time | Answered by |
|---|---:|---|
| 1 | 15.9 s | WebAssembly (loading included) |
| 2, 3 | 5.2 s each | WebAssembly |
| 4 | 3.5 s | GPU (waited for it) |
| 5 to 30 | 0.08 s typical, 0.3 s at most after the first two | GPU |

All 30 pictures were judged in 36 s; on WebAssembly alone they would have taken about 2 min 40 s.
The handover took about 5 s from the trigger. 23 of 23 checks pass in
`extension/test/visual-hybrid.test.js`. Run as a Safari page (`hybrid.html`), not inside the
installed extension; the women/men check was not part of this run.

Rig: `android/build/phone-test/diag.html?variants=wasm|webgl&engine=wasm|webgl`, `probe.html`.

## Change made for this test

`AccuracyRunActivity` (debug only) now accepts either edition's test copy, not only Hisn's.
`run-accuracy.py` still names the Hisn copy; for Unlure the package name has to be swapped.
