// Ahead of the hard hour, and a destination for the time. Mockup only. Uses ic(), glass(), tree(), tabs(), status from core.js.
const phone = document.getElementById("phone"), $ = id => document.getElementById(id);
const NOTES = {
  eve: ["<b>The app speaks first,</b> once, 15 to 20 minutes before the hour it has seen is your hardest.", "<b>It is on Today too,</b> not only in a notification, so it is there when you open the phone.", "It appears only when the phone has enough of your own pauses to know the hour. Otherwise nothing."],
  plan: ["<b>Your own numbers:</b> where your pauses fell over two weeks.", "<b>One gold choice:</b> close the feeds now, until morning. Two quiet ones: a breath, or your own “instead”.", "<b>“Not tonight”</b> is always there. No guilt, and it is not asked again that day."],
  quiet: ["<b>The lamp turns to moonlight</b> and the page says when it ends.", "<b>Planning the hour waters the plant:</b> it counts as one of the day's three acts."],
  passed: ["<b>The morning after says what happened:</b> the hour passed.", "A count of nights, never a streak that can be lost."],
  morning: ["<b>Yesterday's real gain,</b> and one question: what is today's time for?", "The choices are the “instead” ideas picked in setup, with their brass objects.", "It can be skipped. The plant is watered either way."],
  tagged: ["<b>Today's tree now has a purpose.</b> One line, in your words.", "At a pause or a closed page the app can say it back: “Tonight's time is for reading.”"],
  wood: ["<b>Tap a tree:</b> the day, the time it gave back, and what it was for.", "The wood becomes a record of what you did with your time, not only of what you avoided."],
  week: ["<b>The week in words:</b> where the time went.", "Only days that were given a purpose are counted. Nothing is guessed."]
};
const FOR = [["book", "Reading", "reading"], ["bed", "Sleep", "sleep"], ["shoe", "A walk", "a walk"], ["people", "Family", "family"], ["music", "Music", "music"]];
let S = { s: "eve", pick: 2 };

const room = (art, cls, count, sub, plaque, w) => `<div class="room"><div class="roomlight"></div><div class="halo"></div><div class="cone"></div>
  <div class="ledge"><b class="prog" style="width:${w}%"></b><span class="plaque">${plaque}</span></div><div class="pool"></div>
  <div class="jarwrap"><div class="tilt"><img class="refl" src="${glass(art)}" alt=""><img class="jar base" src="${glass(art)}" alt=""><img class="jar leaf" src="${glass(art)}" alt=""><i class="glint"></i></div></div>
  <div class="toprow"><span class="date">${cls === "morn" ? "Saturday 28 November" : "Friday 27 November"}</span><span class="chip"><i><s></s><s></s><s></s></i>Closed</span></div>
  <div class="count top"><div class="n">${count}</div><p>${sub}</p></div></div>`;
const shelf = `<div class="shelf">${[["pause", "Breathe"], ["target", "Focus"], ["notebook", "Notes"], ["apps", "More"]].map(([i, l]) => `<button><img src="${ic(i)}" alt=""><span>${l}</span></button>`).join("")}</div>`;
const dock = `<div class="dock"><button class="gold"><img src="${ic("lifebuoy")}" alt="">Help now</button><button class="textlink">I had a hard moment</button></div>`;
const n = (d, h, m) => `${d}<span>d</span>${h}<span>h</span>${m}<span>m</span>`;

function today(kind) {
  if (kind === "eve") return `${status}<div class="screen" id="sc">${room("sapling", "", n(12, 21, 10), "clean, since 14 November", "Young plant", 62)}
    <div class="fold"><p class="next"><b>1 h 10</b> more to Bud</p></div>
    <button class="hourcard" data-go="plan"><small>IN 20 MINUTES</small><b>Your hard hour starts at 22:30</b><span>Most of your pauses fall between 22:30 and 00:30.</span><em>Plan it</em></button>
    ${shelf}</div>${dock}${tabs("today")}<div class="grain"></div>`;
  if (kind === "quiet") return `${status}<div class="screen" id="sc">${room("sapling", "", n(12, 21, 14), "clean. Resting until 07:00", "Resting", 64)}
    <div class="fold"><p class="next"><b>1 h 05</b> more to Bud</p><p class="momentline">You planned your hard hour. +5 m of water.</p></div>
    <button class="slab"><img src="${ic("moon")}" alt=""><div><b>Quiet hours are on, from now</b><small>Feeds are closed until 07:00. Calls and messages still work.</small></div></button>
    ${shelf}</div>${dock}${tabs("today")}<div class="grain"></div>`;
  if (kind === "passed") return `${status}<div class="screen" id="sc">${room("sapling", "morn", n(13, 7, 2), "clean, since 14 November", "Young plant", 70)}
    <div class="fold"><p class="next"><b>50 m</b> more to Bud</p><p class="momentline">The hard hour passed. That is 3 nights you planned it.</p></div>
    <button class="slab"><img src="${ic("drop")}" alt=""><div><b>52 minutes given back yesterday</b><small>Tap to water your plant</small></div><i class="chev"></i></button>
    ${shelf}</div>${dock}${tabs("today")}<div class="grain"></div>`;
  const chosen = kind === "tagged";
  return `${status}<div class="screen" id="sc">${room("sapling", "morn", n(13, 7, 4), "clean, since 14 November", "Young plant", 72)}
    <div class="fold"><p class="next"><b>48 m</b> more to Bud</p>${chosen ? `<p class="fortag">Today's tree is for ${FOR[S.pick][2]}.</p>` : ""}</div>
    ${chosen ? `<button class="slab" data-go="morning"><img src="${ic(FOR[S.pick][0])}" alt=""><div><b>Today's time is for ${FOR[S.pick][2]}</b><small>Watered with yesterday's 52 minutes. Tap to change.</small></div></button>`
      : `<div class="askfor"><small>52 MINUTES GIVEN BACK YESTERDAY</small><p>What is <b>today's time</b> for?</p>
          <div class="chips">${FOR.map(([i, l], k) => `<button data-for="${k}"><img src="${ic(i)}" alt="">${l}</button>`).join("")}</div>
          <button class="skip" data-go="tagged-skip">Just water it</button></div>`}
    ${shelf}</div>${dock}${tabs("today")}<div class="grain"></div>`;
}
function plan() {
  const hot = h => h >= 22 || h < 1;
  const bars = [1, 0, 0, 0, 0, 0, 0, 1, 1, 0, 1, 0, 2, 1, 0, 1, 1, 2, 1, 2, 3, 4, 8, 9].map((v, h) => `<i class="${hot(h) ? "hot" : ""}" style="height:${8 + v * 10}%"></i>`).join("");
  return `<div class="layer plan"><div class="moonlight"></div><span class="eyebrow">22:10 · YOUR HARD HOUR STARTS AT 22:30</span>
    <h2>The next two hours are your hardest.</h2><p>9 of your last 14 pauses fell between 22:30 and 00:30. Choosing now is easier than choosing then.</p>
    <div class="hours">${bars}</div><div class="hticks"><span>0</span><span>6</span><span>12</span><span>18</span><span>24</span></div>
    <button class="opt main" data-go="quiet"><img src="${ic("moon")}" alt=""><div><b>Close the feeds now</b><small>Until 07:00. Calls and messages still work.</small></div></button>
    <button class="opt" data-go="quiet"><img src="${ic("pause")}" alt=""><div><b>Two minutes of breathing</b><small>Then decide</small></div></button>
    <button class="opt" data-go="quiet"><img src="${ic("book")}" alt=""><div><b>Ten pages instead</b><small>Your own idea, from setup</small></div></button>
    <button class="textlink" data-go="eve">Not tonight</button></div>`;
}
function wood(week) {
  const H = 520 * 864 / 1080;
  const spots = [["pine", 38, 37, 34, 1], ["oak", 62, 38, 36, 0], ["olive", 26, 44, 42, 2], ["oak", 74, 46, 44, 0], ["maple", 60, 52, 52, 3], ["pine", 33, 55, 56, 1], ["cherry", 78, 59, 58, 0], ["oak", 20, 63, 62, 2], ["lemon", 66, 68, 70, 0], ["sapling", 36, 72, 54, S.pick]];
  const trees = spots.map(([k, x, y, s, f], i) => `<img class="tr ${i === 8 ? "pick" : ""}" src="${tree(k)}" style="left:calc(50% - 260px + ${x * 5.2}px);top:${y / 100 * H}px;width:${s}px" alt="">`
    + (i === 8 || i === 4 ? `<span class="tag" style="left:calc(50% - 260px + ${x * 5.2}px);top:${y / 100 * H}px">${FOR[f][1]}</span>` : "")).join("");
  const went = [[0, 4], [1, 2], [2, 2], [3, 1]];
  return `${status}<div class="screen" id="sc"><div class="wood"><img class="hill" src="${tree("hill")}" alt="">${trees}<div class="ptitle">Your wood</div>
      <div class="over"><div class="big">9<span>h</span>40<span>m</span></div><p>given back in 13 days.</p></div></div>
    ${week ? `<div class="wentto"><h3>Your time went to <b>reading</b> most.</h3>
        ${went.map(([f, c]) => `<div class="row"><img src="${ic(FOR[f][0])}" alt=""><div><b>${FOR[f][1]}</b><i style="width:${c * 25}%"></i></div><em>${c} ${c === 1 ? "day" : "days"}</em></div>`).join("")}
        <p class="fine2">Counted from the days you gave a purpose: 9 of your 13.</p></div>`
      : `<div class="treeline"><b>Thursday 26 November.</b> 52 minutes given back. It was for <b>reading</b>.</div>
         <div class="treeline"><b>Sunday 22 November.</b> 1 h 11 given back. It was for <b>family</b>.</div>`}
  </div>${tabs("progress")}<div class="grain"></div>`;
}
function draw() {
  const s = S.s;
  // the smaller jar of the setup days, so the card that matters sits above Help now without a scroll
  phone.className = "phone home big " + (s === "quiet" ? "night d2" : s === "wood" || s === "week" ? "d12" : "d12 d2") + (s === "wood" || s === "week" ? " tab-progress" : " tab-today");
  phone.innerHTML = s === "plan" ? today("eve") + plan() : s === "wood" ? wood(false) : s === "week" ? wood(true) : today(s);
  $("notes").innerHTML = NOTES[s].map(x => `<li>${x}</li>`).join("");
  document.querySelectorAll(".modes button").forEach(b => b.classList.toggle("on", b.dataset.s === s));
}
document.querySelectorAll(".modes").forEach(m => m.addEventListener("click", e => { const b = e.target.closest("button"); if (b) { S.s = b.dataset.s; draw(); } }));
phone.addEventListener("click", e => {
  const f = e.target.closest("[data-for]"); if (f) { S.pick = +f.dataset.for; S.s = "tagged"; draw(); return; }
  const g = e.target.closest("[data-go]"); if (!g) return;
  S.s = g.dataset.go === "tagged-skip" ? "passed" : g.dataset.go; draw();
});
if (location.search.includes("s=")) S.s = new URLSearchParams(location.search).get("s");
draw();
