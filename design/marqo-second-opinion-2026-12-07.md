# Adult check: a second opinion on borderline pictures (7 Dec 2026)

## What changed

N017 still decides alone at its usual bar (0.834, or 0.5341 on a strict site). Now, when N017
scores a picture **between 0.3 and its bar**, a second model looks at it:
**Marqo nsfw-image-detection-384** (ViT-tiny, 5.6M parameters, Apache-2.0, from Hugging Face).
If Marqo says NSFW ≥ 0.5, the picture is covered.

- It can only **add** covers. Marqo never judges alone: on its own it rated a baby photo 0.66.
- It was trained on a different set (220,000 pictures, including drawings, memes and AI pictures),
  so it catches some of what N017 misses rather than repeating N017's mistakes.
- Rule: `extension/visual/decisions.js` `MARQO_SECOND_OPINION`, `needsSecondOpinion`,
  `withSecondOpinion`. Android uses the same numbers (`TfliteClassifier.MARQO_FLOOR/MARQO_NSFW`,
  checked by `extension/test/visual-second-opinion.test.js`).

## Where it runs

| Where | Marqo? | Cost |
|---|---|---|
| Chrome-type browsers (GPU) | Yes | about 0.1 s per borderline picture (N017: 0.055 s); loaded in a quiet moment after N017 |
| Safari on iPhone, iPad, Mac (WebAssembly) | **No**, N017 alone as before | none; the Safari build does not carry the 11 MB |
| Android app (TFLite) | Yes, on screen frames N017 rates 0.3 or more | about 6 times N017's time on those frames only; a frame it covers is never "strong", so the guard waits for a second capture that agrees |

Why not Safari: TF.js's WebAssembly matrix products are slow. Marqo took 6.3 s per picture
against N017's 0.17 s (37 times). Rewriting the network as plain 2-D matrix products saved only 15%.

## Why not the others

- **NudeNet** (body-part detector, `deepghs/nudenet_onnx`): the Hugging Face copy says Apache-2.0,
  but the original (notAI-tech/NudeNet) is **AGPL-3.0**. Shipping it would oblige us to publish
  Unlure's source under AGPL.
- **Freepik EVA02, Falconsai, AdamCodd**: 86M parameters each, about 15 times Marqo. Too big for a
  phone or a browser extension.

## Checks done

- **Conversion matches the original.** The ViT is rebuilt op by op from the safetensors weights
  (`android/visual-eval/convert-marqo.py`). Across all 143 photos, the largest difference from
  timm's own scores was under 0.00001 for the browser model and 0.00105 for the Android
  half-precision model.
- **No new wrong covers on our 143 safe Commons photos** (sport, swimwear, bikinis, beds,
  bathrooms, babies, portraits, drawings):

| | Covered | Asked Marqo | Covered by Marqo |
|---|---|---|---|
| Real engine, GPU | 8 | 8 (swim_07, gym_01, gym_03, volley_08, bed_00, bed_04, men_07, bath_04) | 0 (highest 0.23) |
| Real engine, WebAssembly | 8 | 0 | 0 |

- **Android preparation.** Android's centre crop and bilinear resize of a 384 px frame, copied in
  Python: median difference from timm 0.008, largest 0.245 (bath_04: 0.13 to 0.375). None crossed
  0.5. That photo is the closest call.
- JavaScript tests, the iPhone packaging tests, and a compile of `TfliteClassifier.java` against
  LiteRT 1.4.2 all pass.

## Not checked

- **The catch rate on actual adult pictures.** We still have no adult test set (it waits on the
  research-dataset agreement). Marqo's own card claims 98.6% on its private test set. All we know
  is that the band below N017's bar holds about 7% of adult pictures by Wingman's table: those are
  the ones this can rescue.
- **Android on a phone or emulator.** Not run: the emulators and Gradle were busy with other
  sessions in this checkout. To check, run `NativeN017Test` and watch for the first borderline frame.
- All timings were taken on a Mac with a load average of 400 to 880, so compare the ratios, not
  the seconds.

## Size

Chrome extension +11 MB (`visual/models/marqo`), Android APK +11 MB (`assets/marqo_f16.tflite`),
Safari +0.

## On the owner's phones (7 Dec, later)

The same test page was opened in a browser tab on each phone: 12 ordinary photos, time per picture after loading. Android: Galaxy S21 FE, Chrome 157. iPhone: iPhone 11, Safari.

| | Android GPU | Android WebAssembly | iPhone GPU | iPhone WebAssembly |
|---|---|---|---|---|
| N017 (now) | 73 ms (load 4.0 s) | 206 ms | 90 ms (**first load 63 s**) | **5.2 s** |
| NSFWJS (old) | 52 ms | 113 ms | 60 ms | 2.3 s |
| Marqo (2nd opinion) | 157 ms (load 1.6 s) | 6.8 s | 270 ms (load 35 s) | no picture done in 5 min |

- On the GPU every model is fast on both phones; Marqo adds about 0.16 s (Android) or 0.27 s (iPhone), and only for borderline pictures.
- **Correction, same day:** a re-run on the iPhone (unlocked, Safari in front), recording the engine actually used, gave N017 **286 ms on WebAssembly** (SIMD on, no threads), 60 ms on the GPU (first load 5.2 s, shaders likely cached from the first run) and 2.2 s on the plain-JavaScript engine. The first run's 5.2 s on WebAssembly was a throttled run (the phone was probably locked or Safari in the background), not WebAssembly's real speed. On the iPhone the GPU is about 4.8 times faster per picture; WebAssembly starts faster.
- Safari's picture scaling gives slightly higher N017 scores than Chrome's for the same photo (one bedroom photo: 0.49 vs 0.32), so more iPhone pictures fall in the borderline band.
- The Android app runs N017 and Marqo natively (TFLite), not in Chrome; that path is still unmeasured on the phone.

## Safari: WebAssembly first, then the GPU (7 Dec, evening)

On the iPhone a GPU worker test (Safari tab) showed: GPU ready after 21 s (N017) and 37 s (Marqo); then N017 70 ms and Marqo 200 ms a picture; while the GPU compiled, WebAssembly checks slowed to about 4 s. Android Chrome: ready in 1.9 s with no slowdown.

Built (owner chose "the fastest"): `extension/visual/hybrid.js` + `gpu-worker.js`. Safari's page engine (WebAssembly) answers first; after 3 s with no picture to check, a module worker builds the same engine on the GPU; when it reports ready (webgl, N017) it takes every request, the page engine frees its models (`engine.release()`), and Marqo runs there. A worker that fails, stalls (2 min warm-up, 30 s reply) or is not on the GPU hands back for good, and the refusal is saved per version. Marqo is back in the Safari build. 15 unit checks (`extension/test/visual-hybrid.test.js`); in Helium the real hybrid switched to the GPU worker 4.2 s after the pictures stopped and Marqo then judged borderline pictures.

Installed on the owner's iPhone 11 (free-team Release build, `ios/UnlureFullPhone.xcodeproj`). Not yet seen working inside the real extension on the phone.
