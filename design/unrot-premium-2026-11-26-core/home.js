// Home prototype, pass 6. Uses ic(), glass(), tabs() and status from core.js.
const phone = document.getElementById("phone");
const NEW = {
  d12: ["<b>Scroll:</b> the jar stays behind and the page slides over it.", "<b>Tap the jar:</b> its seven stages open.", "<b>Water the plant:</b> drops fall and the line moves.", "<b>The minute rolls</b> when it changes (every few seconds here).", "<b>The leaves move</b> and light crosses the glass.", "<b>Dewdrops:</b> one for each pause today. Breathe, and a new one appears.", "<b>Opening:</b> pick a moment again to see the lamp come on."],
  d2: ["<b>Setup comes first</b> and is the only thing asking for a tap.", "<b>Today's three</b> are three rings, not a list.", "No zeros anywhere."],
  night: ["<b>Quiet hours:</b> the lamp turns to moonlight and the page says when it ends.", "Help now stays gold."],
  cracked: ["<b>An adult site was stopped:</b> the glass cracks and the lamp turns amber.", "The count becomes the time left to seal it.", "<b>Breathe to seal it:</b> the crack is filled with gold and nothing is lost."],
  sealed: ["<b>Sealed with gold.</b> The seam stays as a mark of something overcome."]
};
let S, tick;
const RULES = [["moon", "Quiet hours", "22:00 to 07:00, every night", "quiet"], ["hourglass", "YouTube, 30 minutes a day", "18 m used today", "limit"], ["phone", "Feeds only on Instagram", "Reels and Explore are hidden", "feeds"], ["pause", "Wait before TikTok", "A 10 second breath first", "wait"]];
const IDEAS = [["phone", "Feeds only", "Hide home feeds and Shorts. Search keeps working.", "feeds"], ["pause", "Wait before opening", "A short breath before the apps that pull hardest.", "wait"], ["hourglass", "Daily limit", "Time for an app, then it closes till tomorrow.", "limit"], ["moon", "Quiet hours", "The phone winds down at night. Calls still work.", "quiet"]];
const fresh = m => ({ tab: S ? S.tab : "today", range: "Week", pick: null, mode: m || "d12", panes: m === "d2" ? [true, false, false] : [true, true, true],
  rules: m === "d2" ? [] : RULES.map(r => r[3]), off: {}, watered: false, min: 3, three: [true, false, true], left: 582, dew: m === "d2" ? 1 : 3 });
S = fresh();

const dateRow = (chip) => `<div class="toprow"><span class="date">Thursday 26 November</span>${chip}</div>`;
const chipClosed = '<span class="chip"><i><s></s><s></s><s></s></i>Closed</span>';
const slab = (i, b, s, act = "", cls = "") => `<button class="slab ${cls}" data-act="${act}"><img src="${ic(i)}" alt=""><div><b>${b}</b>${s ? `<small>${s}</small>` : ""}</div>${act ? '<i class="chev"></i>' : ""}</button>`;
const ring = (i, label, done, act) => `<button class="${done ? "done" : ""}" data-act="${act}"><span class="ring" style="--p:${done ? 100 : 0}"><img src="${ic(i)}" alt=""></span>${label}</button>`;

function home() {
  const m = S.mode, d2 = m === "d2", night = m === "night", cracked = m === "cracked", sealed = m === "sealed";
  const art = cracked ? "cracked" : sealed ? "gold" : d2 ? "seed" : "sapling";
  const chip = cracked ? '<span class="chip warn"><i><s></s><s></s><s></s></i>Cracked 21:14</span>'
    : d2 ? '<span class="chip warn"><i><s></s><s class="open"></s><s class="open"></s></i>2 open</span>' : chipClosed;
  const mm = String(S.min).padStart(2, "0");
  const count = cracked
    ? `<div class="n seal">${Math.floor(S.left / 60)}<span>m</span>${String(S.left % 60).padStart(2, "0")}<span>s</span></div><p>left to seal the crack. Your 12 days stay.</p>`
    : `<div class="n">${d2 ? 1 : 12}<span>d</span>13<span>h</span><b class="roll" style="font-weight:300"><i>${mm}</i></b><span>m</span></div><p>${
        night ? "clean. Resting until 07:00" : sealed ? "clean. Sealed with gold at 21:19" : d2 ? "clean, since Wednesday" : "clean, since 14 November"}</p>`;
  const w = d2 ? 6 : S.watered ? 87 : 80;
  const stage = d2 ? "Seed" : "Young plant";
  const next = cracked ? "" : d2 ? "5 m more to Sprout" : `${S.watered ? "1 h 28 m" : "2 h 20 m"} more to Bud`;
  const setup = `<button class="slab" data-act="setup" style="margin-top:12px"><img src="${ic("shield")}" alt=""><div><b>Close the next pane</b><small>Filter websites, about a minute</small><span class="steps"><s class="d"></s><s></s><s></s></span></div><em>Continue</em></button>`;
  const shelf = `<div class="shelf">${[["pause", "Breathe"], ["target", "Focus"], ["notebook", "Notes"], ["apps", "More"]].map(([i, l]) => `<button data-act="${l.toLowerCase()}"><img src="${ic(i)}" alt=""><span>${l}</span></button>`).join("")}</div>`;
  const done = S.three.filter(Boolean).length;
  const three = `<div class="three"><h3>Today's three <small>${done} of 3</small></h3><div class="r">
    ${ring("smile", S.three[0] ? "Checked in" : "Check in", S.three[0], "t0")}${ring("pause", S.three[1] ? "Paused once" : "One pause before a feed", S.three[1], "t1")}${ring("hourglass", d2 ? "Under your before" : "1 h 12 under your before", S.three[2] && !d2, "t2")}</div></div>`;
  const below = cracked
    ? slab("lifebuoy", "Nothing is lost", "A breath within 10 minutes fills the crack with gold.", "help") + slab("notebook", "What led here?", "One private line makes the next time easier.", "hard")
    : (d2 ? "" : night ? slab("moon", "Quiet hours until 07:00", "Feeds are closed. Calls and messages still work.", "quiet")
        : slab("moon", "Quiet hours start at 22:00", "Yesterday you walked away 4 times", "quiet"))
      + (d2 ? slab("drop", "Your first day is being measured", "Tomorrow morning you water the plant with it")
        : slab("drop", S.watered ? "Watered with yesterday's 52 minutes" : "52 minutes given back yesterday", S.watered ? "Come back tomorrow morning" : "Tap to water your plant", S.watered ? "" : "water"))
      + three
      + `<h2 class="sec2">Adult content</h2>` + (d2 ? slab("shield", "Adult sites can open", "Two panes are open. Close them on Shield.", "setup", "warn") : slab("shield", "Adult content is closed", "3 of 3 panes closed", "shield"));
  const helpLabel = cracked ? "Breathe to seal it" : "Help now";
  const big = [[70, 300, 0], [300, 250, 2.5], [120, 420, 5], [270, 400, 7], [60, 190, 3.7], [320, 330, 1.2], [200, 150, 6.1], [150, 260, 8.3]]
    .map(([x, y, d]) => `<i class="mote" style="left:${x}px;top:${y}px;animation-delay:${d}s"></i>`).join("");
  // one dewdrop on the glass for each pause taken today
  const spots = [[40, 33], [59, 29], [35, 47], [63, 44], [47, 24], [56, 53]];
  const dews = cracked ? "" : spots.slice(0, S.dew).map(([x, y], i) => `<i class="dew" style="left:${x}%;top:${y}%;--d:${i * 1.3}s"></i>`).join("");
  const bokeh = [[40, 200, 46, 0], [330, 120, 30, 3], [300, 430, 58, 6], [20, 470, 36, 9]].map(([x, y, r, d]) => `<i class="bokeh" style="left:${x}px;top:${y}px;width:${r}px;height:${r}px;animation-delay:-${d}s"></i>`).join("");
  return `${status}<div class="screen" id="sc">
    <div class="room"><div class="roomlight"></div><div class="halo"></div><div class="cone"></div>
      <div class="ledge"><b class="prog" style="width:${cracked ? 0 : w}%"></b><span class="plaque">${cracked ? "Cracked at 21:14" : night ? "Resting" : stage}</span></div><div class="pool"></div>
      <div class="jarwrap" id="jw" data-act="${cracked ? "help" : "stages"}"><div class="tilt"><img class="refl" src="${glass(art)}" alt=""><img class="jar base" src="${glass(art)}" alt=""><img class="jar leaf ${cracked ? "still" : ""}" src="${glass(art)}" alt=""><i class="glint"></i>${dews}</div></div>${big}
      ${bokeh}${dateRow(chip)}<div class="count top">${count}</div></div>
    <div class="fold">${next ? `<p class="next">${next}</p>` : ""}
    ${d2 ? setup + shelf : cracked ? "" : shelf}</div>
    ${below}
  </div>
  <div class="dock"><button class="gold ${cracked ? "seal" : ""}" data-act="help"><img src="${ic(cracked ? "pause" : "lifebuoy")}" alt="">${helpLabel}</button><button class="textlink" data-act="hard">I had a hard moment</button></div>
  ${tabs("today")}<div class="grain"></div>`;
}

function countUp(el, to, fmt, ms = 1300, delay = 500) {
  if (!el) return; const t0 = performance.now() + delay;
  const step = now => { const k = Math.min(1, Math.max(0, (now - t0) / ms)), e = 1 - Math.pow(1 - k, 3); el.innerHTML = fmt(Math.round(to * e)); if (k < 1) requestAnimationFrame(step); };
  el.innerHTML = fmt(0); requestAnimationFrame(step);
}
const hm = v => `${Math.floor(v / 60)}<span>h</span>${String(v % 60).padStart(2, "0")}<span>m</span>`;

function wood(keep) {
  const d2 = S.mode === "d2";
  phone.innerHTML = progress(d2 ? "2" : "12", S);
  // the owner's mix: the big gauge and the four habit tiles with their numbers
  const cmp = phone.querySelector(".cmp");
  if (cmp && !d2) cmp.outerHTML = `<div class="gauge"><svg viewBox="0 0 240 132"><defs><linearGradient id="gg" x1="0" x2="1"><stop offset="0" stop-color="#9fd07a"/><stop offset="1" stop-color="#f8e8c0"/></linearGradient></defs>
      <path d="M15 120a105 105 0 0 1 210 0" fill="none" stroke="rgba(255,255,255,.09)" stroke-width="13" stroke-linecap="round"/>
      <path class="arc" d="M15 120a105 105 0 0 1 210 0" fill="none" stroke="url(#gg)" stroke-width="13" stroke-linecap="round" stroke-dasharray="330" stroke-dashoffset="${330 * (1 - .41)}"/></svg>
      <b class="pct">41%</b><p>less feed time than before</p>
      <div class="nb"><span>now <b>2 h 28 m</b></span><i><s style="width:59%"></s></i><span>before <b>4 h 10 m</b></span></div></div>`;
  const list = phone.querySelector(".list");
  const tiles = d2
    ? [["moon", "Sleep", "", "Add quiet hours to start counting", 4], ["target", "Focus", "", "Start a session from Today", 4], ["wave", "Calm", "1", "pause this week", 12], ["shield", "Kept out", "0", "this week, private", 4]]
    : [["moon", "Sleep", "5/7", "quiet nights", 71], ["target", "Focus", "2 h 10", "this week", 62], ["wave", "Calm", "14", "pauses this week", 66], ["shield", "Kept out", "3", "this week, private", 100]];
  if (list) list.outerHTML = `<div class="tiles">${tiles.map(([i, t, v, u, p]) => `<div class="tile"><span class="ring" style="--p:${p}"><img src="${ic(i)}" alt=""></span><div><small>${t}</small>${v ? `<b>${v}</b>` : ""}<em>${u}</em></div></div>`).join("")}</div>`;
  const sc = phone.querySelector(".screen"), hill = phone.querySelector(".hill"), trees = [...phone.querySelectorAll(".wood .tr")];
  trees.forEach((t, i) => t.style.setProperty("--i", i));
  sc.id = "sc";
  const par = () => { const t = sc.scrollTop; if (hill) hill.style.transform = `translateY(${t * .32}px) scale(${1 + t / 2600})`; trees.forEach(x => x.style.translate = `0 ${t * .2}px`); };
  sc.addEventListener("scroll", par, { passive: true });
  if (!keep) {
    countUp(phone.querySelector(".wood .big"), d2 ? 38 : 580, d2 ? v => `${v}<span>m</span>` : hm);
    const pct = phone.querySelector(".pct"); if (pct) countUp(pct, 41, v => v + "%", 1400, 300);
  }
  return sc;
}

// ---------- the other three tabs ----------
const head = (t, extra = "") => `<div class="phead"><h1>${t}</h1><span>${extra}<button class="rb" data-act="breathe" aria-label="Breathe"><img src="${ic("wave")}" alt=""></button></span></div>`;
const PANES = [["eye", "See which app is open", "Closes feeds and the apps you chose", "Android needs your OK in Accessibility. Unrot reads the app's name, never what you type."],
  ["magnifier", "Filter websites", "Every browser, on this phone", "A filter that runs on your phone. 229,034 adult sites stay closed."],
  ["book", "Adult words in apps", "Search bars and captions", "Stops adult searches inside apps before the results load."]];
function shield() {
  const n = S.panes.filter(Boolean).length, all = n === 3, nextI = S.panes.indexOf(false);
  const arcs = S.panes.map((on, i) => `<circle class="${on ? "on" : i === nextI ? "next" : "off"}" cx="110" cy="110" r="96" stroke-dasharray="185 418" transform="rotate(${-90 + i * 120 + 4} 110 110)"/>`).join("");
  const rows = PANES.map(([i, t, b, why], k) => {
    const on = S.panes[k], nx = k === nextI;
    return `<div class="pane ${on ? "on" : ""} ${nx ? "next" : ""}"><div class="pr"><img src="${ic(i)}" alt=""><div><b>${t}</b><small>${b}</small></div>${on ? `<button class="sw on" data-act="pane" data-k="${k}" aria-label="Turn off"></button>` : nx ? '<em>Next</em>' : '<i class="chev"></i>'}</div>
      ${nx ? `<p>${why}</p><button class="gold sm" data-act="pane" data-k="${k}">Close this pane</button>` : ""}</div>`;
  }).join("");
  return `<div class="screen" id="sc">${head("Shield")}
    <div class="shero ${all ? "ok" : "open"}"><div class="slight"></div><div class="sring"><svg viewBox="0 0 220 220">${arcs}</svg><img src="${ic("shield")}" alt=""></div>
      <p class="scount">${n} of 3 panes closed</p><h2>${all ? "Adult content is closed" : "Adult sites can open"}</h2>
      <p class="ssub">${all ? "Every pane of your glass is shut. Nothing here needs you today." : n === 2 ? "One pane is still open. Close it and the ring is whole." : "Two panes are still open. Close the next one and the ring fills."}</p></div>
    <div class="plist">${rows}</div>
    <h2 class="sec2">Also helps</h2>
    <div class="list">${[["watch", "Usage access", "Real minutes per app", "on"], ["lock", "Protection lock", "Makes your rules read-only", ""], ["frame", "Picture checks", "Blurs adult pictures. A viewing choice, not a pane.", ""]]
      .map(([i, t, b, on]) => `<button class="slab" data-act="soon"><img src="${ic(i)}" alt=""><div><b>${t}</b><small>${b}</small></div>${on ? '<span class="sw on"></span>' : '<i class="chev"></i>'}</button>`).join("")}</div>
  </div>`;
}
function rules() {
  const night = S.mode === "night", has = k => S.rules.includes(k) && !S.off[k];
  const nowPct = night ? 96.5 : 40.3, nowT = night ? "23:10" : "9:41";
  const bar = `<div class="daycard"><div class="dayrow"><b>Your day</b><span>${has("quiet") ? "Quiet from 22:00" : "No quiet hours yet"}</span></div>
    <div class="daybar ${has("quiet") ? "q" : ""}"><i class="q1"></i><i class="q2"></i>${has("limit") ? '<i class="lim" style="left:54%;width:7%"></i>' : ""}<u style="left:${nowPct}%"><em>${nowT}</em></u></div>
    <div class="dayticks"><span>0</span><span>6</span><span>12</span><span>18</span><span>24</span></div></div>`;
  const mine = RULES.filter(r => S.rules.includes(r[3])).map(([i, t, b, k]) => `<div class="rule"><img src="${ic(i)}" alt=""><div><b>${t}</b><small>${b}</small>${k === "limit" ? '<span class="use"><s style="width:60%"></s></span>' : ""}</div><button class="sw ${S.off[k] ? "" : "on"}" data-act="rule" data-k="${k}" aria-label="${t}"></button></div>`).join("");
  const ideas = IDEAS.filter(x => !S.rules.includes(x[3])).map(([i, t, b, k], n) => `<button class="idea ${n === 0 && S.mode === "d2" ? "rec" : ""}" data-act="add" data-k="${k}"><img src="${ic(i)}" alt="">${n === 0 && S.mode === "d2" ? "<i>For your goal</i>" : ""}<b>${t}</b><small>${b}</small><span>Add</span></button>`).join("");
  return `<div class="screen" id="sc">${head("Rules")}
    ${night && has("quiet") ? `<button class="slab running" data-act="soon"><img src="${ic("moon")}" alt=""><div><b>Quiet hours are on</b><small>Feeds are closed until 07:00</small></div><span class="live"></span></button>` : ""}
    ${bar}
    ${mine ? `<h2 class="sec2">Your rules</h2><div class="rlist">${mine}</div>` : ""}
    ${ideas ? `<h2 class="sec2">${mine ? "Ideas" : "Start with one"}</h2><div class="ideas">${ideas}</div>` : ""}
  </div><div class="dock two"><button class="quiet" data-act="focus"><img src="${ic("target")}" alt="">Focus now</button><button class="gold" data-act="soon">New rule</button></div>`;
}
function you() {
  const d2 = S.mode === "d2";
  const rec = d2 ? [["38 m", "given back"], ["Seed", "your sprout now"]] : [["9 h 40", "given back"], ["12", "trees in your wood"], ["1", "gold seam"], ["Young plant", "your sprout now"]];
  const row = ([i, t, b]) => `<button class="slab" data-act="soon"><img src="${ic(i)}" alt=""><div><b>${t}</b><small>${b}</small></div><i class="chev"></i></button>`;
  return `<div class="screen" id="sc">${head("You")}
    <div class="who"><div class="ava"><img src="${glass(d2 ? "seed" : "sapling")}" alt=""></div><div><h2>Sam</h2><p>${d2 ? "Day 2, since Wednesday" : "Day 12, since 14 November"}</p></div></div>
    <button class="quote" data-act="soon"><small>Your reason</small><p>“I want my evenings back for my kids.”</p></button>
    <div class="recs">${rec.map(([v, l]) => `<div><b>${v}</b><small>${l}</small></div>`).join("")}</div>
    ${row(["leaf", "Share your sprout", "Your plant and your time back. Never anything about adult content."])}
    ${row(["tree", "Unrot Plus", "More rules now, more trees soon"])}
    <h2 class="sec2">Commitment</h2><div class="list">${[["lock", "Protection lock", "Not active. Makes rules read-only"], ["people", "Guardian pairing", "Someone you trust holds the key"]].map(row).join("")}</div>
    <h2 class="sec2">App</h2><div class="list">${[["bell", "Reminders", "A morning line, never a nag"], ["frame", "Appearance", "Night gold"], ["lifebuoy", "Help", "How Unrot works, and what can get past it"]].map(row).join("")}</div>
  </div>`;
}
const PAGES = { shield, rules, you };
const NEWT = {
  shield: ["<b>The ring is the glass.</b> Each arc is one pane; the next open one pulses.", "<b>Close a pane</b> (pick Day 2 first): the arc fills, and when all three are shut the light turns from amber to gold.", "<b>One gold button:</b> the next pane only."],
  rules: ["<b>Your day as one bar,</b> with a live now line.", "<b>Add an idea</b> (pick Day 2 first): it moves into your rules and the bar fills.", "<b>Switches</b> spring, and quiet hours leave the bar when turned off.", "<b>Night:</b> a card shows what is running now."],
  you: ["<b>Only what has grown</b> is listed. Day 2 has no zeros.", "<b>Share and Plus are quiet rows.</b> Nothing on this page shouts."]
};

function render(keep) {
  const y = keep ? (document.getElementById("sc") || {}).scrollTop : 0;
  phone.className = "phone home big " + S.mode + " tab-" + S.tab + (keep ? "" : " enter");
  if (!keep) { clearTimeout(render.t); render.t = setTimeout(() => phone.classList.remove("enter"), 2600); }
  document.getElementById("new").innerHTML = (S.tab === "progress" ? NEWP : NEWT[S.tab] || NEW[S.mode]).map(x => `<li>${x}</li>`).join("");
  document.querySelectorAll("#modes button").forEach(b => b.classList.toggle("on", b.dataset.m === (S.mode === "sealed" ? "cracked" : S.mode)));
  if (S.tab === "progress") { const sc = wood(keep); sc.scrollTop = y || 0; return; }
  if (PAGES[S.tab]) { phone.innerHTML = status + PAGES[S.tab]() + tabs(S.tab) + '<div class="grain"></div>'; document.getElementById("sc").scrollTop = y || 0; return; }
  phone.innerHTML = home();
  const sc = document.getElementById("sc"), jw = document.getElementById("jw");
  sc.scrollTop = y || 0;
  // the room stays behind: the jar sinks slower than the page and dims as the page covers it
  const top = phone.querySelector(".count.top");
  const par = () => { const t = sc.scrollTop; jw.style.transform = `translateY(${t * .46}px) scale(${Math.max(.8, 1 - t / 1700)})`; jw.style.opacity = Math.max(.16, 1 - t / 520); if (top) top.style.transform = `translateY(${t * .2}px)`; };
  sc.addEventListener("scroll", par, { passive: true }); par();
}
const NEWP = ["<b>Opening:</b> the trees grow in one by one and the numbers count up.", "<b>Scroll:</b> the hill sinks behind the page.", "<b>Tap a day's tree</b>, or switch Week and Month.", "<b>The gauge</b> and the four habit tiles with their numbers, as you chose."];
const toast = t => { phone.querySelector(".toast")?.remove(); phone.insertAdjacentHTML("beforeend", `<div class="toast">${t}</div>`); };
const layer = h => phone.insertAdjacentHTML("beforeend", h);
let breathT;
const closeLayer = () => { phone.querySelectorAll(".layer").forEach(l => l.remove()); clearInterval(breathT); };
const flower = (n = 8) => `<div class="bloom">${Array.from({ length: n }, (_, i) => `<i style="--a:${i * 360 / n}deg"></i>`).join("")}<b></b></div>`;
let timers = [];
const later = (f, ms) => timers.push(setTimeout(f, ms));
const closeAll = () => { closeLayer(); timers.forEach(clearTimeout); timers = []; };
// Breathe: in for 4, hold for 2, out for 6. Three breaths, and the button is there from the start.
function breathe(title, done) {
  closeAll();
  layer(`<div class="layer bre"><div class="brelight"></div>
    <svg class="brering" viewBox="0 0 300 300"><circle cx="150" cy="150" r="140"/><circle class="go" cx="150" cy="150" r="140"/></svg>${flower()}
    <div class="bretext"><h2 id="bw">Breathe in</h2><p id="bn">Breath 1 of 3</p><p class="why">${title}</p></div>
    <button class="gold" data-act="${done}">${done === "sealIt" ? "I breathed. Seal it" : "It passed"}</button><button class="textlink" data-act="stay">Not yet, stay with me</button></div>`);
  const w = () => document.getElementById("bw"), n = () => document.getElementById("bn");
  for (let k = 0; k < 3; k++) {
    later(() => { if (w()) { w().textContent = "Breathe in"; n().textContent = `Breath ${k + 1} of 3`; } }, k * 12000);
    later(() => { if (w()) w().textContent = "Hold"; }, k * 12000 + 4000);
    later(() => { if (w()) w().textContent = "Let it go"; }, k * 12000 + 6000);
  }
  later(() => { if (w()) { w().textContent = "Well done"; n().textContent = "Three breaths. The pull is weaker now."; phone.querySelector(".bre")?.classList.add("done"); } }, 36000);
}
const road = [["Seed", "the start"], ["Sprout", "5 m"], ["Two leaves", "1 h"], ["Young plant", "6 h"], ["Bud", "12 h"], ["Flower", "24 h"], ["Tree", "48 h"]];
const acts = {
  stages() {
    const at = S.mode === "d2" ? 0 : 3;
    layer(`<div class="layer scrim" data-act="close"><div class="stages"><h2>Seven stages, none can be lost</h2><p>The plant grows with the time you take back from feeds. A hard day slows it. It never shrinks.</p>
      <div class="road">${road.map(([n, t], i) => `<div class="${i < at ? "got" : i === at ? "now" : ""}"><span>${n}</span><small>${i === at ? "you are here" : i < at ? "reached" : t + " given back"}</small></div>`).join("")}</div></div></div>`);
  },
  water() {
    layer([-26, 8, 30, -6, 18].map((x, i) => `<i class="drop" style="--x:${x}px;--d:${i * .13}s"></i>`).join(""));
    document.getElementById("jw").classList.add("fed");
    setTimeout(() => { S.watered = true; phone.querySelectorAll(".drop").forEach(d => d.remove()); render(true); toast("+52 m. Your plant grew"); }, 1700);
  },
  breathe: () => breathe("One minute. The urge passes on its own.", "passed"),
  help: () => S.mode === "cracked" ? breathe("Slow breaths. The crack is filled when you are ready.", "sealIt") : breathe("Stay here. Nothing opens while you breathe.", "passed"),
  passed() { closeAll(); S.three[1] = true; S.dew = Math.min(6, S.dew + 1); render(true); toast("A new dewdrop on the glass"); },
  sealIt() { closeAll(); S.mode = "sealed"; render(); toast("Sealed with gold. Nothing lost."); },
  stay: () => toast("Take the time you need"),
  close(e) { if (!e.target.closest(".stages, .sheet")) closeLayer(); },
  hard: () => layer(`<div class="layer scrim" data-act="close"><div class="sheet"><h2>It happens. Nothing resets.</h2><p>Your count and your wood stay. One line about what led here makes the next time easier.</p><button class="gold" data-act="noted">Write one line</button><button class="quiet" data-act="shut">Not now</button></div></div>`),
  shut: closeAll, noted() { closeLayer(); toast("Saved privately in Notes"); },
  t0() { S.three[0] = !S.three[0]; render(true); }, t1: () => acts.breathe(), t2() { S.tab = "progress"; render(); },
   notes: () => toast("Notes open here"), more: () => toast("More tools open here"),
  quiet() { S.tab = "rules"; render(); }, setup() { S.tab = "shield"; render(); }, shield() { S.tab = "shield"; render(); },
  soon: () => toast("Opens its own page"),
  // the pause that stands between the thumb and a feed
  pause() {
    closeAll();
    layer(`<div class="layer pse"><div class="brelight"></div><div class="apptile">I</div>${flower(6)}
      <div class="bretext"><h2>A breath before Instagram</h2><p>You opened it 6 times today.</p></div>
      <div class="pcount" id="pc">5</div>
      <div class="pbtns"><button class="gold" data-act="walk" disabled>I don't need it</button><button class="quiet" data-act="open5" disabled>Open for 5 minutes</button></div></div>`);
    for (let k = 1; k <= 5; k++) later(() => { const c = document.getElementById("pc"); if (!c) return; if (k < 5) c.textContent = 5 - k; else { c.classList.add("gone"); phone.querySelectorAll(".pbtns button").forEach(b => b.disabled = false); phone.querySelector(".pse")?.classList.add("ready"); } }, k * 1000);
  },
  walk() { closeAll(); S.dew = Math.min(6, S.dew + 1); S.tab = "today"; render(true); toast("Walked away. That is 5 today."); },
  open5() { closeAll(); toast("Instagram is open for 5 minutes"); },
  // an adult page that was stopped
  blocked() {
    closeAll();
    layer(`<div class="layer blk"><div class="brelight"></div><div class="sring small"><svg viewBox="0 0 220 220"><circle class="on" cx="110" cy="110" r="96" stroke-dasharray="603 0"/></svg><img src="${ic("shield")}" alt=""></div>
      <div class="bretext"><h2>This page is closed</h2><p>You closed adult sites on 14 November.</p></div>
      <blockquote><small>Your reason</small>“I want my evenings back for my kids.”</blockquote>
      <div class="pbtns"><button class="gold" data-act="breatheSeal">Breathe for a minute</button><button class="quiet" data-act="backSafe">Back to where I was</button></div>
      <p class="priv">Private. No one sees this, and your count stays.</p></div>`);
  },
  breatheSeal() { S.mode = "cracked"; S.tab = "today"; render(); breathe("Slow breaths. The crack is filled when you are ready.", "sealIt"); },
  backSafe() { closeAll(); S.mode = "cracked"; S.tab = "today"; render(); toast("The glass cracked. A breath seals it."); },
  // a stage really reached
  stage() {
    closeAll();
    const leaves = Array.from({ length: 16 }, (_, i) => `<i class="fall" style="left:${6 + (i * 37) % 88}%;--d:${(i * .31) % 3.2}s;--r:${(i * 47) % 360}deg;--s:${.7 + (i % 4) * .2}"></i>`).join("");
    layer(`<div class="layer stg"><div class="rays"></div><div class="brelight"></div>${leaves}
      <img class="stjar" src="${glass("tree")}" alt="">
      <div class="bretext"><p class="up">A new stage</p><h2>Tree reached</h2><p>48 hours given back from feeds. It can never shrink.</p></div>
      <div class="pbtns"><button class="gold" data-act="shut">See my plant</button><button class="quiet" data-act="soon">Share it</button></div></div>`);
  },
  // a running focus
  focus() {
    closeAll();
    layer(`<div class="layer foc"><div class="brelight"></div>
      <div class="fring"><svg viewBox="0 0 300 300"><circle cx="150" cy="150" r="138"/><circle class="go" cx="150" cy="150" r="138"/></svg><img src="${ic("target")}" alt=""><b id="ft">25:00</b></div>
      <div class="bretext"><h2>Focus is on</h2><p>Feeds are closed. Calls and messages still come through.</p></div>
      <div class="pbtns"><button class="quiet" data-act="shut">End early</button></div><p class="priv">A sapling is planted when the session ends.</p></div>`);
    let left = 1500; breathT = setInterval(() => { left = Math.max(0, left - 7); const t = document.getElementById("ft"); if (t) t.textContent = `${String(Math.floor(left / 60)).padStart(2, "0")}:${String(left % 60).padStart(2, "0")}`; }, 1000);
  },
  pane(e, a) {
    const k = +a.dataset.k, was = S.panes.every(Boolean); S.panes[k] = !S.panes[k]; render(true);
    const all = S.panes.every(Boolean);
    if (all && !was) { phone.querySelector(".shero")?.classList.add("whole"); toast("The ring is whole. Adult content is closed."); }
    else toast(S.panes[k] ? "Pane closed" : "Pane opened");
  },
  rule(e, a) { const k = a.dataset.k; S.off[k] = !S.off[k]; render(true); },
  add(e, a) { a.classList.add("gone"); setTimeout(() => { S.rules.push(a.dataset.k); render(true); toast("Rule added"); }, 320); }
};
phone.addEventListener("click", e => {
  const a = e.target.closest("[data-act]");
  if (a && a.dataset.act) { e.stopPropagation(); acts[a.dataset.act]?.(e, a); return; }
  const t = e.target.closest("[data-tab]");
  if (t) { const k = t.dataset.tab; if (k !== S.tab) { S.tab = k; S.pick = null; render(); } return; }
  const r = e.target.closest("[data-range]"); if (r) { S.range = r.dataset.range; S.pick = null; render(true); return; }
  const d = e.target.closest("[data-day]"); if (d) { S.pick = +d.dataset.day; render(true); }
});
document.getElementById("modes").addEventListener("click", e => { const b = e.target.closest("button"); if (!b) return; closeAll(); S = fresh(b.dataset.m); render(); });
document.getElementById("reset").addEventListener("click", () => { closeLayer(); S = fresh(S.mode === "sealed" ? "cracked" : S.mode); render(); });
// the clock: a minute passes every 7 seconds here, so the roll can be seen; the seal time runs in real seconds
clearInterval(tick);
tick = setInterval(() => {
  if (phone.querySelector(".layer") || S.tab !== "today") return;
  if (S.mode === "cracked") { S.left = Math.max(0, S.left - 1); const n = phone.querySelector(".count .n"); if (n) n.innerHTML = `${Math.floor(S.left / 60)}<span>m</span>${String(S.left % 60).padStart(2, "0")}<span>s</span>`; return; }
  S.sec = (S.sec || 0) + 1; if (S.sec % 7) return;
  S.min = (S.min + 1) % 60; const r = phone.querySelector(".roll"); if (r) r.innerHTML = `<i>${String(S.min).padStart(2, "0")}</i>`;
}, 1000);
render();

// the room answers the hand: the jar leans a little toward the pointer and the light leans the other way
phone.addEventListener("pointermove", e => {
  const r = phone.getBoundingClientRect(), x = (e.clientX - r.left) / r.width - .5, y = (e.clientY - r.top) / r.height - .5;
  phone.style.setProperty("--tx", (x * 9).toFixed(1) + "px"); phone.style.setProperty("--ty", (y * 6).toFixed(1) + "px"); phone.style.setProperty("--rz", (x * 1.6).toFixed(2) + "deg");
});
phone.addEventListener("pointerleave", () => { phone.style.setProperty("--tx", "0px"); phone.style.setProperty("--ty", "0px"); phone.style.setProperty("--rz", "0deg"); });

document.getElementById("moments").addEventListener("click", e => { const b = e.target.closest("button"); if (!b) return; if (b.dataset.act === "breathe") breathe("One minute. The urge passes on its own.", "passed"); else acts[b.dataset.act](); });
