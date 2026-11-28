/* Unrot Android, premium pass 3. Prototype logic: plain DOM, no libraries. */
const A = "../unrot-premium-2026-11-25/";
const ic = n => `${A}ic2/${n}.png`, tree = n => `${A}trees/${n}.webp`, glass = n => `${A}glass/${n}.webp`;
const $ = s => document.querySelector(s);

const DAYS = {
  d2:  { n: 2,  clean: [1, 13, 58], since: "Wednesday", stage: "Seed", next: "Sprout", prog: .04, jar: "seed", given: "0 m", need: "5 m", total: null, trees: 1, level: "Seed keeper", lvl: 12, lvlNext: "Sprout keeper at 5 m" },
  d12: { n: 12, clean: [11, 6, 20], since: "15 November", stage: "Sapling", next: "Young tree", prog: .62, jar: "sapling", given: "52 m", need: "3 days", total: "9 h 20 m", trees: 11, level: "Gardener", lvl: 62, lvlNext: "Young tree in 3 days" }
};
const PANES = [
  { ic: "eye", t: "See which app is open", s: "Closes feeds and the apps you chose", why: "Android needs your OK in Accessibility. Unrot reads app names and feed screens, nothing else.", go: "Allow in settings" },
  { ic: "globe", t: "Filter websites", s: "Private DNS, in every browser", why: "A local filter for adult sites. No browsing leaves this phone.", go: "Turn the filter on" },
  { ic: "book", t: "Adult words in apps", s: "Search bars and captions", why: "Closes a page when adult words or tags appear in an app.", go: "Turn it on" }
];
const IDEAS = [
  { id: "feeds", ic: "phone", t: "Feeds only", s: "Hides home feeds and Shorts. Search keeps working.", row: "Shorts, Reels and For You closed" },
  { id: "wait", ic: "pause", t: "Wait before opening", s: "A short breath before the apps that pull hardest.", row: "10 s breath before 3 apps" },
  { id: "quiet", ic: "moon", t: "Quiet hours", s: "The phone winds down at night. Calls still work.", row: "22:00 to 07:00, every night" },
  { id: "limit", ic: "hourglass", t: "Daily limit", s: "Time for an app, then it closes till tomorrow.", row: "30 min a day on your top app" }
];
const TABS = [
  ["today", "Today", '<path d="M12 2.200a1.300 1.300 0 0 1 1 2.100c3 .6 5 3.200 5 6.400V17H6v-6.300c0-3.200 2-5.800 5-6.400a1.300 1.300 0 0 1 1-2.100z"/><rect x="4" y="18.200" width="16" height="3.300" rx="1.300"/>'],
  ["shield", "Shield", '<path d="M12 2.300l7.500 2.800v6.100c0 4.700-3.100 8.700-7.500 10.500-4.400-1.800-7.500-5.800-7.500-10.500V5.100z"/>'],
  ["rules", "Rules", '<path d="M6 2.500h12v2.200c0 3-1.900 5-4.300 7.300 2.400 2.300 4.300 4.300 4.300 7.300v2.200H6v-2.200c0-3 1.900-5 4.300-7.300C7.900 9.700 6 7.700 6 4.700z"/>'],
  ["progress", "Progress", '<path d="M12 2.500c3.600 0 6.500 2.800 6.500 6.300 0 3-2.100 5.500-5 6.100v6.600h-3v-6.600c-2.900-.6-5-3.100-5-6.100 0-3.500 2.900-6.300 6.500-6.300z"/>'],
  ["you", "You", '<circle cx="12" cy="7.800" r="4.300"/><path d="M3.800 21c.5-4.300 3.900-7 8.200-7s7.700 2.700 8.200 7z"/>']
];
const FINDS = [
  ["today", "The help bar sits on top of the tools", "Help now and Had a hard moment float over Breathe, Focus, Notes and More. The icons are cut in half and their names are hidden.", "The bar has its own floor that fades in, and the page ends above it. Nothing is ever under it."],
  ["all", "Gold is everywhere, so nothing is the main action", "Rules shows six gold controls at once (four Add pills, Focus now, the plus). Today shows three. You gives the loudest gold block to Share.", "One gold action a screen. Every other button is stone with ivory text."],
  ["today", "Three numbers fight on Today", "Clean time in huge type, given back with a grey bar, and the stage. \"Seed · Day 2\" is written twice, and the jar says Seed while the line under it says Sprout.", "One number. The stage is a gold halo under the jar that fills toward the next stage."],
  ["all", "Every box has an outline", "Cards, tiles, chips and buttons all carry a 1 dp line with different corner sizes (pill, 28, 24, 16). It reads as a wireframe.", "Cards are lit from above with no line. One corner size, three depths."],
  ["all", "The tab bar is stock Material", "Sun, shield, sliders, bar chart and person from the standard icon set, with the standard pill. It is the only part of the app that looks like any other app.", "Five solid glyphs of our own (jar, shield, hourglass, tree, person) and a small gold light over the open tab."],
  ["shield", "The shield shows a tick while adult sites can open", "A bright gold shield with a tick sits over the words \"Adult sites can open\". The picture and the sentence say opposite things.", "While a pane is open the shield is dull and the ring is ember. Each pane you close lights one third of the ring."],
  ["rules", "Rules opens with the day bar cut off", "The 24 hour bar is half hidden under the title, then four dashed cards each with a gold pill.", "The day is the hero card. Ideas are a shelf you swipe, and the whole card adds the rule."],
  ["progress", "Day 2 is a page of dashes", "An empty gauge card, \"Today you feel –\", \"0 this week\", \"none running\", \"0 of 4 days\". The first week is when people decide to stay.", "Nothing shows a zero. One small card says what is being learned and how many days are left; ghost bars show what will grow there."],
  ["progress", "Four different art styles", "A soft painted jar, 3D brass objects, a flat vector hill, and Material line icons. The hill is the largest picture in the app and it is the one that does not match.", "The painted hill and painted trees that already exist in design/. Your call: you chose the drawn hill on 25 Nov."],
  ["you", "You starts with four zeros", "0 m, 0 trees, 0 gold seams, then a full gold Share card and a \"Wood preview (debug)\" row.", "A gardener card with a level bar. Numbers appear when they are real. Plus is the one rich card; Share is a quiet row."],
  ["all", "Small capital labels and small grey text", "\"SEED · DAY 2\", \"1 OF 5 PANES CLOSED\", \"LEARNING YOUR BEFORE\", \"YOUR GOALS\", \"MAKE IT LIVE\". Many helper lines are 12 sp grey on black.", "One small label a screen at most. Helper text is 13 to 15 sp and lighter grey."],
  ["all", "It stands still", "The jar, the ring and the numbers do not move between visits, so a good day and a bad day look the same.", "The jar floats, fireflies drift, the halo fills, panes close with light, numbers count up, the day bar fills when a rule is added."]
];

const S = { tab: "today", view: "new", day: "d2", panes: 0, rules: [], focus: false, range: "Week", watered: false };
const D = () => DAYS[S.day];

/* ---------- helpers ---------- */
function arc(cx, cy, r, a0, a1) {
  const p = a => [cx + r * Math.cos(a * Math.PI / 180), cy + r * Math.sin(a * Math.PI / 180)];
  const [x0, y0] = p(a0), [x1, y1] = p(a1);
  return `M${x0.toFixed(1)} ${y0.toFixed(1)}A${r} ${r} 0 0 1 ${x1.toFixed(1)} ${y1.toFixed(1)}`;
}
function ring(frac, color, inner) {
  const c = 2 * Math.PI * 19;
  return `<span class="ring"><svg viewBox="0 0 46 46"><circle cx="23" cy="23" r="19" stroke="#2a2a2e"/><circle cx="23" cy="23" r="19" stroke="${color}" stroke-dasharray="${c}" stroke-dashoffset="${c * (1 - frac)}"/></svg>${inner}</span>`;
}
function toast(t) { const e = $("#toast"); e.textContent = t; e.classList.add("show"); clearTimeout(toast.t); toast.t = setTimeout(() => e.classList.remove("show"), 2400); }
function burst(x, y) {
  for (let i = 0; i < 22; i++) {
    const s = document.createElement("i"); s.className = "spark"; const a = Math.random() * 6.28, d = 50 + Math.random() * 90;
    s.style.cssText = `left:${x}px;top:${y}px;--x:${Math.cos(a) * d}px;--y:${Math.sin(a) * d}px`; $("#phone").append(s); setTimeout(() => s.remove(), 950);
  }
}
const flies = n => Array.from({ length: n }, (_, i) => `<i class="fly" style="left:${12 + (i * 37) % 76}%;top:${10 + (i * 53) % 70}%;--d:${6 + i % 4}s;--o:${-i * 1.3}s;--x:${(i % 2 ? 1 : -1) * (10 + i * 3)}px;--y:${-14 - i * 4}px"></i>`).join("");

/* ---------- screens ---------- */
const screens = {
  today() {
    const d = D(), open = 3 - S.panes, [dd, hh, mm] = d.clean, len = 2 * Math.PI * 70;
    const chip = open ? `<button class="chip warn press" data-tab="shield"><svg viewBox="0 0 24 24" fill="currentColor">${TABS[1][2]}</svg>${open} open</button>`
                      : `<button class="chip ok press" data-tab="shield"><svg viewBox="0 0 24 24" fill="currentColor">${TABS[1][2]}</svg>Closed</button>`;
    const card = open
      ? `<div class="card setup">${ring(S.panes / 3, "var(--ember)", S.panes + "/3")}<div class="grow" style="flex:1"><b>Close the next pane</b><div class="small mut">${PANES[S.panes].t}</div></div><button class="quiet sm press" data-tab="shield">Continue</button></div>`
      : S.day === "d12" && !S.watered
        ? `<button class="card setup press" data-act="water" style="width:100%;text-align:left"><span class="plate"><img src="${ic("drop")}" alt=""></span><span style="flex:1"><b>Water your plant</b><span class="small mut" style="display:block">Yesterday gave back 1 h 12 m</span></span><i class="chev"></i></button>`
        : `<div class="card setup"><span class="plate"><img src="${ic("moon")}" alt=""></span><div style="flex:1"><b>Quiet hours start at 22:00</b><div class="small mut">Feeds close, calls still work</div></div></div>`;
    const three = S.day === "d2"
      ? `<div><b>${S.panes}/3</b><small>panes closed</small></div><div><b>1</b><small>pause today</small></div><div><span class="soon">after day 3</span><small>walked away</small></div>`
      : `<div><b>3/3</b><small>panes closed</small></div><div><b>4</b><small>pauses today</small></div><div><b>7</b><small>walked away</small></div>`;
    return `
      <div class="fold"><div class="bar"><div><div class="title">Today</div></div>${chip}</div>
      <div class="scene">${flies(7)}<div class="jarwrap"><img class="jar" src="${glass(d.jar)}" alt="${d.stage} under glass">
        <svg class="halo" viewBox="0 0 250 46"><ellipse class="t" cx="125" cy="23" rx="118" ry="19"/><ellipse class="f" id="halo" cx="125" cy="23" rx="118" ry="19" pathLength="100" stroke-dasharray="100" stroke-dashoffset="100"/></svg></div></div>
      <div class="hero">${S.day === "d2" ? '<span class="moment">Your first rule just worked.</span>' : ""}
        <div class="num">${dd}<i>d</i>${hh}<i>h</i>${mm}<i>m</i></div>
        <p>clean since ${d.since}</p><p><b>${d.stage}</b> · ${d.next} ${S.day === "d2" ? "after 5 m given back" : "in 3 days"}</p></div>
      ${card}
      <div class="tools">${[["pause", "Breathe", "breathe"], ["target", "Focus", "focus"], ["pencil", "Notes", "soon"], ["dial", "More", "soon"]].map(([i, t, a]) => `<button class="tool press" data-act="${a}"><span><img src="${ic(i)}" alt=""></span>${t}</button>`).join("")}</div></div>
      <div class="card three">${three}</div>
      <p class="small mut" style="text-align:center;margin-top:14px">${S.day === "d2" ? "More appears here as your days add up." : "Yesterday you walked away from a feed 7 times."}</p>`;
  },

  shield() {
    const n = S.panes, sites = n >= 2, all = n === 3;
    const arcs = [[-140, -40], [-20, 80], [100, 200]].map(([a, b], i) => `<path class="${i < n ? "shut" : i === n ? "next" : ""}" d="${arc(105, 105, 96, a, b)}"/>`).join("");
    const head = all ? ["3 of 3 panes closed", "Adult content is closed", "Sites, words and feeds. It holds while you sleep."]
      : sites ? ["2 of 3 panes closed", "Adult sites are closed", "One pane left: adult words inside apps."]
      : [`${n} of 3 panes closed`, "Adult sites can open", "Close the next pane and the ring starts to fill."];
    const rows = PANES.map((p, i) => i < n
      ? `<div class="row"><span class="plate"><img src="${ic(p.ic)}" alt=""></span><span class="grow"><b>${p.t}</b><small>${p.s}</small></span><span class="tick"></span></div>`
      : i === n
        ? `<div class="row"><span class="plate"><img src="${ic(p.ic)}" alt=""></span><span class="grow"><b>${p.t}</b><small>${p.s}</small></span><span class="tag">NEXT</span></div><div class="open-body"><p>${p.why}</p><button class="gold sm press" data-act="close">${p.go}</button></div>`
        : `<div class="row" style="opacity:.6"><span class="plate"><img src="${ic(p.ic)}" alt=""></span><span class="grow"><b>${p.t}</b><small>${p.s}</small></span></div>`).join("");
    return `
      <div class="bar"><div class="title">Shield</div></div>
      <div class="dome ${sites ? "" : "open"}"><svg viewBox="0 0 210 210">${arcs}</svg><img src="${ic("shield")}" alt=""></div>
      <div class="verdict"><div class="eyebrow ${sites ? "" : "warn"}">${head[0]}</div><h3>${head[1]}</h3><p>${head[2]}</p></div>
      <div class="card pane">${rows}</div>
      <div class="h2">Keeps it standing</div>
      <div class="card pane">
        <div class="row"><span class="plate"><img src="${ic("watch")}" alt=""></span><span class="grow"><b>Usage access</b><small>Real minutes per app</small></span><button class="sw on" data-act="sw" aria-label="Usage access"></button></div>
        <button class="row press" data-act="soon"><span class="plate"><img src="${ic("lock")}" alt=""></span><span class="grow"><b>Lock</b><small>Rules can get stronger, not weaker</small></span><i class="chev"></i></button>
        <button class="row press" data-act="soon"><span class="plate"><img src="${ic("frame")}" alt=""></span><span class="grow"><b>Picture checks</b><small>Optional · Android 14 and later</small></span><i class="chev"></i></button>
      </div>`;
  },

  rules() {
    const has = id => S.rules.includes(id), q = has("quiet"), lim = has("limit");
    const left = IDEAS.filter(i => !has(i.id)), mine = IDEAS.filter(i => has(i.id));
    const say = S.focus ? "Focus is running until 15:05." : q ? "Feeds close at 22:00 tonight." : "Nothing closes yet. Add quiet hours and the outline fills in.";
    return `
      <div class="bar"><div class="title">Rules</div></div>
      <div class="card day"><div class="top"><b>Your day</b><span>now 14:40</span></div>
        <div class="track"><i class="band q ${q ? "" : "ghost"}" style="left:0;width:29.2%"></i><i class="band q ${q ? "" : "ghost"}" style="left:91.7%;width:8.3%"></i>
          ${lim ? '<i class="band l" style="left:66%;width:22%"></i>' : ""}${S.focus ? '<i class="band f" style="left:61.1%;width:1.800%"></i>' : ""}<i class="nowline" style="left:61.1%"></i></div>
        <div class="hours"><span>0</span><span>6</span><span>12</span><span>18</span><span>24</span></div><p>${say}</p></div>
      ${mine.length ? `<div class="h2">Your rules</div><div class="card pane">${mine.map(r => `<div class="row"><span class="plate"><img src="${ic(r.ic)}" alt=""></span><span class="grow"><b>${r.t}</b><small>${r.row}</small></span><button class="sw on" data-act="sw" aria-label="${r.t}"></button></div>`).join("")}</div>
        ${mine.length >= 2 ? `<p class="limit">${Math.min(mine.length, 3)} of 3 free rules used · <u data-act="plus">Plus removes the limit</u></p>` : ""}` : ""}
      ${left.length ? `<div class="h2">${mine.length ? "More ideas" : "Start with one"}</div><div class="shelf">${left.map((r, i) => `<button class="idea press" data-add="${r.id}"><span class="add">+</span><img src="${ic(r.ic)}" alt="">${!mine.length && i === 0 ? '<span class="for">FOR YOUR GOAL</span>' : ""}<b>${r.t}</b><small>${r.s}</small></button>`).join("")}</div>` : ""}`;
  },

  progress() {
    const d = D(), lived = S.day === "d12";
    const spots = lived ? [["pine", 50, 37, 34], ["cherry", 38, 40, 42], ["gold", 88, 44, 44], ["oak", 20, 47, 58], ["pine", 68, 46, 54], ["maple", 82, 60, 68], ["lemon", 57, 61, 62], ["olive", 11, 66, 72], ["oak", 30, 73, 84], ["willow", 76, 79, 92], ["sapling", 47, 84, 66]] : [["sapling", 47, 66, 74]];
    const hs = lived ? [38, 62, 30, 74, 55, 88, 46] : [0, 0, 22, 12, 0, 0, 0], kinds = ["oak", "pine", "soil", "cherry", "oak", "maple", "sapling"];
    const week = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"].map((n, i) => {
      const today = lived ? i === 6 : i === 3, bar = hs[i] ? `<i class="${today ? "today" : ""}" style="height:${Math.round(hs[i] * 1.05)}px;animation-delay:${i * .06}s"><img src="${tree(lived ? kinds[i] : "sapling")}" alt=""></i>` : `<i class="ghost" style="height:${28 + (i * 17) % 44}px"></i>`;
      return `<div class="${today ? "t" : ""}">${bar}${n}</div>`;
    }).join("");
    const path = [[1, "sapling"], [3, "oak"], [7, "pine"], [14, "cherry"], [30, "maple"], [60, "olive"], [90, "willow"]].map(([n, k]) => `<div class="${d.n >= n ? "got" : "lock"}"><span><img src="${tree(k)}" alt=""></span>Day ${n}</div>`).join("");
    const habit = (i, t, s, f, c) => `<div class="card habit">${ring(f, c, `<img src="${ic(i)}" alt="">`)}<div><b>${t}</b><small>${s}</small></div></div>`;
    return `
      <div class="wood"><img class="hill" src="${tree("hill")}" alt="">${spots.map(([k, x, y, s], i) => `<img class="tr" src="${tree(k)}" style="left:${x}%;top:${y}%;width:${s}px;--o:${-i * .7}s" alt="">`).join("")}${flies(5)}
        <div class="over"><div>${lived ? `<div class="n" data-count="560">9 h 20 m</div><small>given back since day 1</small>` : `<div class="n">Day 2</div><small>Your first tree is growing</small>`}</div><span class="glasschip"><img src="${tree("oak")}" alt="">${d.trees} ${d.trees > 1 ? "trees" : "tree"}</span></div></div>
      <div class="range">${["Week", "Month", "All"].map(r => `<button class="${S.range === r ? "on" : ""}" data-range="${r}">${r}</button>`).join("")}</div>
      <div class="card"><div class="row" style="padding:0"><span class="grow"><b>This ${S.range.toLowerCase() === "all" ? "year" : S.range.toLowerCase()}</b><small>${lived ? "About 47 m a day given back" : "Each day you keep plants a tree here"}</small></span></div><div class="week">${week}</div></div>
      ${lived ? "" : `<div class="card"><div class="row" style="padding:0"><span class="plate"><img src="${ic("leaf")}" alt=""></span><span class="grow"><b>Learning your before</b><small>Use your phone as usual. In 2 days this shows how much less you scroll.</small></span></div><div class="steps"><i class="on"></i><i class="on"></i><i></i><i></i></div></div>`}
      <button class="card row press" data-act="soon" style="padding:14px 16px;margin-top:12px"><span class="plate"><img src="${tree("pine")}" style="filter:grayscale(${lived ? 0 : 1})" alt=""></span><span class="grow"><b>${lived ? "Next kind: Cherry, on day 14" : "Next kind: Pine, on day 7"}</b><small>${lived ? "2 days to go" : "5 days to go"}</small></span><i class="chev"></i></button>
      <div class="h2">Your path</div><div class="path">${path}</div>
      ${lived ? `<div class="h2">Your habits</div><div class="habits">${habit("moon", "Sleep", "6 of 7 quiet nights", .86, "#8c96dc")}${habit("target", "Focus", "3 h 10 m this week", .6, "var(--gold)")}${habit("wave", "Calm", "19 pauses", .7, "var(--leaf)")}${habit("shield", "Kept out", "private", 1, "var(--ember)")}</div>` : ""}`;
  },

  you() {
    const d = D(), lived = S.day === "d12";
    const row = (i, t, s) => `<button class="row press" data-act="soon"><span class="plate"><img src="${ic(i)}" alt=""></span><span class="grow"><b>${t}</b><small>${s}</small></span><i class="chev"></i></button>`;
    return `
      <div class="bar"><div class="title">You</div></div>
      <div class="card"><div class="me"><span class="av"><img src="${glass(d.jar)}" alt=""></span><div><b>Sam</b><small>${d.level} · day ${d.n}</small></div></div>
        <div class="lvl"><i style="width:${d.lvl}%"></i></div><div class="lvlrow"><span>${d.stage}</span><span>${d.lvlNext}</span></div>
        ${lived ? `<div class="three" style="padding:14px 0 0;margin-top:14px;box-shadow:0 -1px 0 rgba(255,255,255,.06)"><div><b>9 h 20 m</b><small>given back</small></div><div><b>11</b><small>trees</small></div><div><b>2</b><small>gold seams</small></div></div>` : ""}</div>
      <button class="pluscard press" data-act="plus"><img src="${tree("maple")}" alt=""><span><b>Unrot Plus</b><small>Every rule you need. Adult blocking stays free.</small></span></button>
      <div class="h2">Commitment</div>
      <div class="card pane">${row("lock", "Protection lock", "Not active · makes rules read-only")}${row("people", "Guardian", "One person you trust")}${row("shield", "Uninstall protection", "Off · Unrot can be uninstalled")}</div>
      <div class="h2">The app</div>
      <div class="card pane">${row("notebook", "Tools and help", "Notes, health check, your lists")}${row("moon", "Appearance", "Theme, vibration, Sunday report")}${row("gift", "Share your sprout", "Your plant and your time. Never adult content.")}</div>`;
  }
};

const docks = {
  today: () => `<button class="gold press" data-act="breathe"><img src="${ic("wave")}" alt="">Help now</button><button class="quiet press" data-act="hard">Hard moment</button>`,
  rules: () => `<button class="gold press" data-act="focus"><img src="${ic("target")}" alt="">${S.focus ? "Focus running · 25:00" : "Focus now"}</button><button class="round press" data-act="newrule" aria-label="New rule">+</button>`
};

const NOW = {
  today: ["app/android-glass-first-rule.png", 390, 0], shield: ["app/android-inner-pages-2026-11-26.png", 1982, 3 * 398],
  rules: ["app/android-tabs-premium-2026-11-26.png", 1982, 2 * 398], progress: ["progress-v2/android-built.png", 1186, 0], you: ["app/android-tabs-premium-2026-11-26.png", 1982, 4 * 398]
};

/* ---------- layers ---------- */
const layers = {
  breathe: () => `<div class="full"><button class="x" data-act="shut" aria-label="Close">×</button><div class="eyebrow">This will pass</div>
    <div class="flower">${[0, 60, 120, 180, 240, 300].map(r => `<i style="--r:${r}deg"></i>`).join("")}<b id="breath">Breathe in</b></div>
    <h3>Stay with the breath</h3><p>Urges crest and fall in a few minutes. You only have to outlast this one.</p>
    <div class="acts"><button class="gold press" data-act="passed">It passed</button><button class="quiet press" data-act="shut">Still hard, show me more</button></div></div>`,
  pause: () => `<div class="full"><div class="appdot"><img src="${ic("phone")}" alt=""></div><div class="count" id="cnt">10</div><div class="eyebrow">A breath before Instagram</div>
    <h3 style="margin-top:18px">You opened it 14 times today</h3><p>You said you wanted your evenings back.</p>
    <div class="acts"><button class="gold press" data-act="walked">I don't need it</button><button class="quiet press" data-act="shut" id="openit" disabled style="opacity:.4">Open for 5 minutes</button></div></div>`,
  stage: () => `<div class="full"><div class="rays"></div><img class="bigjar" src="${glass("sapling")}" alt=""><div class="eyebrow" style="position:relative">New stage</div>
    <h3 style="position:relative;margin-top:8px">Sprout reached</h3><p style="position:relative">Five minutes given back from feeds. It never shrinks from here.</p>
    <div class="acts" style="position:relative"><button class="gold press" data-act="shutburst">Keep growing</button></div></div>`,
  plus: () => `<div class="scrim" data-act="shut"></div><div class="sheet"><div class="row" style="padding:0"><img src="${tree("maple")}" style="width:64px" alt=""><span class="grow"><h3>Unrot Plus</h3><small>Free keeps adult content out, for good.</small></span></div>
    <div class="card pane" style="margin-top:14px"><div class="row"><span class="plate"><img src="${ic("infinity")}" alt=""></span><span class="grow"><b>Every rule you need</b><small>Free has three</small></span></div><div class="row"><span class="plate"><img src="${ic("tree")}" alt=""></span><span class="grow"><b>More kinds of tree</b><small>Coming soon</small></span></div></div>
    <div class="price"><b>€29.99</b><span>a year · 7 days free · cancel in Google Play</span></div>
    <div class="acts"><button class="gold press" data-act="soon">Try 7 days free</button><button class="quiet press" data-act="shut">Stay on Free</button></div></div>`,
  hard: () => `<div class="scrim" data-act="shut"></div><div class="sheet"><h3>What happened?</h3><p>This stays on your phone. Your total and your wood are never wiped.</p>
    <div class="card pane"><button class="row press" data-act="sealed"><span class="plate"><img src="${ic("hand")}" alt=""></span><span class="grow"><b>I was pulled, and I stopped</b><small>The glass cracks, a breath seals it with gold</small></span><i class="chev"></i></button>
    <button class="row press" data-act="shut"><span class="plate"><img src="${ic("broken")}" alt=""></span><span class="grow"><b>It got through</b><small>A new seed today. Nothing else is lost.</small></span><i class="chev"></i></button></div></div>`
};
let timers = [];
function show(name) {
  timers.forEach(clearInterval); timers = [];
  const L = $("#layer"); if (!name) { L.classList.remove("show"); L.innerHTML = ""; return; }
  L.innerHTML = layers[name](); L.classList.add("show");
  if (name === "breathe") { let i = 0; timers.push(setInterval(() => { const b = $("#breath"); if (b) b.textContent = ++i % 2 ? "Breathe out" : "Breathe in"; }, 5000)); }
  if (name === "pause") { let n = 10; timers.push(setInterval(() => { n = Math.max(0, n - 1); const c = $("#cnt"); if (c) c.textContent = n; if (!n) { const o = $("#openit"); if (o) { o.disabled = false; o.style.opacity = 1; } } }, 1000)); }
}

/* ---------- render ---------- */
function render(keepScroll) {
  const scr = $("#screen"), y = scr.scrollTop;
  $("#phone").style.setProperty("--glow", S.tab === "shield" && S.panes < 2 ? "rgba(240,160,112,.13)" : S.tab === "rules" ? "rgba(124,132,214,.13)" : "rgba(231,198,132,.13)");
  scr.innerHTML = screens[S.tab](); scr.className = "screen" + (docks[S.tab] ? "" : " nodock");
  scr.scrollTop = keepScroll ? y : 0;
  $("#dock").innerHTML = docks[S.tab] ? docks[S.tab]() : "";
  $("#tabs").innerHTML = TABS.map(([k, t, p]) => `<button class="${k === S.tab ? "on" : ""}" data-tab="${k}"><svg viewBox="0 0 24 24">${p}</svg>${t}</button>`).join("");
  const now = S.view === "now", [src, w, x] = NOW[S.tab];
  scr.insertAdjacentHTML("afterend", ""); document.querySelectorAll(".nowshot,.nowtag").forEach(e => e.remove());
  if (now) $("#phone").insertAdjacentHTML("beforeend", `<div class="nowshot" style="display:block;background-image:url(${A}${src});background-size:${w}px auto;background-position:-${x}px 44px"></div><div class="nowtag" style="top:auto;bottom:96px">Real app · today's build · ${S.tab}</div>`);
  $("#dock").style.visibility = $("#tabs").style.visibility = now ? "hidden" : "";
  $("#finds").innerHTML = FINDS.map(([tab, t, bad, fix]) => `<li class="${tab === S.tab ? "hot" : tab === "all" ? "" : "dim"}" data-tab="${tab === "all" ? S.tab : tab}"><b>${t}</b><em>${tab === "all" ? "every screen" : tab}</em><p>${bad}</p><p class="fix">${fix}</p></li>`).join("");
  requestAnimationFrame(() => { const h = $("#halo"); if (h) h.style.strokeDashoffset = 100 - Math.max(4, D().prog * 100); });
  document.querySelectorAll(".seg").forEach(s => s.querySelectorAll("button").forEach(b => b.classList.toggle("on", b.dataset.v === S[s.dataset.seg])));
}

document.addEventListener("click", e => {
  const t = e.target.closest("[data-tab],[data-act],[data-add],[data-range],[data-v]"); if (!t) return;
  const r = $("#phone").getBoundingClientRect(), bx = e.clientX - r.left, by = e.clientY - r.top;
  if (t.dataset.v) { const k = t.parentElement.dataset.seg; S[k] = t.dataset.v; if (k === "day") { S.panes = S.day === "d12" ? 3 : 0; S.rules = S.day === "d12" ? ["feeds", "quiet"] : []; S.focus = S.watered = false; } show(); return render(); }
  if (t.dataset.tab) { S.tab = t.dataset.tab; if (t.closest("#finds") && S.view === "now") {} show(); return render(); }
  if (t.dataset.range) { S.range = t.dataset.range; return render(true); }
  if (t.dataset.add) { if (S.rules.length >= 3) return show("plus"); S.rules.push(t.dataset.add); toast("Rule added"); return render(true); }
  switch (t.dataset.act) {
    case "breathe": case "pause": case "stage": case "plus": case "hard": S.view = "new"; render(true); return show(t.dataset.act);
    case "shut": return show();
    case "shutburst": show(); return burst(195, 300);
    case "passed": show(); burst(195, 420); return toast("Well done. That is one pause today.");
    case "walked": show(); burst(195, 420); return toast("Walked away. That counts.");
    case "sealed": show(); burst(195, 260); return toast("Sealed with gold");
    case "close": S.panes = Math.min(3, S.panes + 1); render(true); burst(195, 190); return toast(S.panes === 3 ? "All three panes closed" : S.panes === 2 ? "Adult sites are closed" : "Pane closed");
    case "water": S.watered = true; burst(195, 250); toast("+1 h 12 m to your plant"); return render(true);
    case "focus": S.focus = !S.focus; toast(S.focus ? "Focus started · 25 minutes" : "Focus ended"); return S.tab === "rules" ? render(true) : (S.tab = "rules", render());
    case "newrule": return S.rules.length >= 3 ? show("plus") : toast("Opens the rule builder");
    case "sw": return t.classList.toggle("on");
    case "soon": return toast("Opens as it does today");
  }
});
render();
