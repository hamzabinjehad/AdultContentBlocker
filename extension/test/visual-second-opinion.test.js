// Marqo's second opinion on pictures N017 finds borderline (visual/decisions.js). It may only add covers.
let checks = 0;
const check = (ok, label) => { checks++; if (!ok) throw new Error(label); };
const { n017Decision, needsSecondOpinion, withSecondOpinion, MARQO_SECOND_OPINION } = await import('../visual/decisions.js');

check(MARQO_SECOND_OPINION.floor === 0.3 && MARQO_SECOND_OPINION.nsfw === 0.5, 'asked from 0.3, covers at 0.5');
check(!needsSecondOpinion(n017Decision(0.1)) && !needsSecondOpinion(n017Decision(0.29)), 'a clearly safe picture is not asked');
check(needsSecondOpinion(n017Decision(0.3)) && needsSecondOpinion(n017Decision(0.8)), 'the borderline band is asked');
check(!needsSecondOpinion(n017Decision(0.9)), 'a picture N017 covers is not asked');
check(needsSecondOpinion(n017Decision(0.4, true)) && !needsSecondOpinion(n017Decision(0.6, true)), 'on a strict site the band ends at the strict bar');
check(!needsSecondOpinion(null) && !needsSecondOpinion({ model: 'nsfwjs', block: false, scores: { unsafe: 0.5 } }), 'only N017 verdicts');

const near = n017Decision(0.6);
const covered = withSecondOpinion(near, 0.7);
check(covered.block && covered.secondOpinion === 'marqo' && covered.scores.marqo === 0.7 && covered.scores.unsafe === 0.6, 'Marqo at 0.7 covers, both scores kept');
check(withSecondOpinion(near, 0.5).block, 'the bar itself covers');
const kept = withSecondOpinion(near, 0.2);
check(!kept.block && kept.scores.marqo === 0.2 && !kept.secondOpinion, 'a low second opinion leaves the picture shown');
check(withSecondOpinion(near, NaN) === near && withSecondOpinion(near, 1.5) === near && withSecondOpinion(near, -1) === near, 'a broken score changes nothing');
check(!near.scores.marqo, 'the first verdict is not changed in place');

// The numbers in the Android copy must match.
// Runs under JavaScriptCore (run.sh), whose shell reads files with read().
const java = read('../../android/app/src/main/java/app/hisn/android/TfliteClassifier.java');
check(/MARQO_FLOOR = 0\.3f, MARQO_NSFW = 0\.5f/.test(java), 'Android uses the same floor and bar');
print(`  ${checks}/${checks} visual second opinion checks passed`);
