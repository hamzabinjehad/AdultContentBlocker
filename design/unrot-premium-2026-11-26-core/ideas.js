// Unrot: what we take from Forest. Uses ic(), tree(), glass() from core.js.
const phone = document.getElementById("phone");
const IDEAS = [
  ["q", "A question first, buttons in your voice", "<b>Forest's Time Guard opens with “Do you know how long you scroll each day?” and a button that answers “Probably… too long?”.</b> No button in it says Next. Unrot's rule setup opens the same way: three short screens, each button in the person's own words."],
  ["sw", "All switches on one page", "<b>Forest lists every permission as a switch with one line under it, and one button that wakes when they are on.</b> Unrot's three panes become that page: you see the whole job, why each switch exists, and the gold button wakes after the first."],
  ["day", "Your day, as the reward for access", "<b>The moment you give Forest usage access it shows your day, hour by hour, in two colours.</b> Unrot does the same with feeds against everything else, then one fixed button to make a rule for the app that pulled most. No comparison is shown until a real earlier day exists."],
  ["rule", "A rule written as a sentence", "<b>Forest's plan form starts “I want to limit the use of…”.</b> Unrot's whole rule is one sentence you can read aloud. Tap a gold word to change it, and the day bar under it shows what it does."],
  ["box", "The seed box", "<b>Forest's plant shop makes people want the next tree.</b> Unrot keeps the wish and drops the coins: every kind is earned by days, never bought. Tap a kind to see it."]
];
let cur = "q", S;
const fresh = () => ({ q: 0, panes: [false, false, false], verb: 0, app: 0, when: 0, days: [1, 1, 1, 1, 1, 1, 1], range: "Day" });
S = fresh();
const st = '<div class="status"><span>9:41</span><b></b></div>';
const stick = (label, act, note = "", dis = false) => `<div class="stick"><button class="gold" data-act="${act}" ${dis ? "disabled" : ""}>${label}</button>${note ? `<small>${note}</small>` : ""}</div>`;

const Q = [["hourglass", "", "Do you know how long you scroll each day?", "Most people guess half of the real number.", "Probably too long"],
  ["phone", "30", "One look, and thirty minutes are gone.", "A feed is built so there is never a natural place to stop.", "That is me"],
  ["shield", "", "Unrot puts a breath between your thumb and the feed.", "You still decide. It only makes you choose instead of drift.", "I need this"]];
const VERBS = ["pause before", "limit", "close"], APPS = ["Instagram", "YouTube", "TikTok"], WHEN = ["all day", "from 20:00 to 07:00", "after 30 minutes a day"];
const KINDS = [["oak", "Oak", 1], ["pine", "Pine", 7], ["cherry", "Cherry", 14], ["lemon", "Lemon", 21], ["olive", "Olive", 30], ["willow", "Willow", 45], ["maple", "Maple", 60], ["winter", "Winter pine", 90], ["gold", "Gold seam", 0]];
const DAY = 12;

const pages = {
  q() { const [i, big, h, p, b] = Q[S.q]; return `<div class="pg" style="display:grid;grid-template-rows:auto 1fr;padding-bottom:140px"><div class="fbar">${Q.map((_, n) => `<i class="${n < S.q ? "d" : n === S.q ? "c" : ""}"></i>`).join("")}</div>
      <div class="fmid" style="--qc:${S.q === 2 ? "231,198,132" : "240,160,112"}"><div class="qpic"><img src="${ic(i)}" alt="">${big ? `<b>${big}</b>` : ""}</div><h2>${h}</h2><p>${p}</p></div></div>${stick(b, "qnext")}`; },
  sw() { const n = S.panes.filter(Boolean).length;
    const rows = [["eye", "See which app is open", "So a feed can be paused. Unrot reads the app's name, never what you type."], ["magnifier", "Filter websites", "Closes adult sites in every browser, on this phone."], ["book", "Adult words in apps", "Stops adult searches inside apps before the results load."]]
      .map(([i, t, p], k) => `<div class="swrow ${S.panes[k] ? "on" : ""}"><div><img src="${ic(i)}" alt=""><b>${t}</b><button class="sw ${S.panes[k] ? "on" : ""}" data-act="pane" data-k="${k}" aria-label="${t}"></button></div><p>${p}</p></div>`).join("");
    return `<div class="pg"><h1 class="t">${n === 3 ? "Your glass is closed" : "Close your glass"}</h1><p class="sub">Three switches. Each one says what it is for.</p><div class="arcs">${S.panes.map(o => `<i class="${o ? "on" : ""}"></i>`).join("")}</div>${rows}
      <p class="also">Also helps</p><div class="swrow"><div><img src="${ic("watch")}" alt="" style="filter:none"><b>Keep running in the background</b><i class="chev"></i></div><p>So the glass stays closed after a restart.</p></div></div>
      ${stick(n === 3 ? "It is closed. Go to Today" : n ? "Good. Close the next one" : "Turn on the first switch", "swgo", "Everything stays on this phone. No account.", n === 0)}`; },
  day() {
    const feed = [0, 0, 0, 0, 0, 0, 2, 6, 3, 0, 4, 0, 14, 22, 9, 3, 0, 5, 18, 27, 31, 12, 6, 0], rest = [0, 0, 0, 0, 0, 0, 5, 9, 12, 8, 10, 14, 12, 8, 15, 11, 9, 13, 10, 8, 6, 9, 4, 1];
    const bars = feed.map((f, i) => `<i style="--i:${i}"><u style="height:${rest[i] * 1.6}px"></u>${f ? `<s style="height:${f * 1.6}px"></s>` : ""}</i>`).join("");
    return `<div class="pg"><div class="seg2">${["Day", "Week"].map(r => `<button data-act="range" data-k="${r}" class="${S.range === r ? "on" : ""}">${r}</button>`).join("")}</div>
      <h1 class="t">This is your day</h1><p class="sub">Unrot can see it now. Only you can.</p>
      <div class="two"><div><small style="--c:#f0a070">Feeds</small><b>2<span>h</span>42<span>m</span></b><em>Shorts, Reels, For You</em></div><div><small style="--c:#55555c">Everything else</small><b>2<span>h</span>44<span>m</span></b><em>Calls, maps, messages</em></div></div>
      <div class="card2"><h3>Hour by hour</h3><p>The feeds took the evening.</p><div class="hours">${bars}</div><div class="hticks"><span>0</span><span>6</span><span>12</span><span>18</span><span>24</span></div></div>
      <div class="card2"><h3>What pulled most</h3>${[["I", "Instagram", "1 h 21 m", 100], ["Y", "YouTube Shorts", "52 m", 64], ["T", "TikTok", "29 m", 36]].map(([l, n, t, w]) => `<div class="pull"><span class="lt">${l}</span><div><b>${n}</b><span class="bar"><s style="width:${w}%"></s></span></div><em>${t}</em></div>`).join("")}</div>
      <p class="also">No earlier days yet. Tomorrow this page shows the difference.</p></div>${stick("Make a rule for Instagram", "torule")}`; },
  rule() { const w = S.when, q = w === 1;
    return `<div class="pg"><h1 class="t">A new rule</h1><p class="sub">Read it aloud. Tap a gold word to change it.</p>
      <p class="sent">I want to <button data-act="verb">${VERBS[S.verb]}</button> <button data-act="app">${APPS[S.app]}</button> <button data-act="when">${WHEN[w]}</button>.</p>
      <div class="days">${["M", "T", "W", "T", "F", "S", "S"].map((d, i) => `<button data-act="dayk" data-k="${i}" class="${S.days[i] ? "on" : ""}">${d}</button>`).join("")}</div>
      <div class="prevw"><small>What it does to your day</small><div class="daybar ${q ? "q" : ""}" style="margin-top:22px">${q ? '<i class="q1" style="width:29.2%"></i><i class="q2" style="left:83.3%"></i>' : w === 0 ? '<i class="lim" style="left:0;right:0;width:100%;top:9px;bottom:9px;opacity:.55"></i>' : '<i class="lim" style="left:50%;width:9%"></i>'}<u style="left:40.3%"><em>9:41</em></u></div><div class="dayticks"><span>0</span><span>6</span><span>12</span><span>18</span><span>24</span></div></div></div>
      ${stick("Save this rule", "save", S.verb === 0 ? "A 10 second breath, then you choose." : S.verb === 1 ? "When the time is used, it closes till tomorrow." : "It stays closed in those hours.")}`; },
  box() { const next = KINDS.find(k => k[2] > DAY);
    return `<div class="pg"><h1 class="t">Your seed box</h1><p class="sub">Every kind is earned by days. None can be bought.</p><div class="kinds">${KINDS.map(([k, n, d], i) => `<button class="kind ${d > DAY ? "lock" : ""} ${next && next[0] === k ? "next" : ""}" data-act="kind" data-k="${i}"><img src="${tree(k)}" alt=""><b>${n}</b><small>${d === 0 ? "After a hard moment" : d <= DAY ? "Day " + d : next[0] === k ? "In " + (d - DAY) + " days" : "Day " + d}</small></button>`).join("")}</div></div>`; }
};
function render(keep) {
  const y = keep ? phone.querySelector(".pg")?.scrollTop : 0;
  phone.innerHTML = st + pages[cur]() + '<div class="grain"></div>';
  const pg = phone.querySelector(".pg"); if (keep) { pg.style.animation = "none"; pg.scrollTop = y; }
  document.getElementById("pick").innerHTML = IDEAS.map(([k, t]) => `<button data-k="${k}" class="${k === cur ? "on" : ""}">${t}</button>`).join("");
  document.getElementById("why").innerHTML = IDEAS.find(i => i[0] === cur)[2];
}
const toast = t => { phone.querySelector(".toast")?.remove(); phone.insertAdjacentHTML("beforeend", `<div class="toast" style="bottom:130px">${t}</div>`); };
const flip = sel => setTimeout(() => phone.querySelectorAll(".sent button")[sel]?.classList.add("flip"), 0);
const acts = {
  qnext() { if (S.q < Q.length - 1) { S.q++; render(); } else { cur = "sw"; render(); } },
  pane(a) { S.panes[+a.dataset.k] = !S.panes[+a.dataset.k]; render(true); if (S.panes.every(Boolean)) toast("The ring is whole"); },
  swgo() { if (S.panes.every(Boolean)) { cur = "day"; render(); } else { const k = S.panes.indexOf(false); S.panes[k] = true; render(true); } },
  range(a) { S.range = a.dataset.k; render(true); if (S.range === "Week") toast("A week needs a week of days"); },
  torule() { cur = "rule"; S.app = 0; render(); },
  verb() { S.verb = (S.verb + 1) % 3; if (S.verb === 1) S.when = 2; if (S.verb === 0 && S.when === 2) S.when = 0; render(true); flip(0); },
  app() { S.app = (S.app + 1) % 3; render(true); flip(1); }, when() { S.when = (S.when + 1) % 3; if (S.when === 2) S.verb = 1; else if (S.verb === 1) S.verb = 0; render(true); flip(2); },
  dayk(a) { S.days[+a.dataset.k] ^= 1; render(true); }, save() { toast("Rule saved. It starts now."); },
  kind(a) { const [k, n, d] = KINDS[+a.dataset.k]; const lock = d > DAY;
    phone.insertAdjacentHTML("beforeend", `<div class="layer scrim" data-act="shut"><div class="kcard"><img src="${tree(k)}" alt="" style="${lock ? "filter:grayscale(1) brightness(.45)" : ""}"><h2>${n}</h2><p>${d === 0 ? "Grown on a day you sealed a crack with gold." : lock ? `Unlocks on day ${d}. ${d - DAY} days to go.` : `Yours since day ${d}. It can grow on any day from now on.`}<br>Earned, never bought.</p></div></div>`); },
  shut(a, e) { if (!e.target.closest(".kcard")) phone.querySelector(".layer")?.remove(); }
};
phone.addEventListener("click", e => { const a = e.target.closest("[data-act]"); if (a) acts[a.dataset.act]?.(a, e); });
document.getElementById("pick").addEventListener("click", e => { const b = e.target.closest("button"); if (!b) return; cur = b.dataset.k; S = fresh(); render(); });
const want = new URLSearchParams(location.search).get("p"); if (want && pages[want]) cur = want;
render();
