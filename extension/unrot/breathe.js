/**
 * Breathe, in the browser: Unrot's own flower, three slow breaths, in for four
 * seconds and out for six. Used when there is no Mac app to breathe with (the
 * popup's Breathe opens this page then). "It passed" is there from the start:
 * leaving must always be the easiest thing on the page.
 */
import { flower } from "./blocked.js";
import { BREATH } from "../lib/pause.js";

const $ = (id) => document.getElementById(id);
const bloom = flower($("flower"));
const RING = 358.1;
let running = false;

function run() {
  if (running) return;
  running = true;
  $("start").hidden = true;
  for (const dot of $("dots").children) dot.classList.remove("done");
  const total = BREATH.cycles * (BREATH.inMs + BREATH.outMs);
  const began = Date.now();
  const tick = setInterval(() => { $("fill").style.strokeDashoffset = String(RING * (1 - Math.min(1, (Date.now() - began) / total))); }, 300);
  let cycle = 0;
  const phase = (inhale) => {
    bloom.to(inhale ? 1 : 0, inhale ? BREATH.inMs : BREATH.outMs);
    $("word").textContent = inhale ? "Breathe in" : "Breathe out slowly";
    $("hint").textContent = `Breath ${cycle + 1} of ${BREATH.cycles}`;
    $("count").textContent = String(cycle + 1);
    setTimeout(() => {
      if (inhale) return phase(false);
      $("dots").children[cycle]?.classList.add("done");
      if (++cycle < BREATH.cycles) return phase(true);
      clearInterval(tick);
      $("fill").style.strokeDashoffset = "0";
      bloom.to(0.55, 1200);
      $("word").textContent = "Well done.";
      $("hint").textContent = "The pull is weaker than it was a minute ago.";
      $("count").textContent = "";
      $("start").textContent = "Again";
      $("start").hidden = false;
      running = false;
    }, inhale ? BREATH.inMs : BREATH.outMs);
  };
  phase(true);
}

$("start").addEventListener("click", run);
$("close").addEventListener("click", () => {
  window.close();
  // A tab the browser will not let a page close goes to Your day instead.
  setTimeout(() => { location.href = "day.html"; }, 300);
});
if (new URLSearchParams(location.search).has("go")) run();
