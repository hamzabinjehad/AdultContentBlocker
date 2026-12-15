/**
 * The page verdict: the word scorer and the meaning judge together.
 *
 * The judge (lib/intent.js) tells text that invites to adult content from text that only
 * talks about it. Its model file ships in the package, is read once per worker life and
 * never leaves the device, like the vocabulary beside it.
 */

import { scorePage } from "../lib/score.js";
import { loadIntent, judgePage, decideText } from "../lib/intent.js";
import { normalize } from "../lib/normalize.js";

/** `null` once a load has failed, so a broken file costs one attempt and the word verdict
 *  stands alone, as it did before the judge existed. */
let intentModel;

export async function getIntentModel() {
  if (intentModel === undefined) {
    intentModel = (async () => {
      try {
        const res = await fetch(chrome.runtime.getURL("intent/intent.bin"));
        if (!res.ok) return null;
        return loadIntent(new Uint8Array(await res.arrayBuffer()));
      } catch { return null; }
    })();
  }
  return intentModel;
}

/** Words and meaning for one page or feed item. See decideText for the rule.
 *  @returns {{block:boolean, hits:Map}} the verdict, and the matched terms for the block page */
export async function judgeText(zones, index, sensitivity, ownWords) {
  const words = scorePage(zones, index, sensitivity);
  const model = await getIntentModel();
  const verdict = decideText(words, model ? judgePage(model, zones) : null, ownWords.map(normalize));
  return { block: verdict.block, hits: words.hits };
}
