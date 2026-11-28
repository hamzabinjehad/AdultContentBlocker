// Working prototype of the two designed tabs. Uses today() and progress() from core.js.
const phone = document.getElementById("phone");
let S;
const fresh = () => ({ day: S ? S.day : "12", tab: "today", range: "Week", pick: null, watered: false });
S = fresh();

function render(keepScroll) {
  const y = keepScroll ? (phone.querySelector(".screen") || {}).scrollTop : 0;
  phone.className = "phone " + S.tab;
  phone.innerHTML = (S.tab === "today" ? today : progress)(S.day, S);
  const sc = phone.querySelector(".screen");
  if (keepScroll) sc.scrollTop = y; else sc.classList.add("swap");
}
function toast(t) { phone.querySelector(".toast")?.remove(); phone.insertAdjacentHTML("beforeend", `<div class="toast">${t}</div>`); }
function layer(html) { phone.insertAdjacentHTML("beforeend", html); }
function closeLayer() { phone.querySelector(".layer")?.remove(); clearInterval(breathT); }
let breathT;

function breathe(title) {
  layer(`<div class="layer breath"><div class="flower"><i></i><i></i><i></i><i></i></div>
    <div><h2 id="bw">Breathe in</h2><p>${title}</p></div>
    <button class="gold" data-act="passed">It passed</button><button class="textlink" data-act="close">Not yet, stay with me</button></div>`);
  let inn = true;
  breathT = setInterval(() => { inn = !inn; const e = document.getElementById("bw"); if (e) e.textContent = inn ? "Breathe in" : "Let it go"; }, 4000);
}
const acts = {
  water() {
    layer('<div class="plus">+52 m</div>');
    phone.querySelector(".jar").classList.add("lift");
    setTimeout(() => { S.watered = true; render(true); toast("Your sapling grew"); }, 1500);
  },
  breathe: () => breathe("One minute. The urge passes on its own."),
  help: () => breathe("Stay here. Nothing opens while you breathe."),
  passed() { closeLayer(); toast("Well done. That one is behind you."); },
  close(e) { if (e.target.closest(".breath")) toast("Take the time you need"); else closeLayer(); },
  hard: () => layer(`<div class="layer scrim" data-act="close"><div class="sheet"><h2>It happens. Nothing resets.</h2><p>Your count and your wood stay. Writing one line about what led here makes the next time easier.</p><button class="gold" data-act="noted">Write one line</button><button class="quiet" data-act="close">Not now</button></div></div>`),
  noted() { closeLayer(); toast("Saved privately in Notes"); },
  focus: () => toast("Focus opens here"), notes: () => toast("Notes open here"), more: () => toast("More tools open here"),
  quiet: () => toast("Opens Rules, quiet hours"), setup: () => toast("Opens Shield, next pane")
};

phone.addEventListener("click", e => {
  const a = e.target.closest("[data-act]");
  if (a && a.dataset.act) { e.stopPropagation(); if (a.dataset.act === "close" && e.target.closest(".sheet") && !e.target.closest("button")) return; acts[a.dataset.act]?.(e); return; }
  const t = e.target.closest("[data-tab]");
  if (t) { const k = t.dataset.tab; if (k === "today" || k === "progress") { S.tab = k; S.pick = null; render(); } else toast(t.textContent + " is not in this prototype"); return; }
  const r = e.target.closest("[data-range]"); if (r) { S.range = r.dataset.range; S.pick = null; render(true); return; }
  const d = e.target.closest("[data-day]"); if (d) { S.pick = +d.dataset.day; render(true); }
});
document.getElementById("day").addEventListener("click", e => {
  const b = e.target.closest("button"); if (!b) return;
  S.day = b.dataset.v; S.pick = null; S.watered = false; S.range = "Week";
  document.querySelectorAll("#day button").forEach(x => x.classList.toggle("on", x === b)); render();
});
document.getElementById("reset").addEventListener("click", () => { S = fresh(); closeLayer(); render(); });
render();
