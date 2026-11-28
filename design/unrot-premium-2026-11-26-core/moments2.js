// Moments, second pass (27 Nov 2026). Uses ic(), glass(), tree(), status and tabs() from core.js.
// Part A: closed page, Breathe, the pause before an app, Focus end. Each ends on a win.
// Part B: four weak spots of the first run. Mockup only.
const phone = document.getElementById("phone");
const reduce = matchMedia("(prefers-reduced-motion: reduce)").matches;
const REASON = "I want my evenings back for my kids.";
let S = { view: "closed", reason: REASON, pv: "quote", dew: 2, left: 600, tk: 0, tdone: [], now: false, guess: null, bStart: 0, ctx: "", feel: null };
let T = [];
const later = (f, ms) => T.push(setTimeout(f, ms)), every = (f, ms) => T.push(setInterval(f, ms));
const stop = () => { T.forEach(t => { clearTimeout(t); clearInterval(t); }); T = []; };
const $ = s => phone.querySelector(s);
// on Today the toast sits above Help now; on a moment or a setup page it sits at the top, clear of the buttons
const toast = t => { phone.querySelector(".toast")?.remove(); phone.insertAdjacentHTML("beforeend", `<div class="toast ${phone.querySelector(".dock") ? "" : "top"}">${t}</div>`); };
const grain = '<div class="grain"></div>';

// ---------- Unrot's own breath flower: five solid gold layers, as in the app today ----------
function lobes(R, rot) {
  let d = "";
  for (let i = 0; i <= 240; i++) {
    const t = i / 240 * Math.PI * 2, r = R * (0.83 + 0.17 * Math.abs(Math.cos(3 * t)));
    const x = 100 + r * Math.cos(t + rot), y = 100 + r * Math.sin(t + rot);
    d += (i ? "L" : "M") + x.toFixed(1) + " " + y.toFixed(1);
  }
  return d + "Z";
}
const LAYERS = [[97, "#d6982c", 0], [81, "#e2ab43", .1], [65, "#ecbf5e", .2], [49, "#f4d488", .3], [33, "#fbe8b6", .4]];
const FLOWER = `<svg viewBox="0 0 200 200">${LAYERS.map(([r, c, a]) => `<path d="${lobes(r, -Math.PI / 2 + a)}" fill="${c}"/>`).join("")}</svg>`;
const RC = 2 * Math.PI * 146;
const flowerHTML = (size, n) => `<div class="flw" style="--s:${size}px"><svg class="ringsv" viewBox="0 0 300 300"><circle class="rb" cx="150" cy="150" r="146"/><circle class="ra" id="ra" cx="150" cy="150" r="146" stroke-dasharray="${RC.toFixed(1)}" stroke-dashoffset="${RC.toFixed(1)}"/></svg><div class="fl" id="fl">${FLOWER}</div><b class="fn" id="fn">${n}</b></div>`;
function grow(scale, secs) { const f = $("#fl"); if (!f) return; if (reduce) { f.style.transform = "scale(.9)"; return; } f.style.transitionDuration = secs + "s"; f.style.transform = `scale(${scale})`; }
const ring = k => { const r = $("#ra"); if (r) r.setAttribute("stroke-dashoffset", (RC * (1 - k)).toFixed(1)); };

// ---------- a jar on its own, with the dewdrops of today's pauses ----------
const SPOTS = [[40, 33], [59, 29], [35, 47], [63, 44], [47, 24], [56, 53]];
const dews = (n, fresh) => SPOTS.slice(0, n).map(([x, y], i) => `<i class="dew ${fresh && i === n - 1 ? "new" : ""}" style="left:${x}%;top:${y}%;--d:${i * 1.3}s"></i>`).join("")
  + (fresh ? `<i class="ripple" style="left:${SPOTS[n - 1][0]}%;top:${SPOTS[n - 1][1]}%"></i>` : "");
const jar = (art, n, fresh) => `<div class="endjar"><img src="${glass(art)}" alt="">${dews(n, fresh)}</div>`;
const fmtT = s => s >= 60 ? `${Math.floor(s / 60)}<span>m</span>${s % 60}<span>s</span>` : `${s}<span>s</span>`;

// ---------- Today, cut down to what these moments need (same parts as day1.html) ----------
function todayV(m) {
  const cr = m === "cracked", se = m === "sealed", d1 = m === "d1";
  const art = cr ? "cracked" : se ? "gold" : d1 ? "seed" : "sapling";
  const chip = cr ? '<span class="chip warn"><i><s></s><s></s><s></s></i>Cracked 21:14</span>' : '<span class="chip"><i><s></s><s></s><s></s></i>Closed</span>';
  const count = cr ? `<div class="n seal" id="seal">${Math.floor(S.left / 60)}<span>m</span>${String(S.left % 60).padStart(2, "0")}<span>s</span></div><p>left to seal the crack. Your 12 days stay.</p>`
    : d1 ? '<div class="n"><b class="roll" style="font-weight:300"><i>1</i></b><span>m</span></div><p>since you planted your seed</p>'
    : `<div class="n">12<span>d</span>13<span>h</span>03<span>m</span></div><p>${se ? "clean. Sealed with gold at 21:19" : "clean, since 14 November"}</p>`;
  const plaque = cr ? "Cracked at 21:14" : d1 ? "Seed · 1 of 7" : se ? "Sealed with gold" : "Young plant";
  const next = cr ? "" : d1 ? "Planted. <b>8 m</b> more to Sprout" : "2 h 20 m more to Bud";
  const shelf = `<div class="shelf">${[["pause", "Breathe"], ["target", "Focus"], ["notebook", "Notes"], ["apps", "More"]].map(([i, l]) => `<button data-act="${l === "Breathe" ? "breathe" : l === "Focus" ? "focus" : "soon"}"><img src="${ic(i)}" alt=""><span>${l}</span></button>`).join("")}</div>`;
  const slab = (i, b, s, act = "") => `<button class="slab" data-act="${act}"><img src="${ic(i)}" alt=""><div><b>${b}</b><small>${s}</small></div>${act ? '<i class="chev"></i>' : ""}</button>`;
  const below = cr ? slab("lifebuoy", "Nothing is lost", "A breath within 10 minutes fills the crack with gold.", "seal") + slab("notebook", "What led here?", "One private line makes the next time easier.", "soon")
    : d1 ? '<div class="slab okline"><img src="' + ic("shield") + '" alt=""><div><b>Your glass is closed</b><small>Adult content stays out, in every browser</small></div></div>' + slab("tree", "Tonight this becomes your first tree", "Come back tomorrow morning to water it")
    : slab("drop", "52 minutes given back yesterday", "Tap to water your plant", "soon");
  const nd = cr || d1 ? 0 : S.dew;
  const bokeh = [[40, 200, 46, 0], [330, 120, 30, 3], [300, 430, 58, 6], [20, 470, 36, 9]].map(([x, y, r, d]) => `<i class="bokeh" style="left:${x}px;top:${y}px;width:${r}px;height:${r}px;animation-delay:-${d}s"></i>`).join("");
  return `${status}<div class="screen" id="sc">
    <div class="room"><div class="roomlight"></div><div class="halo"></div><div class="cone"></div>
      <div class="ledge"><b class="prog" style="width:${cr ? 0 : d1 ? 14 : 80}%"></b><span class="plaque">${plaque}</span></div><div class="pool"></div>
      <div class="jarwrap" id="jw"><div class="tilt"><img class="refl" src="${glass(art)}" alt=""><img class="jar base" src="${glass(art)}" alt=""><img class="jar leaf ${cr ? "still" : ""}" src="${glass(art)}" alt=""><i class="glint"></i>${SPOTS.slice(0, nd).map(([x, y], i) => `<i class="dew" style="left:${x}%;top:${y}%;--d:${i * 1.3}s"></i>`).join("")}</div></div>
      ${bokeh}<div class="toprow"><span class="date">${d1 ? "Friday 27 November" : "Thursday 26 November"}</span>${chip}</div><div class="count top">${count}</div></div>
    <div class="fold">${next ? `<p class="next">${next}</p>` : ""}${cr ? "" : shelf}</div>
    ${below}
  </div>
  <div class="dock"><button class="gold ${cr ? "seal" : ""}" data-act="${cr ? "seal" : "breathe"}"><img src="${ic(cr ? "pause" : "lifebuoy")}" alt="">${cr ? "Breathe to seal it" : "Help now"}</button><button class="textlink" data-act="soon">I had a hard moment</button></div>
  ${tabs("today")}`;
}

// ---------- the first run frame ----------
const CH = ["You", "The problem", "The solution", "Your plan"], PL = ["seed", "seed", "sapling", "sapling"];
const cbar = (c, k) => `<div class="topfade"></div><div class="cbar"><button data-act="soon" aria-label="Back">‹</button><div class="segs">${CH.map((_, i) => `<i><u style="width:${i < c ? 100 : i === c ? k : 0}%"></u></i>`).join("")}</div><img src="${glass(PL[c])}" alt=""></div><span class="cname">${CH[c]}</span>`;

// ---------- the trick cards ----------
const TRICKS = [
  ["infinity", "Endless scroll", "Scroll to the end of this feed.", "A book has chapters and a show ends. A feed has no bottom, so the moment you'd normally stop never comes."],
  ["slot", "Variable rewards", "Pull to refresh, a few times.", "Most videos are fine, and now and then one is great. Not knowing when the next good one comes keeps your thumb moving, the way a slot machine does."],
  ["appplay", "Autoplay", "Do nothing. Just watch.", "The next video starts on its own. Stopping takes a decision; carrying on takes nothing."],
  ["bell", "Notifications", "You put the phone down. Wait a moment.", "A buzz pulls you back just as you'd moved on, and a quick look rarely stays quick."]
];

// ---------- the states ----------
const V = {
  closed: { g: "A", n: "1 · A closed page", real: ["and-moments", 0, 6],
    note: ["<b>Their own reason sits under the title,</b> in their words. Today the page shows a count of tries.", "<b>“You closed adult sites on 14 November”:</b> a choice they made, not a rule done to them.", "<b>Gold: Breathe for a minute.</b> Stone: Back to where I was. No word of blame.", "Breathe from here ends with the crack already sealed."],
    r: () => closedV() },
  closedNo: { g: "A", n: "1 · …no reason written", real: ["and-moments", 0, 6],
    note: ["<b>No reason yet: a quiet “Write your reason” link,</b> never an empty card.", "Write one and the page shows it at once, and from then on.", "It stays on this phone."],
    r: () => closedV(true) },
  cracked: { g: "A", n: "1 · Then: Today, cracked", real: ["and-moments", 5, 6], cls: "cracked",
    note: ["<b>The follow-up on Today:</b> the glass is cracked and the lamp turns amber.", "<b>The count is the time left to seal it,</b> ten minutes. The 12 days stay.", "<b>Breathe to seal it:</b> the crack fills with gold. That is the win."],
    r: () => todayV("cracked"), init: () => every(() => { if (S.left > 0) S.left--; const n = $("#seal"); if (n) n.innerHTML = `${Math.floor(S.left / 60)}<span>m</span>${String(S.left % 60).padStart(2, "0")}<span>s</span>`; }, 1000) },
  breathe: { g: "A", n: "2 · Breathe", real: ["and-moments", 1, 6],
    note: ["<b>The flower is the app's own:</b> five solid gold layers, the ring, Sigh and Even 4·6, the three small steps. Unchanged.", "<b>New is “It passed”,</b> a stone button under the flower for when the urge has gone before the five breaths end.", "Five breaths take about 50 seconds."],
    r: () => breatheV(), init: () => runBreath() },
  breatheEnd: { g: "A", n: "2 · …the end: It passed", real: null,
    note: ["<b>A new ending.</b> Today the breath just closes.", "<b>“It passed.”</b> with how long it took: the real time from the first breath.", "<b>“That is 3 today”</b>: today's count of breaths taken.", "<b>A new dewdrop lands on the jar</b>, the same drop Today shows for each pause.", "One gold button: Back to my day."],
    r: () => breatheEndV() },
  pause: { g: "A", n: "3 · Pause before an app", real: ["and-moments", 2, 6],
    note: ["<b>Same flower, counting down</b> 10 seconds of breath.", "<b>Gold: I don't need it,</b> lit from the start. Grey: Open for 5 minutes, after the count.", "<b>The line under the title changes each time:</b> a short quote, their own reason, or their own number. Switch it in the panel.", "A neutral letter tile stands for the app. No logos."],
    r: () => pauseV(), init: () => runPause() },
  pauseEnd: { g: "A", n: "3 · …walked away", real: null,
    note: ["<b>“You walked away. 5 today.”</b> The count is the app's own “closed instead” number.", "The jar gets a dewdrop for the pause.", "<b>Each time you walk away, the habit gets weaker:</b> the app's own line, kept."],
    r: () => pauseEndV() },
  focusEnd: { g: "A", n: "4 · Focus ends", real: ["and-moments", 4, 6],
    note: ["<b>The tree is planted on the painted hill</b> in front of them, beside the dimmed trees already in their wood.", "<b>“50 minutes. One tree.”</b>", "<b>One question: How did it feel?</b> Three plain answers, or skip. Then one gold button."],
    r: () => focusEndV() },
  welcome: { g: "B", n: "5 · Welcome", real: ["setup-a", 0, 8],
    note: ["<b>One gold button: Set it up · 4 min.</b>", "<b>One quiet link: I have 1 minute.</b> It is the old Quick start, inside.", "<b>Gone from this screen:</b> Skip for now and Preview an app pause. The preview is a step in chapter one anyway.", "The three promises and the privacy line are the app's own words."],
    r: () => welcomeV() },
  tricks: { g: "B", n: "6 · Four tricks, one at a time", real: ["setup-b", 4, 8],
    note: ["<b>One trick on screen at a time,</b> each with something to do: scroll, pull, wait, get buzzed.", "<b>The app's own explanation appears after the try,</b> so it is read when it means something.", "<b>Next is lit when all four are felt.</b> The app's closing line ends the page.", "This breaks the run of reading screens in chapter two."],
    r: () => tricksV(), init: () => playTrick() },
  light: { g: "B", n: "7 · Little history", real: ["setup-b", 2, 8],
    note: ["<b>Under 20 minutes a day of history: say so plainly.</b> “Your feeds take 8 minutes a day. That is already light.”", "<b>No year of dots,</b> no “0 days”, no “1 days”.", "<b>“Not a usual week?”</b> A slider for their own guess. The sum then says it is their guess.", "The button changes to match."],
    r: () => lightV(), init: () => initLight() },
  plus: { g: "B", n: "8 · The end: Plus first", real: ["setup-d", 7, 8],
    note: ["<b>The Plus offer moves before the pledge.</b> Today it is the last screen.", "<b>The number is their own:</b> 2 h 42 a day of feeds is 41 days a year.", "Both buttons lead on to the pledge. Adult blocking and Breathe stay free.", "Price as approved on 25 November: €29.99 a year."],
    r: () => plusV() },
  pledge: { g: "B", n: "8 · …then the pledge", real: ["setup-d", 5, 8],
    note: ["<b>The pledge comes after the offer,</b> so the last thing they do is plant.", "<b>The hand shows once, here only:</b> holding is not a plain tap.", "Let go early and the ring runs back. Nothing is lost."],
    r: () => pledgeV(), init: () => initHold() },
  plant: { g: "B", n: "8 · …the seed goes in", real: null,
    note: ["<b>The seed falls into the earth, the glass comes down,</b> the seed shows under it.", "Then Today opens on its own."],
    r: () => plantV(), init: () => later(() => go("today1"), reduce ? 1600 : 4200) },
  today1: { g: "B", n: "8 · …Today, lamp on", real: ["setup-d", 6, 8], cls: "d1 d2 enter",
    note: ["<b>Today opens with the lamp coming on:</b> the light flickers up, the jar appears, then the words and the tools.", "<b>The run ends here, on the plant.</b> No price after it.", "“Almost set” and its test move before the Plus offer."],
    r: () => todayV("d1") }
};

function closedV(noReason) {
  const why = noReason && !S.wrote ? `<button class="writewhy" data-act="why">Write your reason</button>`
    : `<div class="reasonc"><small>Your reason</small><p>“${noReason ? S.wrote : S.reason}”</p></div>`;
  return `${status}<div class="mo blk2"><div class="brelight"></div>
    <div class="sring small"><svg viewBox="0 0 220 220"><circle class="on" cx="110" cy="110" r="96" stroke-dasharray="603 0"/></svg><img src="${ic("shield")}" alt=""></div>
    <div><h2>This page was closed.</h2><p class="lead">You closed adult sites on 14 November.</p></div>
    ${why}
    <div class="btns" style="margin-top:8px"><button class="gold" data-act="seal">Breathe for a minute</button><button class="stone" data-act="backTo">Back to where I was</button></div>
    <p class="priv2">Private. No one sees this, and your count stays.</p></div>`;
}
function breatheV() {
  return `${status}<div class="mo brw"><div class="brelight"></div>
    <div class="brtop"><button class="xbtn" data-act="close" aria-label="Close"></button><div class="bseg"><button class="${S.even ? "" : "on"}" data-act="sigh">Sigh</button><button class="${S.even ? "on" : ""}" data-act="even">Even 4·6</button></div></div>
    ${flowerHTML(270, 3)}
    <div><h2 class="bph" id="bph">Breathe in</h2><p class="bsub" id="bsub"></p><div class="pills" id="pills"></div><p class="bcount" id="bn">Breath 1 of 5</p></div>
    <button class="stone" data-act="passed">It passed</button></div>`;
}
function runBreath() {
  const P = S.even ? [["in", "Breathe in", "Slow, through the nose", 4, 1], ["out", "Breathe out", "Let it go, slowly", 6, .62]]
    : [["in", "Breathe in", "Fill up, through the nose", 3, 1], ["top up", "Top up", "One more small breath in", 1, 1.07], ["slowly out", "Slowly out…", "Let it all go, longer than the breath in", 6, .62]];
  const per = P.reduce((a, p) => a + p[3], 0), total = per * 5;
  $("#pills").innerHTML = P.map(p => `<span>${p[0]}</span>`).join("");
  S.bStart = Date.now();
  let t = 0;
  const at = t => { let s = t % per, k = 0; while (s >= P[k][3]) { s -= P[k][3]; k++; } return [k, P[k][3] - s, Math.floor(t / per) + 1, s === 0]; };
  const paint = () => {
    const [k, left, n, start] = at(t), p = P[k];
    $("#fn").textContent = left; $("#bn").textContent = `Breath ${n} of 5`;
    if (start) { $("#bph").textContent = p[1]; $("#bsub").textContent = p[2]; phone.querySelectorAll("#pills span").forEach((x, i) => x.classList.toggle("on", i === k)); grow(p[4], p[3]); }
    ring(t / total);
  };
  later(paint, 60);
  every(() => { t++; if (t >= total) { ring(1); stop(); later(() => go("breatheEnd", { secs: Math.round((Date.now() - S.bStart) / 1000) }), 700); return; } paint(); }, 1000);
}
function breatheEndV() {
  const secs = S.secs || 72, seal = S.ctx === "seal";
  S.dew = Math.min(6, Math.max(S.dew, 2) + 1);
  return `${status}<div class="mo win"><div class="brelight"></div>
    ${jar(seal ? "gold" : "sapling", 3, true)}
    <h2 class="endt">It passed.</h2>
    <div class="took">${fmtT(secs)}</div>
    <p class="lead" style="margin-top:-10px">${seal ? "The crack is sealed with gold. Nothing was lost." : "From the first breath to now."}</p>
    <p class="tday">That is 3 today</p>
    <button class="gold" data-act="${seal ? "toSealed" : "toToday"}" style="margin-top:6px">Back to my day</button></div>`;
}
function pauseV() {
  const line = S.pv === "quote" ? `<q>“My experience is what I agree to attend to.”</q><cite>William James, The Principles of Psychology, 1890</cite>`
    : S.pv === "reason" ? `<small>Your reason</small><q>“${S.reason}”</q>`
    : `<p class="num">You opened it <b>6 times</b> today.</p><small>You closed it instead 4 times.</small>`;
  return `${status}<div class="mo pse2"><div class="brelight"></div>
    <div class="approw"><span class="lt2">I</span>Instagram</div>
    <h2>Take a breath first</h2>
    ${flowerHTML(220, 10)}
    <p class="phase2" id="ph2">Breathe in</p>
    <div class="pline">${line}</div>
    <div class="btns"><button class="gold" data-act="walk">I don't need it</button><button class="stone" data-act="open5" id="o5" disabled>Open in 10 seconds</button></div></div>`;
}
function runPause() {
  let t = 0;
  const step = () => {
    const left = 10 - t, inn = t < 4;
    $("#fn").textContent = left > 0 ? left : ""; ring(t / 10);
    if (t === 0) { $("#ph2").textContent = "Breathe in"; grow(1, 4); }
    if (t === 4) { $("#ph2").textContent = "Breathe out"; grow(.62, 6); }
    const o = $("#o5"); if (o) { o.textContent = left > 0 ? `Open in ${left} seconds` : "Open for 5 minutes"; o.disabled = left > 0; }
    if (!inn && left <= 0) { $("#ph2").textContent = "Your choice"; }
  };
  later(step, 60);
  every(() => { t++; if (t > 10) return stop(); step(); }, 1000);
}
function pauseEndV() {
  return `${status}<div class="mo win"><div class="brelight"></div>
    ${jar("sapling", 3, true)}
    <h2 class="endt">You walked away.</h2>
    <div class="took">5<span>today</span></div>
    <p class="lead" style="margin-top:-6px">Each time you walk away, the habit gets weaker.</p>
    <button class="gold" data-act="toToday" style="margin-top:10px">Back to my day</button></div>`;
}
function focusEndV() {
  const H = 432;   // the hill picture at 540 px wide
  const old = [["pine", 37, 41, 30], ["oak", 63, 42, 32], ["olive", 27, 50, 38], ["maple", 72, 52, 40], ["cherry", 20, 62, 46], ["sapling", 81, 64, 40]];
  const trees = old.map(([k, x, y, s]) => `<img class="old" src="${tree(k)}" style="left:calc(50% - 270px + ${x * 5.4}px);top:${y / 100 * H}px;width:${s}px" alt="">`).join("");
  const after = feelBlock();
  return `${status}<div class="mo fend"><div class="fhill"><img class="hill" src="${tree("hill")}" alt="">${trees}<i class="soil"></i><img class="newt" src="${tree("oak")}" alt=""><span class="tag">Focus · 10:41</span></div>
    <div class="ftext"><p class="up">Focus is over</p><h2>50 minutes. One tree.</h2><p class="lead">Planted in your wood, in front of the others.</p></div>
    ${after}</div>`;
}
const feelBlock = () => S.feel != null
  ? `<div class="fdone"><p>${["Easy. Kept with this tree.", "Some pull. Kept with this tree.", "Hard, and you stayed. Kept with this tree."][S.feel]}</p><button class="gold" data-act="toToday">Back to my day</button></div>`
  : `<div class="feel"><p>How did it feel?</p><div class="fch">${["Easy", "Some pull", "Hard"].map((t, k) => `<button data-act="feel" data-k="${k}">${t}</button>`).join("")}</div><button class="textlink" data-act="feelSkip">Skip</button></div>`;
function welcomeV() {
  return `${status}<div class="pg nobar wel"><div class="hero"><img src="${glass("sapling")}" alt=""></div>
    <p class="eb c">Unrot · blocks brainrot, not your phone</p>
    <h1 class="t c">Make your phone boring again.</h1>
    <p class="sub c">Feeds that never end get a stop. Everything useful keeps working.</p>
    <div class="rows3">${[["phone", "Short videos closed", "Shorts, Reels and For You"], ["pause", "A breath before the apps you pick", "You still decide"], ["shield", "Adult content blocked", "In every browser"]].map(([i, b, s]) => `<div><img src="${ic(i)}" alt=""><p><b>${b}</b><span>${s}</span></p></div>`).join("")}</div>
    <p class="priv3">Your rules and activity stay on this phone. No account.</p></div>
    <div class="stick"><button class="gold" data-act="setup">Set it up · 4 min</button><button class="textlink" data-act="quick">I have 1 minute</button></div>`;
}
function tricksV() {
  const all = S.tdone.length === 4, k = S.tk, [i, name, prompt, read] = TRICKS[k], did = S.tdone.includes(k);
  return `${status}${cbar(1, 60)}<div class="pg">
    <p class="eb">Why it's hard</p><h1 class="t">Feeds use <em>four tricks.</em></h1><p class="sub">One at a time. Try each one; it takes a few seconds.</p>
    <div class="tdots">${["No end", "Maybe next", "Autoplay", "The buzz"].map((x, n) => `<button data-act="tdot" data-k="${n}" class="${S.tdone.includes(n) ? "done" : ""} ${n === k ? "on" : ""}"><i></i>${x}</button>`).join("")}</div>
    <div class="tcard" id="tcard"><div class="thead"><img src="${ic(i)}" alt=""><div><small>Trick ${k + 1} of 4</small><b>${name}</b></div></div>
      <div class="tplay" id="tp"></div><p class="tsay" id="tsay">${prompt}</p>
      ${did ? `<p class="tread">${read}</p>${k < 3 && !all ? `<button class="tnext" data-act="tnext">Next trick</button>` : ""}` : ""}</div>
    ${all ? `<p class="tend">None of this means something is wrong with you. <em>It's design, and design can be answered.</em></p>` : ""}
  </div><div class="stick"><button class="gold" data-act="soon" ${all ? "" : "disabled"}>I felt every one</button>${all ? "" : `<small>${4 - S.tdone.length} left to try</small>`}</div>`;
}
function trickDone(k, line) {
  const say = $("#tsay"); if (say) say.textContent = line;
  if (S.tdone.includes(k)) return;
  S.tdone.push(k);
  // the card stays as it is; the app's own explanation is added under the try
  later(() => {
    const all = S.tdone.length === 4, card = $("#tcard"); if (!card || S.tk !== k) return;
    card.insertAdjacentHTML("beforeend", `<p class="tread">${TRICKS[k][3]}</p>${!all ? `<button class="tnext" data-act="tnext">Next trick</button>` : ""}`);
    phone.querySelector(`.tdots [data-k="${k}"]`)?.classList.add("done");
    if (all) card.insertAdjacentHTML("afterend", `<p class="tend">None of this means something is wrong with you. <em>It's design, and design can be answered.</em></p>`);
    const g = $(".stick .gold"), sm = $(".stick small"); if (all) { g.disabled = false; sm?.remove(); } else if (sm) sm.textContent = `${4 - S.tdone.length} left to try`;
    const pg = $(".pg"); pg?.scrollTo({ top: pg.scrollHeight, behavior: reduce ? "auto" : "smooth" });
  }, 700);
}
function paintTricks() { stop(); phone.innerHTML = tricksV() + grain; playTrick(); }
function playTrick() {
  const k = S.tk, tp = $("#tp"); if (!tp) return;
  const did = S.tdone.includes(k);
  if (k === 0) {
    let pos = 0; tp.innerHTML = `<div class="tfeed" id="tf"></div><span class="tchip" id="tch">Post 1</span>`;
    const move = d => { pos += d; $("#tf").style.backgroundPositionY = -pos + "px"; const n = Math.floor(pos / 80) + 1; $("#tch").textContent = "Post " + n; if (n > 7) trickDone(0, "Post " + n + ". There is no last post."); };
    tp.onwheel = e => { e.preventDefault(); move(Math.min(80, Math.abs(e.deltaY))); };
    let y0 = null; tp.onpointerdown = e => { y0 = e.clientY; }; tp.onpointermove = e => { if (y0 !== null) { move(Math.abs(y0 - e.clientY)); y0 = e.clientY; } };
    tp.onpointerup = () => { y0 = null; move(80); };
  }
  if (k === 1) {
    let pulls = 0; tp.innerHTML = `<div class="treels"><i></i><i></i><i></i></div><button class="tbtn">Pull to refresh</button>`;
    tp.onpointerup = () => { pulls++; const win = pulls === 3 || pulls % 4 === 0;
      tp.querySelectorAll(".treels i").forEach((r, n) => { r.className = "spin"; r.innerHTML = ""; later(() => { r.className = ""; r.innerHTML = `<img src="${ic(win ? "heart" : ["news", "chat", "frame"][n])}" alt="">`; }, 600 + n * 140); });
      later(() => { if (win) trickDone(1, "That one was good. Not every time, so you pull again."); else $("#tsay").textContent = "Nothing much. Pull again?"; }, 1100); };
  }
  if (k === 2) {
    let v = 1, c = 3; tp.innerHTML = `<div class="tauto"><b id="an">3</b><small id="av">Video 1 ends in</small></div>`;
    every(() => { c--; if (c < 0) { c = 3; v++; $("#av").textContent = `Video ${v} started on its own`; if (v === 2) trickDone(2, "You did nothing, and the next one began."); } else if (v > 1) $("#av").textContent = `Video ${v} ends in`; $("#an").textContent = c; }, 900);
  }
  if (k === 3) {
    tp.innerHTML = `<div class="tcalm"><img src="${ic("book")}" alt="">Reading, phone face down</div><div class="tban" id="tb"><img src="${ic("chat")}" alt=""><p><b>Someone you follow posted</b><span>Tap to see</span></p></div>`;
    later(() => { $("#tb")?.classList.add("in"); $("#tsay").textContent = "Bzz. Tap it."; }, did ? 300 : 1400);
    tp.onpointerup = () => { if (!$("#tb")?.classList.contains("in")) return; tp.innerHTML = `<div class="tfeed" style="animation:none"></div><span class="tchip">A quick look · 14 minutes</span>`; trickDone(3, "You were reading a minute ago."); };
  }
}
function lightV() {
  const days = [9, 6, 11, 4, 8, 12, 6], L = ["F", "S", "S", "M", "T", "W", "T"];
  return `${status}${cbar(1, 20)}<div class="pg light">
    <p class="eb">What it adds up to</p>
    <h1 class="t">Your feeds take 8 minutes a day. <em>That is already light.</em></h1>
    <p class="sub">From Android's own screen time, the last 7 days.</p>
    <div class="measured"><div><b>8 m</b><small>a day in feeds</small></div><div><b>3</b><small>opens a day</small></div><div><b>4 min</b><small>longest look</small></div></div>
    <div class="wk7"><div class="bars">${days.map((m, i) => `<i style="height:${m * 4.5}px;animation-delay:${.2 + i * .05}s"></i>`).join("")}</div><div class="lbl">${L.map(l => `<span>${l}</span>`).join("")}</div></div>
    <p class="yr">At this pace that is <b>about 2 days a year.</b> Unrot can help keep it there.</p>
    <div class="usual"><h3>Not a usual week?</h3><p>If you were away or busy, slide to a normal day. We will use your guess, and say so.</p>
      <input type="range" id="rg" min="8" max="240" step="1" value="${S.guess || 8}" aria-label="A usual day in feeds"><div class="ticks"><span>8 m</span><span>1 h</span><span>2 h</span><span>3 h</span><span>4 h</span></div>
      <p class="guess" id="gs"></p></div>
  </div><div class="stick"><button class="gold" id="lgo" data-act="soon">That's me · Next</button></div>`;
}
const hmin = m => m < 60 ? `${m} m` : `${Math.floor(m / 60)} h${m % 60 ? " " + String(m % 60).padStart(2, "0") : ""}`;
function initLight() {
  const r = $("#rg"), g = $("#gs"), b = $("#lgo");
  const upd = () => { const m = +r.value; r.style.setProperty("--f", ((m - 8) / 232 * 100) + "%");
    if (m <= 12) { S.guess = null; g.innerHTML = "Leave it here if this week was normal."; b.textContent = "That's me · Next"; return; }
    S.guess = m; const d = Math.round(m * 365 / 1440);
    g.innerHTML = `A usual day: <b>${hmin(m)}</b><i>your guess</i><br>That is about <b>${d} ${d === 1 ? "day" : "days"} a year</b>.`; b.textContent = "Use my guess · Next"; };
  r.oninput = upd; upd();
}
function plusV() {
  const rows = [["Adult content blocked", "ok", "ok"], ["Breathe, Help now, the glass", "ok", "ok"], ["The lock and quiet hours", "ok", "ok"], ["Rules for apps and feeds", "3", "All"], ["More kinds of tree", "–", "Soon"]];
  return `${status}${cbar(3, 90)}<div class="pg">
    <p class="eb">Optional · your plan is already live</p>
    <h1 class="t">Free keeps adult content out. <em>Plus gives you your time back.</em></h1>
    <div class="pdays" style="margin-top:16px"><b>41<span>days</span></b><p>That is what 2 h 42 a day of feeds adds up to in a year. Free gives you three rules against it. Plus gives you every rule you need.</p></div>
    <div class="ptab"><div class="h"><p></p><span>FREE</span><span class="g">PLUS</span></div>${rows.map(([t, f, p]) => `<div><p>${t}</p><span class="${f === "ok" ? "ok" : ""}">${f === "ok" ? "" : f}</span><span class="g ${p === "ok" ? "ok" : ""}">${p === "ok" ? "" : p}</span></div>`).join("")}</div>
  </div><div class="stick"><button class="gold" data-act="buy">Get Plus · €29.99 a year</button><button class="stone" data-act="free">Continue with Free</button><small>Cancel any time in Google Play. Blocking an app is always free.</small></div>`;
}
function pledgeV() {
  return `${status}${cbar(3, 100)}<div class="pg">
    <p class="eb">Your pledge</p><h1 class="t">Make it <em>yours.</em></h1><p class="sub">Read these, then press and hold. A promise to yourself, kept on this phone. It locks nothing.</p>
    <div class="pledges">${["I'll pause before I scroll.", "I'll keep adult content behind glass.", "I'll be kind to myself on hard days."].map(t => `<div><i></i>${t}</div>`).join("")}</div>
    <div class="holdw"><div class="holdb2" id="hb"><svg viewBox="0 0 170 170"><circle class="a" cx="85" cy="85" r="81"/><circle class="b" cx="85" cy="85" r="81"/></svg><div class="core">Hold to plant<br>your seed</div></div>
      <span class="hnd2" id="hand" style="left:56%;top:96px"><i></i><img src="${ic("point")}" alt=""></span></div>
  </div><div class="stick"><button class="textlink" data-act="skipPlant">Skip, I'll just start</button></div>`;
}
function initHold() {
  const hb = $("#hb"); let t;
  const up = () => { clearTimeout(t); hb.classList.remove("down"); };
  hb.onpointerdown = e => { e.preventDefault(); $("#hand")?.remove(); hb.classList.add("down"); t = setTimeout(() => go("plant"), 1600); T.push(t); };
  hb.onpointerup = up; hb.onpointerleave = up; hb.onpointercancel = up;
}
function plantV() {
  return `${status}<div class="mo plant"><div class="brelight"></div>
    <div class="pjar"><img class="jb" src="${glass("base")}" alt=""><img class="js" src="${glass("seed")}" alt=""><img class="jd" src="${glass("dome")}" alt=""><i class="sd"></i></div>
    <h2>Planted.</h2><p class="lead">Your glass is closed. It grows with every minute you take back.</p></div>`;
}

// ---------- moving between states ----------
function go(key, opt = {}) {
  stop();
  Object.assign(S, opt);
  if (key === "cracked" && !opt.keepLeft) S.left = 600;
  if (key === "focusEnd" && !opt.keepFeel) S.feel = null;
  if (key === "tricks" && opt.fresh) { S.tk = 0; S.tdone = []; }
  if (key === "closedNo" && opt.fresh) S.wrote = "";
  S.view = key;
  const v = V[key];
  phone.className = "phone home big " + (v.cls || "") + (v.g === "B" && !["today1"].includes(key) ? " ob" : "");
  phone.innerHTML = v.r() + grain;
  if ((v.cls || "").includes("enter")) later(() => phone.classList.remove("enter"), 2600);
  v.init?.();
  side();
}
V.sealed = { g: "A", n: "1 · …sealed", real: null, cls: "sealed enter", note: ["<b>Sealed with gold.</b> The seam stays as a mark of something overcome.", "The 12 days never stopped."], r: () => todayV("sealed") };
V.today = { g: "A", n: "Today", real: ["a-today", 0, 1], cls: "enter", note: ["Today, as in the first-day prototype. The moments open from here: Breathe on the shelf, Help now."], r: () => todayV("d12") };

const acts = {
  seal() { S.ctx = "seal"; go("breathe"); },
  backTo() { toast("Later, when Unrot is opened"); later(() => go("cracked"), 1200); },
  why() {
    phone.insertAdjacentHTML("beforeend", `<div class="layer scrim" data-act="shut"><div class="sheet"><h2>Why are you doing this?</h2><p>In your own words. It shows here and before a feed opens. It stays on this phone.</p>
      <textarea id="why" rows="2" placeholder="I want my evenings back for…"></textarea><button class="gold" data-act="saveWhy">Keep this line</button></div></div>`);
    later(() => $("#why")?.focus(), 350);
  },
  saveWhy() { const v = $("#why").value.trim(); if (!v) return toast("One line is enough"); S.wrote = v; go("closedNo"); toast("Kept. You will see it when it is hard."); },
  shut(e) { if (!e.target.closest(".sheet")) phone.querySelector(".layer")?.remove(); },
  close() { S.ctx = ""; go("today"); },
  sigh() { S.even = false; go("breathe"); }, even() { S.even = true; go("breathe"); },
  passed() { go("breatheEnd", { secs: Math.max(1, Math.round((Date.now() - S.bStart) / 1000)) }); },
  breathe() { S.ctx = ""; go("breathe"); },
  focus: () => toast("Focus opens here"),
  toToday() { S.ctx = ""; go("today"); }, toSealed() { S.ctx = ""; go("sealed"); },
  walk() { go("pauseEnd"); },
  open5() { toast("Instagram is open for 5 minutes"); later(() => go("today"), 1400); },
  feel(e, a) { S.feel = +a.dataset.k; const f = $(".feel"); if (f) f.outerHTML = feelBlock(); },
  feelSkip() { go("today"); },
  setup: () => toast("Chapter one starts: You"),
  quick: () => toast("The 1-minute way: adult sites first"),
  tdot(e, a) { S.tk = +a.dataset.k; paintTricks(); },
  tnext() { S.tk = Math.min(3, S.tk + 1); paintTricks(); },
  buy: () => { toast("Google Play's own sheet opens"); later(() => go("pledge"), 1300); },
  free: () => go("pledge"),
  skipPlant: () => go("today1"),
  soon: () => toast("Not part of this prototype")
};
phone.addEventListener("click", e => {
  const a = e.target.closest("[data-act]");
  if (a && a.dataset.act) { e.stopPropagation(); acts[a.dataset.act]?.(e, a); return; }
  if (e.target.closest("[data-tab]")) toast("The tabs live in day1.html");
});

// ---------- the side panel ----------
const listA = ["closed", "closedNo", "cracked", "breathe", "breatheEnd", "pause", "pauseEnd", "focusEnd"], listB = ["welcome", "tricks", "light", "plus", "pledge", "plant", "today1"];
const pick = (el, list) => { el.innerHTML = list.map(k => `<button data-v="${k}">${V[k].n}</button>`).join(""); el.onclick = e => { const b = e.target.closest("button"); if (!b) return; const k = b.dataset.v;
  if (k === "breatheEnd") { S.ctx = ""; return go(k, { secs: 72 }); }
  if (k === "breathe") S.ctx = "";
  go(k, { fresh: true }); }; };
pick(document.getElementById("pickA"), listA); pick(document.getElementById("pickB"), listB);
document.getElementById("pv").onclick = e => { const b = e.target.closest("[data-pv]"); if (!b) return; S.pv = b.dataset.pv; go("pause"); };
function side() {
  const v = V[S.view];
  document.querySelectorAll("#pickA button, #pickB button").forEach(b => b.classList.toggle("on", b.dataset.v === S.view));
  document.querySelectorAll("#pv [data-pv]").forEach(b => b.classList.toggle("on", b.dataset.pv === S.pv));
  document.getElementById("pv").style.opacity = S.view === "pause" ? 1 : .5;
  document.getElementById("nh").textContent = v.n.replace(/^\d · (…)?/, "").replace(/^./, c => c.toUpperCase());
  document.getElementById("new").innerHTML = v.note.map(x => `<li>${x}</li>`).join("");
  showReal();
}
// The real app today, cut from the study's photo strips (one panel per state).
function showReal() {
  let box = document.getElementById("realbox");
  if (!S.now) { box?.remove(); return; }
  if (!box) { box = document.createElement("div"); box.id = "realbox"; box.className = "realbox"; phone.parentNode.appendChild(box); }
  const r = V[S.view].real;
  if (!r) { box.innerHTML = `<div class="realnone"><b>New screen</b><span>Nothing like it is in the app today.</span></div><small>The real app, 27 November</small>`; return; }
  const [f, i, n] = r, ar = f === "and-moments" ? 733 / (2028 / 6) : f === "a-today" ? 0 : 555 / (2064 / 8);
  const src = `../unrot-study-2026-11-27/img/${f}.jpg`;
  box.innerHTML = n === 1 ? `<img class="realshot2" src="${src}" alt="The real app today"><small>The real app, 27 November</small>`
    : `<div class="realshot2" role="img" aria-label="The real app today" style="height:${Math.round(300 * ar)}px;background-image:url(${src});background-size:${n * 100}% 100%;background-position:${i / (n - 1) * 100}% 0"></div><small>The real app, 27 November</small>`;
}
document.getElementById("now").onclick = e => { S.now = !S.now; e.currentTarget.classList.toggle("on", S.now); e.currentTarget.textContent = S.now ? "Hide the real app" : "Show the real app beside it"; showReal(); };

// the jar on Today leans a little toward the pointer, as in day1.html
phone.addEventListener("pointermove", e => { const r = phone.getBoundingClientRect(), x = (e.clientX - r.left) / r.width - .5, y = (e.clientY - r.top) / r.height - .5;
  phone.style.setProperty("--tx", (x * 9).toFixed(1) + "px"); phone.style.setProperty("--ty", (y * 6).toFixed(1) + "px"); phone.style.setProperty("--rz", (x * 1.6).toFixed(2) + "deg"); });
phone.addEventListener("pointerleave", () => { ["--tx", "--ty"].forEach(p => phone.style.setProperty(p, "0px")); phone.style.setProperty("--rz", "0deg"); });

go(new URLSearchParams(location.search).get("s") in V ? new URLSearchParams(location.search).get("s") : "closed");
