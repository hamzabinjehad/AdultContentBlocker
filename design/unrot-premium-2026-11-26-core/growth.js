// How the plant grows: the same rule as android/core GlassGrowth.java, in the page.
const MIN = 1, HOUR = 60;
const STAGE_AT = [0, 5, 15, 60, 180, 480, 1440], NAMES = ["Seed", "Sprout", "Two leaves", "Young plant", "Bud", "Flower", "Tree"];
const REF = 180, MAXW = 6, CLEAN = 15, ACT = 5, ACTS = 3, JAR = 1800;
const timeWater = (given, before) => given <= 0 ? 0 : (before <= 0 || before >= REF) ? given : Math.round(given * Math.min(MAXW, REF / before));
const inJar = w => w % JAR, jarTrees = w => Math.floor(w / JAR);
const stage = w => { const j = inJar(w); let s = 0; STAGE_AT.forEach((a, i) => { if (j >= a) s = i; }); return s; };
const toNext = w => { const s = stage(w); return (s < 6 ? STAGE_AT[s + 1] : JAR) - inJar(w); };
const part = w => { const s = stage(w), f = STAGE_AT[s], t = s < 6 ? STAGE_AT[s + 1] : JAR; return Math.max(0, Math.min(1, (inJar(w) - f) / (t - f))); };
const short = m => m >= 60 ? `${Math.floor(m / 60)} h${m % 60 ? " " + String(Math.round(m % 60)).padStart(2, "0") : ""}` : `${Math.round(m)} m`;
const $ = id => document.getElementById(id);

// the comparison: days to a Tree, old rule against new
function compare() {
  const before = +$("before").value, cut = +$("cut").value / 100, acts = +$("acts").value;
  $("vBefore").textContent = short(before); $("vCut").textContent = Math.round(cut * 100) + "%"; $("vActs").textContent = acts + (acts === 1 ? " time" : " times");
  const gain = before * cut;
  const oldD = gain > 0 ? Math.ceil(1440 / gain) : Infinity;
  const perDay = timeWater(gain, before) + CLEAN + acts * ACT;
  const newD = Math.ceil(1440 / perDay);
  const say = d => d === Infinity ? "never" : d > 365 ? "over a year" : d + (d === 1 ? " day" : " days");
  $("oldDays").textContent = say(oldD); $("newDays").textContent = say(newD);
  const top = Math.max(Math.min(oldD, 400), newD, 1);
  $("oldBar").style.width = Math.min(100, Math.min(oldD, 400) / top * 100) + "%"; $("newBar").style.width = Math.max(4, newD / top * 100) + "%";
  $("fine").textContent = `Each day: ${short(timeWater(gain, before))} from time back${before < REF && gain > 0 ? ` (their ${short(gain)}, weighed against their own ${short(before)} day)` : ""}, 15 m for a clean day, ${short(acts * ACT)} from acts.`;
  S.before = before; S.cut = cut; S.acts = acts;
}

// the phone: one person's days
let S = { before: 60, cut: .5, acts: 2, day: 1, given: 0, clean: 0, cleanDays: 0, actsWater: 0, actsToday: 0, moment: "", planted: false };
const water = () => timeWater(S.given, S.before) + S.clean + S.actsWater;
const phone = $("phone");
function draw() {
  const w = water(), s = stage(w), jars = jarTrees(w);
  const art = s === 0 ? "seed" : s >= 6 ? "tree" : "sapling";
  const plaque = jars > 0 ? `${NAMES[s]} · jar ${jars + 1}` : S.day === 1 && s === 0 ? "Seed · 1 of 7" : NAMES[s];
  const next = s < 6 ? `<b>${short(toNext(w))}</b> more to ${NAMES[s + 1]}` : `<b>${short(toNext(w))}</b> more, then it is planted in your wood`;
  phone.className = "phone home big d2 tab-today";
  phone.innerHTML = `${status}<div class="screen" id="sc">
    <div class="room"><div class="roomlight"></div><div class="halo"></div><div class="cone"></div>
      <div class="ledge"><b class="prog" style="width:${Math.max(3, part(w) * 100)}%"></b><span class="plaque">${plaque}</span></div><div class="pool"></div>
      <div class="jarwrap ${S.planted ? "planting" : ""}" id="jw"><div class="tilt"><img class="refl" src="${glass(art)}" alt=""><img class="jar base" src="${glass(art)}" alt=""><img class="jar leaf still" src="${glass(art)}" alt=""><i class="glint"></i></div></div>
      <div class="toprow"><span class="date">Day ${S.day} with Unrot</span><span class="chip"><i><s></s><s></s><s></s></i>Closed</span></div>
      <div class="count top"><div class="n">${S.day - 1}<span>d</span>9<span>h</span>41<span>m</span></div><p>clean</p></div></div>
    <div class="fold"><p class="next">${next}</p><p class="momentline">${S.moment}</p></div>
    <div class="grow3"><h3>What waters your plant <small>${short(w)}</small></h3>
      <div class="src"><img src="${ic("hourglass")}" alt=""><div><b>Time back from feeds</b><small>Measured against your own usual day</small></div><em>${short(timeWater(S.given, S.before))}</em></div>
      <div class="src"><img src="${ic("shield")}" alt=""><div><b>Clean days</b><small>15 m of water for each one</small></div><em>${S.cleanDays}</em></div>
      <div class="src"><img src="${ic("pause")}" alt=""><div><b>Walking away, or a breath</b><small>5 m of water each, 3 a day</small></div><em>${S.actsToday} of 3 today</em></div></div>
    <p class="given"><b>${short(S.given)}</b> really given back from feeds${jars ? ` · <b>${jars}</b> ${jars === 1 ? "tree" : "trees"} grown under glass` : ""}</p>
  </div>
  <div class="dock"><button class="gold"><img src="${ic("lifebuoy")}" alt="">Help now</button><button class="textlink">I had a hard moment</button></div>
  ${tabs("today")}<div class="grain"></div>`;
  S.planted = false;
}
function step(f) { const before = jarTrees(water()), s0 = stage(water()); f(); const w = water();
  if (jarTrees(w) > before) { S.moment = "Your tree is planted in the wood. A new seed is under the glass."; S.planted = true; }
  else if (stage(w) > s0) S.moment = `${NAMES[stage(w)]} reached.`;
  draw(); }
const passDay = () => { S.given += S.before * S.cut; S.clean += CLEAN; S.cleanDays++; const a = Math.max(0, S.acts - S.actsToday); S.actsWater += a * ACT; S.actsToday = 0; S.day++; S.moment = ""; };
$("bAct").onclick = () => step(() => { if (S.actsToday < ACTS) { S.actsToday++; S.actsWater += ACT; S.moment = "+5 m of water. That is how it grows."; } else S.moment = "Three a day give water. This one still counts for you."; });
$("bDay").onclick = () => step(passDay);
$("bWeek").onclick = () => step(() => { for (let i = 0; i < 7; i++) passDay(); });
$("bReset").onclick = () => { S = { ...S, day: 1, given: 0, clean: 0, cleanDays: 0, actsWater: 0, actsToday: 0, moment: "", planted: false }; draw(); };
["before", "cut", "acts"].forEach(id => $(id).addEventListener("input", compare));
compare(); draw();
