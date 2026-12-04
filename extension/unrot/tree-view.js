/**
 * Today's tree on a page: the painted jar in layers, the day line under it,
 * and the ring of adult switches. Shared by the popup, Today (day.html) and
 * the closed page (through unrot/blocked-life.js; never from unrot/blocked.js,
 * which the Hisn build keeps without its imports).
 *
 * The jar is the apps' own: the empty glass painting, today's tree standing in
 * it, the dome over it in screen light (`TreeJarPicture` on the iPhone). Its
 * markup sits in each page (`.tree-jar` with `.tj-glass`, `.tj-tree`,
 * `.tj-dome`); this file only says which tree stands in it.
 */
import { dayLineMarks } from "./tree.js";
import { arcPath, ringArcs } from "./protect.js";
import { plant } from "./alive.js";

const NS = "http://www.w3.org/2000/svg";

/** Stand today's tree in every jar on the page. `base` is where the paintings are ("tree/" or "unrot/tree/"). */
export function showTree(tree, base = "tree/") {
  plant(`${base}${tree.art}.webp`, tree.scale);
  for (const jar of document.querySelectorAll(".tree-jar")) jar.dataset.stage = String(tree.stage);
}

/** The day line: dots at 9 am, 1 pm, 6 pm and the day's end, a gold line to now, a bright mark for now. */
export function drawDayLine(el, part, dayEndHour = 0) {
  const frac = Math.max(0, Math.min(1, Number(part) || 0));
  const pct = (n) => `${(n * 100).toFixed(2)}%`;
  const parts = [mk("i", "bar"), mk("i", "fill", { width: pct(frac) })];
  const marks = dayLineMarks(dayEndHour);
  marks.forEach((mark, i) => {
    parts.push(mk("i", frac >= mark.at ? "dot done" : "dot", { left: pct(mark.at) }));
    const label = mk("span", i === marks.length - 1 ? "end" : "", { left: pct(mark.at) });
    label.textContent = mark.text;
    if (frac >= mark.at) label.classList.add("past");
    parts.push(label);
  });
  parts.push(mk("i", "now", { left: pct(frac) }));
  el.replaceChildren(...parts);
  el.setAttribute("role", "img");
  el.setAttribute("aria-label", `The day so far: ${Math.round(frac * 100)}% of the way to its end`);
}

function mk(tag, cls, style = {}) {
  const node = document.createElement(tag);
  if (cls) node.className = cls;
  Object.assign(node.style, style);
  return node;
}

/**
 * The ring of switches as SVG: one arc per switch, the closed ones lit in the
 * tone's colour. `size` is the drawn width; `stroke` the line.
 */
export function ringSvg(switches, tone, { size = 22, stroke = 3, gap = 14 } = {}) {
  const svg = document.createElementNS(NS, "svg");
  const c = size / 2, r = c - stroke / 2 - 0.5;
  svg.setAttribute("viewBox", `0 0 ${size} ${size}`);
  svg.setAttribute("width", String(size));
  svg.setAttribute("height", String(size));
  svg.setAttribute("aria-hidden", "true");
  svg.classList.add("u-switch-ring", tone || "wait");
  for (const arc of ringArcs(switches, switches.length > 1 ? gap : 0)) {
    const path = document.createElementNS(NS, "path");
    path.setAttribute("d", arc.to - arc.from >= 359 ? `M ${c} ${c - r} A ${r} ${r} 0 1 1 ${c - 0.01} ${c - r}` : arcPath(c, r, arc.from, arc.to));
    path.setAttribute("fill", "none");
    path.setAttribute("stroke-width", String(stroke));
    path.setAttribute("stroke-linecap", "round");
    path.setAttribute("class", arc.lit ? "lit" : "unlit");
    svg.append(path);
  }
  return svg;
}

/** "Sunday 29 November". */
export function longDate(ms) {
  try {
    return new Intl.DateTimeFormat("en-GB", { weekday: "long", day: "numeric", month: "long" }).format(new Date(ms)).replace(",", "");
  } catch { return new Date(ms).toDateString(); }
}
