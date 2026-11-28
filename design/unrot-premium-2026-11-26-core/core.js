// Unrot core pages, premium pass 4. Mockup only.
const A = "../unrot-premium-2026-11-25/";
const ic = n => `${A}ic2/${n}.png`, tree = n => `${A}trees/${n}.webp`, glass = n => `${A}glass/${n}.webp`;

const G = {
  today: '<path d="M10.6 3.2a1.4 1.4 0 1 1 2.8 0v.5a6 6 0 0 1 4.6 5.8V17H6V9.500a6 6 0 0 1 4.600-5.800zM4.500 18.500h15V21h-15z"/>',
  shield: '<path d="M12 2.500l7.500 3v5.700c0 4.600-3.100 8.300-7.500 10.300-4.400-2-7.500-5.700-7.500-10.300V5.500z"/>',
  rules: '<path d="M6 2.500h12v3.200l-4.100 6.300 4.100 6.300v3.200H6v-3.200l4.100-6.300L6 5.700z"/>',
  progress: '<path d="M12 2a6.500 6.500 0 0 0-1.300 12.870V22h2.600v-7.130A6.500 6.500 0 0 0 12 2z"/>',
  you: '<circle cx="12" cy="7.500" r="4.500"/><path d="M3.500 21.500c0-4.700 3.800-7.500 8.500-7.500s8.500 2.800 8.500 7.500z"/>'
};
const tabs = on => `<nav class="tabs">${[["today", "Today"], ["shield", "Shield"], ["rules", "Rules"], ["progress", "Progress"], ["you", "You"]]
  .map(([k, l]) => `<button data-tab="${k}" class="${k === on ? "on" : ""}"><svg viewBox="0 0 24 24">${G[k]}</svg>${l}</button>`).join("")}</nav>`;
const status = '<div class="status"><span>9:41</span><b></b></div>';
const motes = [[150, 250, 0], [215, 210, 2.5], [180, 290, 5], [240, 270, 7], [130, 200, 3.7]]
  .map(([x, y, d]) => `<i class="mote" style="left:${x}px;top:${y}px;animation-delay:${d}s"></i>`).join("");

function today(day, st = {}) {
  const d12 = day === "12";
  const chip = d12
    ? '<span class="chip"><i><s></s><s></s><s></s></i>Closed</span>'
    : '<span class="chip warn"><i><s></s><s class="open"></s><s class="open"></s></i>2 open</span>';
  const count = d12
    ? '<div class="n">12<span>d</span>13<span>h</span>03<span>m</span></div><p>clean, since 14 November</p>'
    : '<div class="n">1<span>d</span>13<span>h</span>03<span>m</span></div><p>clean, since Wednesday</p>';
  const grow = d12
    ? `<div class="line"><b style="width:${st.watered ? 87 : 80}%"></b></div><p><span><b>Sapling</b></span><span>Young tree in ${st.watered ? "1 h 28 m" : "2 h 20 m"}</span></p>`
    : '<div class="line"><b style="width:6%"></b></div><p><span><b>Seed</b></span><span>Sprout after 5 minutes given back</span></p>';
  const slab = d12
    ? `<button class="slab" data-act="quiet"><img src="${ic("moon")}" alt=""><div><b>Quiet hours start at 22:00</b><small>Yesterday you walked away 4 times</small></div><i class="chev"></i></button>`
    : `<button class="slab" data-act="setup"><img src="${ic("shield")}" alt=""><div><b>Close the next pane</b><small>Filter websites, about a minute</small><span class="steps"><s class="d"></s><s></s><s></s></span></div><em>Continue</em></button>`;
  return `${status}<div class="screen">
    <div class="room"><div class="cone"></div><div class="ledge"></div><img class="jar" src="${glass(d12 ? "sapling" : "seed")}" alt="">${motes}
      <div class="toprow"><span class="date">Thursday 26 November</span>${chip}</div></div>
    <div class="count">${count}</div>
    ${d12 ? `<div class="grow">${grow}</div>` : `<div style="height:18px"></div>${slab}`}
    <div class="shelf">${[["pause", "Breathe"], ["target", "Focus"], ["notebook", "Notes"], ["apps", "More"]].map(([i, l]) => `<button data-act="${l.toLowerCase()}"><img src="${ic(i)}" alt=""><span>${l}</span></button>`).join("")}</div>
    ${d12 ? slab : `<div class="grow" style="margin-top:0;margin-bottom:16px">${grow}</div>`}
    <button class="slab" data-act="${d12 && !st.watered ? "water" : ""}"><img src="${ic("drop")}" alt=""><div><b>${!d12 ? "Your first day is being measured" : st.watered ? "Watered with 52 minutes" : "52 minutes given back yesterday"}</b><small>${!d12 ? "Tomorrow morning you water the plant with it" : st.watered ? "Come back tomorrow morning" : "Tap to water your plant"}</small></div>${d12 && !st.watered ? '<i class="chev"></i>' : ""}</button>
  </div>
  <div class="dock"><button class="gold" data-act="help"><img src="${ic("lifebuoy")}" alt="">Help now</button><button class="textlink" data-act="hard">I had a hard moment</button></div>
  ${tabs("today")}<div class="grain"></div>`;
}

function progress(day, st = {}) {
  const d12 = day === "12";
  // x%, y% of the hill picture (base of the trunk), size px
  const spots12 = [["pine", 38, 37, 34], ["oak", 62, 38, 36], ["olive", 26, 44, 42], ["oak", 74, 46, 44], ["soil", 45, 47, 30], ["maple", 60, 52, 52],
    ["pine", 33, 55, 56], ["cherry", 78, 59, 58], ["oak", 20, 63, 62], ["gold", 47, 64, 64], ["lemon", 66, 68, 70], ["sapling", 36, 72, 54]];
  const spots2 = [["oak", 40, 52, 60], ["sapling", 62, 60, 50]];
  const plots = [[26, 44], [74, 46], [60, 40], [33, 62], [78, 62], [48, 70], [20, 58]];
  const H = 520 * 864 / 1080;
  const spots = d12 ? spots12 : spots2;
  const trees = spots.map(([k, x, y, s], i) => `<img class="tr" src="${tree(k)}" style="left:calc(50% - 260px + ${x * 5.2}px);top:${y / 100 * H}px;width:${s}px;--o:${-i * .8}s" alt="">`).join("");
  const ghost = d12 ? "" : plots.map(([x, y]) => `<i class="plot" style="left:calc(50% - 260px + ${x * 5.2}px);top:${y / 100 * H}px"></i>`).join("");
  const flies = [[90, 150], [300, 120], [250, 230], [120, 260], [330, 280]].map(([x, y], i) => `<i class="fly" style="left:${x}px;top:${y}px;--o:${-i * 1.7}s"></i>`).join("");
  const over = d12
    ? '<div class="big">9<span>h</span>40<span>m</span></div><p>given back in 12 days. <i>More than a full working day.</i></p>'
    : '<div class="big">38<span>m</span></div><p>given back so far. <i>One tree for every day, and today\'s is growing.</i></p>';

  const wk12 = [["M", 52, "oak"], ["T", 38, "pine"], ["W", 6, "soil"], ["T", 71, "maple"], ["F", 64, "cherry"], ["S", 45, "olive"], ["S", 22, "sapling"]];
  const wk2 = [["M"], ["T"], ["W", 31, "oak"], ["T", 7, "sapling"], ["F"], ["S"], ["S"]];
  const range = st.range || "Week";
  const mo12 = [["1–7 Nov", 0], ["8–14", 34, "sapling"], ["15–21", 254, "oak"], ["This week", 292, "maple"]].map(([l, m, k]) => [l, m, k]);
  const wk = range !== "Week" && d12 ? mo12 : d12 ? wk12 : wk2, ti = range !== "Week" && d12 ? 3 : d12 ? 6 : 3;
  const sc = range !== "Week" && d12 ? .34 : 1.25, names = ["Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"];
  const days = wk.map(([l, m, k], i) => {
    if (!k) return `<div class="day"><i class="empty"></i><small>${l}</small></div>`;
    const h = 28 + m * sc;
    return `<div class="day ${i === ti ? "t" : ""} ${st.pick === i ? "pick" : ""}" data-day="${i}"><span class="v" style="bottom:${h + 32}px">${m} m</span><img src="${tree(k)}" style="height:${h}px;width:${Math.min(52, h)}px" alt=""><small>${i === ti && range === "Week" ? "Today" : l}</small></div>`;
  }).join("");
  const avg = d12 && range === "Week" ? `<i class="avg" style="bottom:${26 + 28 + 48 * 1.25}px"></i>` : "";
  const cap = d12
    ? "<b>48 minutes a day</b>, the dashed line. Thursday was your best. Wednesday was heavy, so it rests as soil."
    : "<b>Each day ends as a tree.</b> The more time you take back, the taller it stands.";
  const p = st.pick != null && wk[st.pick] && wk[st.pick][2] ? wk[st.pick] : null;
  const kindName = { soil: "A heavy day, resting as soil", sapling: "Still growing" };
  const cap2 = p ? (range === "Week" ? `<b>${names[st.pick]}: ${p[1]} minutes given back.</b> ${kindName[p[2]] || "It ended as " + (/^[aeio]/.test(p[2]) ? "an " : "a ") + p[2]}.` : `<b>${p[0]}: ${Math.floor(p[1] / 60)} h ${p[1] % 60} m given back.</b>`)
    : range !== "Week" && d12 ? "<b>Each week stands taller than the last.</b> Tap a week to read it." : cap;
  const cmp = d12
    ? `<div class="cmp"><h3>You scroll <b>41% less</b> than in your first week.</h3>
        <div class="b"><span>Before</span><i style="width:100%"></i><b>4 h 10 m</b></div>
        <div class="b nowb"><span>Now</span><i style="width:59%"></i><b>2 h 28 m</b></div></div>`
    : `<div class="cmp"><h3>Learning your normal, <b>day 2 of 4</b>.</h3><p>Use your phone as usual. In two days this shows how much less you scroll than before.</p><div class="measure"><s class="d"></s><s class="d"></s><s></s><s></s></div></div>`;
  const habits = d12
    ? [["moon", "Sleep", "Phone down by 22:40 on 5 nights", "5/7"], ["target", "Focus", "Three sessions this week", "2 h 10"], ["wave", "Calm", "Breaths taken before opening", "14"], ["shield", "Kept out", "Private, never shared", "3"]]
    : [["moon", "Sleep", "Add quiet hours to start counting", "Add"], ["target", "Focus", "Start a session from Today", "Start"], ["wave", "Calm", "Breaths taken before opening", "1"], ["shield", "Kept out", "Private, never shared", "0"]];
  const path = [["oak", "Day 1"], ["pine", "Day 7"], ["maple", "Day 14"], ["cherry", "Day 30"], ["willow", "Day 60"]];
  const got = d12 ? 2 : 1;
  return `${status}<div class="screen">
    <div class="wood"><img class="hill" src="${tree("hill")}" alt="">${ghost}${trees}${flies}<div class="ptitle">Your wood</div><div class="over">${over}</div></div>
    <div class="range">${["Week", "Month", "All"].map(r => `<span data-range="${r}" class="${r === range ? "on" : ""}">${r}</span>`).join("")}</div>
    <div class="week" style="grid-template-columns:repeat(${wk.length},1fr)">${avg}${days}</div>
    <p class="cap">${cap2}</p>
    <h2 class="sec">Compared with before</h2>${cmp}
    <h2 class="sec">Next in your wood</h2>
    <div class="path" style="--w:${d12 ? "34%" : "4%"}">${path.map(([k, l], i) => `<div class="${i < got ? "got" : i === got ? "next" : ""}"><img src="${tree(k)}" alt="">${i === got ? (d12 ? "In 2 days" : "In 5 days") : l}</div>`).join("")}</div>
    <h2 class="sec">Your habits</h2>
    <div class="list">${habits.map(([i, t, s, v]) => `<button class="slab"><img src="${ic(i)}" alt=""><div><b>${t}</b><small>${s}</small></div><em>${v}</em></button>`).join("")}</div>
  </div>${tabs("progress")}<div class="grain"></div>`;
}

if (document.getElementById("pToday")) {
function draw() {
  const day = document.body.dataset.day;
  const t = document.getElementById("pToday"), p = document.getElementById("pProg");
  t.className = "phone today"; t.innerHTML = today(day);
  p.innerHTML = progress(day);
}
document.getElementById("day").addEventListener("click", e => {
  const b = e.target.closest("button"); if (!b) return;
  document.body.dataset.day = b.dataset.v;
  document.querySelectorAll("#day button").forEach(x => x.classList.toggle("on", x === b));
  draw();
});
document.getElementById("nowToday").style.backgroundImage = "url(now-today.png)";
const np = document.getElementById("nowProg"); np.style.backgroundImage = `url(${A}progress-v2/android-built.png)`;
draw();

}
// ?shots : the four proposed screens in a row, for review captures
if (location.search.includes("shots")) {
  const top = +(new URLSearchParams(location.search).get("y") || 0);
  document.body.innerHTML = `<div style="display:flex;gap:26px;padding:20px">${[["today", "12"], ["today", "2"], ["progress", "12"], ["progress", "2"]]
    .map(([s, d]) => `<div class="phone ${s}" style="flex:none">${(s === "today" ? today : progress)(d)}</div>`).join("")}</div>`;
  document.querySelectorAll(".screen").forEach(e => e.scrollTop = top);
}
