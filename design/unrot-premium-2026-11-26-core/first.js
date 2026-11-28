// Unrot first run, after Forest. Uses ic(), glass(), tree() from core.js.
const phone = document.getElementById("phone");
const NOTES = [
  ["Your hand first.", "Forest opens with “Plant a seedling”, not a pitch. Forest says “Swipe down to plant”. Here you swipe the seed down under the glass, and the lamp comes on. The jar on Today is the one you planted."],
  ["The whole idea in fifteen seconds.", "Forest lets the tree grow, then shows it wither, and its only button says “I will concentrate on it”. Here each beat ends in a first-person tap: I will walk away, I will breathe. Then the future: days as trees. Nothing dies in Unrot."],
  ["One question.", "Our long setup asks about fifteen. Forest asks almost none. Each goal says what it switches on."],
  ["Trust before the permission.", "Forest forces an account here, and reviewers call that its weak point. We ask for nothing: no account, and a plain list of what Unrot reads and never reads."],
  ["One permission, shown first.", "A picture of the Android switch you are about to see, so nothing surprises you."],
  ["It starts by name, then proves it.", "Each step is named as it runs, and ends in a “Verified” seal that looks nothing like a preview."],
  ["Reminders, asked in our own words.", "Forest asks on its own page first: three reasons, a sample, “Remind me” and “Maybe later”. Android's box comes only after a yes."],
  ["Straight to your jar.", "Forest goes to a long paywall here (a “limited offer”, a paid-user count). We go to Today; Plus stays at the fourth rule."]
];
let step, S, timers = [];
const later = (f, ms) => timers.push(setTimeout(f, ms));
const bar = n => `<div class="fbar">${n > 0 ? '<button data-act="back">‹</button>' : ""}${Array.from({ length: 8 }, (_, i) => `<i class="${i < n ? "d" : i === n ? "c" : ""}"></i>`).join("")}</div>`;
const foot = (label, act = "next", extra = "", dis = false) => `<div class="ffoot"><button class="gold" data-act="${act}" ${dis ? "disabled" : ""}>${label}</button>${extra}</div>`;
const GOALS = [["shield", "Keep adult content out", "Closes adult sites in every browser", "adult"], ["phone", "Scroll less", "Hides Shorts, Reels and For You", "feeds"], ["moon", "Sleep better", "Quiet hours from 23:00", "sleep"], ["target", "Focus on my work", "A Focus button on Today", "focus"]];

// Forest shows the loss, then asks for one first-person tap ("I will concentrate on it"). Each beat here ends the same way.
const BEATS = [["sapling", "A feed pulls. You pause.", "Each time you walk away, the plant grows a little.", "I will walk away"],
  ["cracked", "An adult page is stopped.", "The glass cracks. Your plant is safe, and nothing is lost.", "I will breathe"],
  ["gold", "One breath seals it with gold.", "The seam stays, as a mark of something overcome.", "Show me my days"],
  ["hill", "Every day ends as a tree.", "A hard day is a small one.", "This is for me", ["Your days are kept on this phone", "None is ever taken away"]]];
const screens = [
  () => `${bar(0)}<div class="fmid"><div class="plant ${S.planted ? "done" : ""}" id="pl"><img src="${glass(S.planted ? "seed" : "empty")}" alt="">${S.planted ? "" : '<i class="arrow"></i><i class="holdring" id="hr"></i><b class="seed" id="seed"></b>'}</div>
      <h2>${S.planted ? "Planted. This one is yours." : "Plant your seed"}</h2><p>${S.planted ? "It grows with every hour you take back, and it never shrinks." : "Swipe the seed down, under the glass."}</p></div>
    ${foot("See how it grows", "next", "", !S.planted)}`,
  () => { const b = BEATS[S.beat]; return `${bar(1)}<div class="fmid"><div class="beats">${BEATS.map((_, n) => `<i class="${n <= S.beat ? "d" : ""}"></i>`).join("")}</div>
      <div class="lesson"><img class="j ${b[0] === "sapling" ? "on" : ""}" src="${glass("sapling")}" alt=""><img class="j ${b[0] === "cracked" ? "on" : ""}" src="${glass("cracked")}" alt=""><img class="j ${b[0] === "gold" ? "on" : ""}" src="${glass("gold")}" alt="">
        <img class="hillp ${b[0] === "hill" ? "on" : ""}" src="${tree("hill")}" alt="">${b[0] === "hill" ? [["oak", 30, 46, 46], ["pine", 62, 44, 44], ["cherry", 44, 60, 58], ["maple", 72, 62, 60], ["sapling", 28, 70, 48]].map(([k, x, y, s2], n) => `<img class="tt on" src="${tree(k)}" style="left:${x}%;top:${y}%;width:${s2}px;--d:${.3 + n * .25}s" alt="">`).join("") : ""}</div>
      <div class="cap2"><h2>${b[1]}</h2><p>${b[2]}</p>${b[4] ? `<ul class="ticks">${b[4].map(t => `<li>${t}</li>`).join("")}</ul>` : ""}</div></div>
    ${foot(b[3], "beat", '<button class="textlink" data-act="next">Skip</button>')}`; },
  () => `${bar(2)}<div class="fmid"><h2>What do you want back?</h2><p>Pick any. You can change it later.</p>
      <div class="goals">${GOALS.map(([i, t, b, k]) => `<button class="goal ${S.goals.has(k) ? "on" : ""}" data-act="goal" data-k="${k}"><img src="${ic(i)}" alt=""><span><b>${t}</b><small>${b}</small></span><u></u></button>`).join("")}</div></div>
    ${foot("Continue", "next", "", S.goals.size === 0)}`,
  () => `${bar(3)}<div class="fmid"><h2>What Unrot sees, and what it never does</h2>
      <div class="trust"><div><h3>It reads</h3><ul><li>The name of the app that is open</li><li>The address of a site, to check it against the list</li></ul></div>
      <div class="never"><h3>It never</h3><ul><li>Reads what you type or your messages</li><li>Sends anything off this phone</li><li>Needs an account</li></ul></div></div></div>
    ${foot("That is fair. Continue")}`,
  () => `${bar(4)}<div class="fmid"><h2>One switch, and the glass can close</h2><p>Android will show this. Turn on Unrot, then come back.</p>
      <div class="perm ${S.perm ? "on" : ""}" id="perm"><small>Settings · Accessibility · Installed apps</small><div class="prow"><img src="${ic("sprout")}" width="30" height="30" alt=""><b>Unrot</b><span class="tog"></span></div></div>${S.perm ? "" : '<i class="finger"></i>'}</div>
    ${S.perm ? foot("Continue") : foot("Open Android settings", "perm", '<button class="textlink" data-act="next">Not now. I can do it from Today</button>')}`,
  () => `${bar(5)}<div class="fmid"><h2>${S.ran === 4 ? "Your glass is closed" : "Closing your glass"}</h2>
      <div class="steps2">${[["Loading the list", "229,034 adult sites"], ["Starting the filter", "On this phone, not on a server"], ["Testing it", "With a safe test address"], ["Watching for feeds", "Shorts, Reels and For You"]].map(([t, b], i) => `<div class="${i < S.ran ? "ok" : i === S.ran ? "run" : ""}"><span>${t}<small>${b}</small></span></div>`).join("")}</div>
      ${S.ran === 4 ? '<span class="seal">Verified just now</span>' : ""}</div>
    ${foot("Continue", "next", "", S.ran < 4)}`,
  () => `${bar(6)}<div class="fmid"><h2>One line each morning</h2><p>Unrot will tell you when:</p>
      <ul class="ticks left"><li>Yesterday's time is ready to water your plant</li><li>Your plant reaches a new stage</li><li>Quiet hours are about to start</li></ul>
      <div class="notif"><img src="${ic("sprout")}" alt=""><div><b>Unrot <small>07:30</small></b><span>Yesterday gave you back 52 minutes. Come water your plant.</span></div></div></div>
    ${foot("Remind me", "next", '<button class="textlink" data-act="next">Maybe later</button>')}`,
  () => `${bar(8)}<div class="fmid"><div class="plant done"><img src="${glass("seed")}" alt=""></div><h2>It has begun</h2><p>Your seed is planted and your glass is closed. Come back tomorrow morning to water it with your first day.</p></div>
    ${foot("Go to Today", "finish")}`
];

function render() {
  timers.forEach(clearTimeout); timers = [];
  const same = render.last === step; render.last = step;
  phone.innerHTML = `<div class="status"><span>9:41</span><b></b></div><div class="brelight" style="top:36%"></div><div class="fr" style="${same ? "animation:none" : ""}">${screens[step]()}</div><div class="grain"></div>`;
  document.getElementById("notes").innerHTML = NOTES.map(([b, t], i) => `<li style="${i === step ? "" : "opacity:.38"}"><b>${i + 1}. ${b}</b> ${i === step ? t : ""}</li>`).join("");
  if (step === 5 && S.ran < 4) { for (let k = 1; k <= 4; k++) later(() => { S.ran = k; if (step === 5) { const y = render; y(); } }, k * 1100); }
  const seed = document.getElementById("seed");
  if (seed) {
    // Forest's own first act is a swipe down ("Swipe down to plant"). Here: drag the seed down into the glass.
    let y0 = null, dy = 0;
    const hr = document.getElementById("hr");
    const plant = () => { seed.style.transition = "transform .5s cubic-bezier(.5,0,.8,.4), opacity .5s"; seed.style.transform = "translateY(170px) scale(.3)"; seed.style.opacity = 0; hr?.remove(); later(() => { S.planted = true; render(); }, 600); };
    seed.addEventListener("pointerdown", e => { e.preventDefault(); seed.setPointerCapture(e.pointerId); seed.style.animation = "none"; y0 = e.clientY; });
    seed.addEventListener("pointermove", e => { if (y0 == null) return; dy = Math.max(0, Math.min(170, e.clientY - y0)); seed.style.transform = `translateY(${dy}px) scale(${1 - dy / 400})`; hr?.style.setProperty("--h", dy / 1.1); });
    const up = () => { if (y0 == null) return; y0 = null; if (dy > 100) plant(); else { dy = 0; seed.style.transform = ""; seed.style.animation = ""; hr?.style.setProperty("--h", 0); } };
    seed.addEventListener("pointerup", up); seed.addEventListener("pointercancel", up);
    // a plain tap works too, for anyone who cannot drag
    seed.addEventListener("click", () => { if (dy < 6) plant(); });
  }
}
const acts = {
  next() { step = Math.min(7, step + 1); render(); }, back() { step = Math.max(0, step - 1); render(); },
  beat() { if (S.beat < BEATS.length - 1) { S.beat++; render(); } else acts.next(); },
  goal(a) { const k = a.dataset.k; S.goals.has(k) ? S.goals.delete(k) : S.goals.add(k); render(); },
  perm() { later(() => { S.perm = true; render(); }, 900); phone.querySelector(".finger")?.remove(); phone.querySelector("#perm")?.classList.add("on"); },
  finish() { location.href = "home.html"; }
};
phone.addEventListener("click", e => { const a = e.target.closest("[data-act]"); if (a) acts[a.dataset.act]?.(a); });
function start() { step = 0; S = { planted: false, goals: new Set(["adult"]), perm: false, ran: 0, beat: 0 }; render(); }
document.getElementById("reset").addEventListener("click", start);
// for review: ?s=3 opens a step with the earlier ones done
start(); const q = +new URLSearchParams(location.search).get("s"); if (q) { S.planted = true; S.perm = q > 4; S.ran = q > 5 ? 4 : 0; step = q; render(); }
