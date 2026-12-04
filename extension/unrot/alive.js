/**
 * The plant under the glass, alive all the time.
 *
 * Every jar on Unrot's pages (an element with class `u-live` around the
 * painted jar) gets the same small life, and none of it is decoration over a
 * lie: what the plant does follows what is true.
 *
 *  - Its leaves sway, always, a little. The painting itself moves: an SVG
 *    displacement filter over the plant's patch of the picture, never a second
 *    drawing on top (the painted jar is the owner's chosen art).
 *  - Dust rises in the lamp light, and the jar leans a little towards a mouse.
 *  - It has moods, set from real state: `focus` (a Focus is on: a steadier,
 *    brighter gold), `hurt` (an adult layer needs repair: the cracked jar,
 *    still, amber), `night` (22:00 to 06:00: dimmer, slower, resting). With no
 *    mood it is simply awake.
 *  - `joy()` is one soft pulse of light and a small lift, for something the
 *    person just did: a rule added, a part of a site hidden, a Focus started,
 *    a breath finished.
 *
 * With "reduce motion" on, everything here is still; the moods remain as
 * light and colour only.
 *
 * Today's tree (a `.tree-jar`: the empty glass, the tree, the dome, as the
 * apps layer them) sways as one painting on its own: the tree leans with the
 * wind from its foot (`.tj-tree.sway`, a CSS animation), never the glass.
 * `plant()` stands a tree in it. A seed under soil holds still.
 */

const still = () => globalThis.matchMedia?.("(prefers-reduced-motion: reduce)").matches === true;
const NS = "http://www.w3.org/2000/svg";

/** The sway filter, once per document. The plant sits in the middle of the painting, inside the dome. */
function swayFilter() {
  if (document.getElementById("u-sway")) return;
  const svg = document.createElementNS(NS, "svg");
  svg.setAttribute("width", "0");
  svg.setAttribute("height", "0");
  svg.setAttribute("aria-hidden", "true");
  svg.style.position = "absolute";
  // One patch for the sapling, a larger one for the tree's crown; the glass itself is never moved.
  const filter = (id, box) => `<filter id="${id}" x="0" y="0" width="1" height="1" color-interpolation-filters="sRGB">
    <feTurbulence type="fractalNoise" baseFrequency="0.012 0.03" numOctaves="1" seed="4" result="wind">
      <animate attributeName="baseFrequency" dur="13s" values="0.012 0.03;0.021 0.046;0.015 0.026;0.012 0.03" repeatCount="indefinite"/>
    </feTurbulence>
    <feDisplacementMap in="SourceGraphic" in2="wind" scale="5" xChannelSelector="R" yChannelSelector="G" ${box} result="leaves"/>
    <feMerge><feMergeNode in="SourceGraphic"/><feMergeNode in="leaves"/></feMerge>
  </filter>`;
  svg.innerHTML = filter("u-sway", 'x="36%" y="36%" width="28%" height="31%"')
    + filter("u-sway-tree", 'x="32%" y="28%" width="36%" height="38%"');
  document.body.append(svg);
}

const MOTES = [[24, 62, 0], [74, 55, 1.6], [18, 40, 3.1], [80, 34, 4.4], [50, 22, 5.8], [66, 70, 6.9]];
const boxes = new Set();
let pointer = false;

/** Night is the person's own clock: ten in the evening to six in the morning. */
export function isNight(date = new Date()) {
  const hour = date.getHours();
  return hour >= 22 || hour < 6;
}

/** The mood the plant shows: a real state first, then the hour. */
export function moodFor({ hurt = false, focus = false, night = false } = {}) {
  return hurt ? "hurt" : focus ? "focus" : night ? "night" : "";
}

function dress(box) {
  if (boxes.has(box)) return;
  boxes.add(box);
  const jar = box.querySelector(".u-jar");
  if (jar && !still()) { swayFilter(); fit(jar, jar.getAttribute("src") ?? ""); }
  const tree = box.querySelector(".tj-tree");
  if (tree) fitTree(tree, box);
  for (const [left, top, delay] of MOTES) {
    const mote = document.createElement("i");
    mote.className = "mote";
    mote.style.left = `${left}%`;
    mote.style.top = `${top}%`;
    mote.style.animationDelay = `${delay}s`;
    box.append(mote);
  }
  if (!box.dataset.mood && isNight()) box.dataset.mood = "night";
}

/** Which patch of the painting sways: the sapling's, the tree's crown, or nothing for a seed. */
function fit(jar, file) {
  const seed = /seed/.test(file);
  jar.classList.toggle("sway", !seed && !still());
  jar.classList.toggle("tree", /tree/.test(file));
}

/** Today's tree sways unless it is a seed, the page asks for stillness, or the jar is hurt. */
function fitTree(tree, box) {
  const seed = /tree_soil/.test(tree.getAttribute("src") ?? "");
  tree.classList.toggle("sway", !seed && !still() && box.dataset.mood !== "hurt");
}

/** The jar leans a few degrees towards a mouse. Touch screens have no hover, so they keep still. */
function follow() {
  if (pointer || still() || !globalThis.matchMedia?.("(hover: hover) and (pointer: fine)").matches) return;
  pointer = true;
  document.addEventListener("pointermove", (event) => {
    for (const box of boxes) {
      const rect = box.getBoundingClientRect();
      if (!rect.width) continue;
      const x = Math.max(-1, Math.min(1, (event.clientX - (rect.left + rect.width / 2)) / innerWidth * 2));
      const y = Math.max(-1, Math.min(1, (event.clientY - (rect.top + rect.height / 2)) / innerHeight * 2));
      box.style.transform = `perspective(700px) rotateY(${(x * 5).toFixed(2)}deg) rotateX(${(-y * 4).toFixed(2)}deg)`;
    }
  }, { passive: true });
}

/** Wake every jar on the page. Safe to call again after the page adds one. */
export function alive(root = document) {
  for (const box of root.querySelectorAll(".u-live")) dress(box);
  follow();
}

/** Set the mood of every jar: "focus", "hurt", "night" or "" (awake). */
export function mood(name) {
  const next = name || (isNight() ? "night" : "");
  for (const box of boxes) {
    if (next) box.dataset.mood = next; else delete box.dataset.mood;
    // A cracked jar holds still: nothing sways behind broken glass.
    const jar = box.querySelector(".u-jar");
    if (jar) { if (next === "hurt") jar.classList.remove("sway"); else fit(jar, jar.getAttribute("src") ?? ""); }
    const tree = box.querySelector(".tj-tree");
    if (tree) fitTree(tree, box);
  }
}

/**
 * Stand a tree in every tree jar: its painting and its width in the jar (a
 * share, 0 to 1). A new stage fades in, it does not jump.
 */
export function plant(src, scale) {
  for (const box of boxes) {
    const tree = box.querySelector(".tj-tree");
    if (!tree) continue;
    if (Number.isFinite(scale)) tree.style.setProperty("--s", String(scale));
    if (tree.getAttribute("src") === src) { fitTree(tree, box); continue; }
    if (still() || !tree.getAttribute("src")) { tree.src = src; fitTree(tree, box); continue; }
    tree.style.opacity = "0";
    setTimeout(() => { tree.src = src; tree.style.opacity = ""; fitTree(tree, box); }, 260);
  }
}

/** One soft pulse, for something the person just did. */
export function joy() {
  if (still()) return;
  for (const box of boxes) {
    box.classList.remove("joy");
    void box.offsetWidth;                       // restart the animation if it is still running
    box.classList.add("joy");
    setTimeout(() => box.classList.remove("joy"), 1300);
  }
}

/** Change the painting (seed, sapling, tree, cracked, gold) with a short fade, not a jump. */
export function show(file) {
  for (const box of boxes) {
    const jar = box.querySelector(".u-jar");
    if (!jar || jar.getAttribute("src")?.endsWith(file)) continue;
    const base = jar.getAttribute("src").replace(/[^/]*$/, "");
    const hurt = box.dataset.mood === "hurt";
    if (still()) { jar.src = base + file; continue; }
    jar.style.opacity = "0";
    setTimeout(() => { jar.src = base + file; jar.style.opacity = ""; if (!hurt) fit(jar, file); }, 260);
  }
}
