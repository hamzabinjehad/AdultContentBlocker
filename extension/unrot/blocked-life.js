/**
 * Today's tree on Unrot's closed page. Being closed out is the protection
 * working, not a slip, so the tree stays whole and keeps swaying, and the page
 * says so: "Your oak keeps growing: a closed page never costs a tree." (Only a
 * slip the person reports in the app dries a tree.) After a breath it gives
 * one soft pulse.
 *
 * Loaded by unrot/blocked.page only, so the Hisn build, which shares
 * unrot/blocked.js but not its neighbours, never needs this file's imports.
 * `?at=HH:MM` draws the tree at that time of day, for tests.
 */
import { initLanguage, t } from "../lib/i18n.js";
import { alive, joy, mood, moodFor, isNight } from "./alive.js";
import { clockOverride, forestFor, jarCaption, todayTree } from "./tree.js";
import { showTree } from "./tree-view.js";

const $ = (id) => document.getElementById(id);
const now = clockOverride(location.search, Date.now()) ?? Date.now();

function ask(msg) {
  return new Promise((resolve) => {
    try { chrome.runtime.sendMessage(msg, (res) => { void chrome.runtime.lastError; resolve(res || {}); }); }
    catch { resolve({}); }
  });
}

function draw(day) {
  const tree = todayTree(forestFor(day?.ok ? day : null, now), now);
  showTree(tree, "unrot/tree/");
  $("caption").textContent = jarCaption(tree.kind, tree.stage, tree.dayEndHour);
  const keep = $("keep");
  const strong = document.createElement("b");
  strong.textContent = t("moment.block.keeps", tree.kind);
  keep.replaceChildren(`${t("moment.block.turned")} `, strong, `: ${t("moment.block.neverCosts")}`);
  keep.hidden = false;
  mood(moodFor({ focus: !!day?.focus, night: isNight(new Date(now)) }));
}

alive();
await initLanguage(null).catch(() => {});
draw(null);
ask({ type: "unrotDay" }).then(draw);
document.addEventListener("unrot-breathed", () => joy());
