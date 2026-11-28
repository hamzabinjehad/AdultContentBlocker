// Unrot Focus mockup: a way in (one breath), a sound, a guide, a way out. One minute lasts one second here.
const phone = document.getElementById("phone"), notes = document.getElementById("notes");
const st = '<div class="status"><span>9:41</span><b></b></div>';
const SOUNDS = [["rain", "Rain", "Steady, on a window"], ["wind", "Wind", "Slow, through leaves"], ["brown", "Deep hum", "Low and even"], ["off", "Silence", "Only the ring"]];
const HINTS = [["phone", "Put the phone face down", "The feeds are closed until the ring empties.", "16.6%"], ["music", "Pick a sound", "Rain, wind or a deep hum. It stops with the session.", "16.6%"], ["hand", "Hold to leave", "Leaving takes a full second, so it is a choice.", "50%"]];
const NOTES = { pick: ["Any length from 10 to 120 minutes on a dial, not three fixed buttons.", "You see which apps will close before you start."], breath: ["One guided breath before the session, as Forest opens its mindfulness.", "Hold the square to skip it."], run: ["The plant sits inside the ring and grows as the ring empties.", "Three hints the first time: this is how you do it.", "Sound, Leave and Length on one row."], done: ["The session ends with a question, then one clear next step.", "Nothing is counted that did not happen."] };
let S, timer, actx, master, src, hintAt;
const fresh = () => ({ at: "pick", min: 25, left: 0, total: 0, sound: "rain", vol: .5, step: 0, hints: true, felt: null });
S = fresh();

/* sound, made in the browser: no files */
function noise(kind) { const n = actx.sampleRate * 4, b = actx.createBuffer(1, n, actx.sampleRate), d = b.getChannelData(0); let last = 0;
  for (let i = 0; i < n; i++) { const w = Math.random() * 2 - 1; if (kind === "brown") { last = (last + .02 * w) / 1.02; d[i] = last * 3.5; } else d[i] = w; } return b; }
function play() { stopSound(); if (!actx || S.sound === "off") return;
  const s = actx.createBufferSource(); s.loop = true; const g = actx.createGain(); let node = s;
  if (S.sound === "rain") { s.buffer = noise("white"); const hp = actx.createBiquadFilter(); hp.type = "highpass"; hp.frequency.value = 900; const lp = actx.createBiquadFilter(); lp.type = "lowpass"; lp.frequency.value = 7000; s.connect(hp); hp.connect(lp); node = lp; g.gain.value = .22; }
  else if (S.sound === "wind") { s.buffer = noise("white"); const bp = actx.createBiquadFilter(); bp.type = "bandpass"; bp.frequency.value = 420; bp.Q.value = .7; const lfo = actx.createOscillator(), lg = actx.createGain(); lfo.frequency.value = .11; lg.gain.value = 260; lfo.connect(lg); lg.connect(bp.frequency); lfo.start(); s.connect(bp); node = bp; g.gain.value = .5; src = [s, lfo]; }
  else { s.buffer = noise("brown"); const lp = actx.createBiquadFilter(); lp.type = "lowpass"; lp.frequency.value = 500; s.connect(lp); node = lp; g.gain.value = .6; }
  node.connect(g); g.connect(master); s.start(); src = src && src[0] === s ? src : [s]; }
function stopSound() { (src || []).forEach(n => { try { n.stop(); } catch (e) {} }); src = null; }
function bell(f = 660) { if (!actx) return; const o = actx.createOscillator(), g = actx.createGain(); o.frequency.value = f; g.gain.setValueAtTime(.0001, actx.currentTime); g.gain.exponentialRampToValueAtTime(.25, actx.currentTime + .02); g.gain.exponentialRampToValueAtTime(.0001, actx.currentTime + 2.4); o.connect(g); g.connect(actx.destination); o.start(); o.stop(actx.currentTime + 2.5); }
function audio() { if (!actx) { actx = new (window.AudioContext || window.webkitAudioContext)(); master = actx.createGain(); master.connect(actx.destination); } master.gain.value = S.vol; actx.resume(); }

const mmss = s => `${String(Math.floor(s / 60)).padStart(2, "0")}:${String(s % 60).padStart(2, "0")}`;
const stage = () => { const p = S.total ? 1 - S.left / S.total : 0; return p < .34 ? "seed" : p < .75 ? "sapling" : "tree"; };
const pages = {
  pick() { const a = (S.min - 10) / 110 * 300 - 150, r = 121, x = 134 + r * Math.sin(a * Math.PI / 180), y = 134 - r * Math.cos(a * Math.PI / 180);
    const ticks = Array.from({ length: 23 }, (_, i) => { const t = (i / 22 * 300 - 150) * Math.PI / 180, on = i / 22 <= (S.min - 10) / 110; return `<line x1="${134 + 126 * Math.sin(t)}" y1="${134 - 126 * Math.cos(t)}" x2="${134 + (i % 2 ? 116 : 110) * Math.sin(t)}" y2="${134 - (i % 2 ? 116 : 110) * Math.cos(t)}" stroke="${on ? "#e7c684" : "rgba(255,255,255,.16)"}" stroke-width="2" stroke-linecap="round"/>`; }).join("");
    return `<div class="pg"><div><h1 class="t">How long will you stay?</h1><p class="sub">Turn the dial. The feeds close for that long.</p></div>
      <div class="fxm"><div class="fxd" id="dial"><svg viewBox="0 0 268 268">${ticks}</svg><div class="num">${S.min}<small>minutes</small></div><i class="knob" style="transform:translate(${x - 134}px,${y - 134}px)"></i></div>
      <div class="fxp">${[25, 50, 90].map(m => `<button data-act="len" data-k="${m}" class="${S.min === m ? "on" : ""}">${m} m</button>`).join("")}</div>
      <div class="closing"><span><b>I</b><b>Y</b><b>T</b></span>3 feed apps will close</div></div>
      <div class="foot"><button class="gold" data-act="begin">I will stay ${S.min} minutes</button><small>You can leave. It just takes a full second.</small></div></div>`; },
  breath() { const words = ["Breathe in", "Hold", "Breathe out"]; return `<div class="pg"><div><h1 class="t" id="bw">${words[S.step]}</h1><div class="steps">${words.map((_, i) => `<i class="${i <= S.step ? "on" : ""}"></i>`).join("")}</div></div>
      <div class="fxm"><div class="orb" id="orb"><img src="${ic("leaf")}" alt=""></div><p class="sub">One breath, then the ring starts.</p></div>
      <div class="foot"><div class="hold" id="hold"><div class="bar"><i></i></div><button aria-label="Hold to skip"><u></u></button>Hold to skip</div></div></div>`; },
  run() { const C = 2 * Math.PI * 142, p = S.total ? S.left / S.total : 1;
    const motes = Array.from({ length: 9 }, (_, i) => `<i style="--x:${22 + i * 7}%;--t:${5 + i % 4}s;--w:${-i * .9}s;--dx:${(i % 3 - 1) * 26}px"></i>`).join("");
    return `<div class="pg run"><div><p class="sub" style="margin:0">Feeds are closed</p><div class="fxc" id="clock">${mmss(S.left)}</div></div>
      <div class="fxm"><div class="fring"><svg viewBox="0 0 300 300"><defs><linearGradient id="fg"><stop stop-color="#c59a4f"/><stop offset="1" stop-color="#f8e8c0"/></linearGradient></defs><circle class="tr" cx="150" cy="150" r="142"/><circle class="pr" id="pr" cx="150" cy="150" r="142" stroke-dasharray="${C}" stroke-dashoffset="${C * (1 - p)}"/></svg><div class="motes">${motes}</div><img id="jar" src="${glass(stage())}" alt=""></div></div>
      <div class="foot"><div class="fxt"><button data-act="sound" class="${S.sound === "off" ? "mute" : ""}"><img src="${ic("music")}" alt="">${SOUNDS.find(s => s[0] === S.sound)[1]}</button>
      <button id="leave"><span class="ring2"><svg viewBox="0 0 58 58"><circle cx="29" cy="29" r="26"/></svg><img src="${ic("door")}" alt=""></span>Hold to leave</button>
      <button data-act="more"><img src="${ic("hourglass")}" alt="">Add 5 m</button></div></div>
      ${S.hints && hintAt < HINTS.length ? (h => `<div class="fxh" style="--ax:${h[3]}"><img src="${ic(h[0])}" alt=""><div><b>${h[1]}</b><span>${h[2]}</span></div><button data-act="hint">${hintAt === HINTS.length - 1 ? "Got it" : "Next"}</button></div>`)(HINTS[hintAt]) : ""}</div>`; },
  done() { const kept = S.total - S.left; return `<div class="pg done"><div><p class="sub" style="margin:0;color:var(--gold)">${S.left ? "You left early" : "Focus complete"}</p><h1 class="t">${Math.max(1, Math.round(kept / 60))} minutes, kept</h1></div>
      <div class="fxm"><div class="fring"><img src="${glass(stage())}" alt=""></div><p class="sub">Does your mind feel quieter?</p><div class="ask">${["Yes", "A little", "Not yet"].map((a, i) => `<button data-act="felt" data-k="${i}" class="${S.felt === i ? "on" : ""}">${a}</button>`).join("")}</div></div>
      <div class="foot"><button class="gold" data-act="again">Another ${S.min} minutes</button><button class="textlink" data-act="home">Back to Today</button></div></div>`; }
};
function render() { phone.innerHTML = st + pages[S.at]() + '<div class="grain"></div>'; notes.innerHTML = NOTES[S.at].map(n => `<li>${n}</li>`).join(""); wire(); }
function wire() {
  const dial = document.getElementById("dial");
  if (dial) { const set = e => { const r = dial.getBoundingClientRect(); let a = Math.atan2(e.clientX - r.left - r.width / 2, -(e.clientY - r.top - r.height / 2)) * 180 / Math.PI; a = Math.max(-150, Math.min(150, a)); S.min = Math.round(((a + 150) / 300 * 110 + 10) / 5) * 5; render(); document.getElementById("dial").setPointerCapture?.(e.pointerId); };
    dial.onpointerdown = e => { set(e); phone.onpointermove = set; }; window.onpointerup = () => phone.onpointermove = null; }
  holdable(document.getElementById("hold"), () => startRun());
  holdable(document.getElementById("leave"), () => finish());
}
function holdable(el, done) { if (!el) return; let t; const up = () => { clearTimeout(t); el.classList.remove("down"); };
  el.onpointerdown = () => { el.classList.add("down"); t = setTimeout(() => { up(); done(); }, 1100); }; el.onpointerup = up; el.onpointerleave = up; }
function breathe() { S.at = "breath"; S.step = 0; render(); const orb = () => document.getElementById("orb"); const seq = [[1, 3200], [1, 1600], [.62, 3600]];
  const go = i => { if (S.at !== "breath") return; if (i === 3) return startRun(); S.step = i; const w = document.getElementById("bw"); if (w) w.textContent = ["Breathe in", "Hold", "Breathe out"][i]; phone.querySelectorAll(".steps i").forEach((e, k) => e.classList.toggle("on", k <= i)); const o = orb(); o.style.setProperty("--d", seq[i][1] + "ms"); o.style.setProperty("--s", seq[i][0]); timer = setTimeout(() => go(i + 1), seq[i][1]); };
  setTimeout(() => go(0), 60); }
function startRun() { clearTimeout(timer); S.at = "run"; S.total = S.left = S.min * 60; hintAt = 0; bell(); play(); render(); tickLoop(); }
function tickLoop() { clearInterval(timer); timer = setInterval(() => { if (S.at !== "run") return clearInterval(timer); S.left = Math.max(0, S.left - 60); const C = 2 * Math.PI * 142;
    document.getElementById("clock").textContent = mmss(S.left); document.getElementById("pr").style.strokeDashoffset = C * (1 - S.left / S.total);
    const jar = document.getElementById("jar"), want = glass(stage()); if (!jar.src.endsWith(want.split("/").pop())) { jar.src = want; jar.style.animation = "stIn 1s cubic-bezier(.2,1.3,.4,1) both"; }
    if (S.left === 0) finish(); }, 1000); }
function finish() { clearInterval(timer); stopSound(); bell(S.left ? 440 : 880); S.at = "done"; render(); }
const acts = {
  len(a) { S.min = +a.dataset.k; render(); }, begin() { audio(); breathe(); },
  hint() { hintAt++; render(); }, more() { S.left += 300; S.total += 300; render(); },
  sound() { phone.insertAdjacentHTML("beforeend", `<div class="layer scrim" data-act="shut"><div class="sheet2"><h2>A sound to stay with</h2><div class="snd">${SOUNDS.map(([k, n, d]) => `<button data-act="pickSound" data-k="${k}" class="${S.sound === k ? "on" : ""}"><span class="eq">${[0, 1, 2, 3].map(i => `<i style="--i:${i}"></i>`).join("")}</span><b>${n}</b><span>${d}</span></button>`).join("")}</div><label class="vol">Quiet<input type="range" min="0" max="1" step=".05" value="${S.vol}" id="vol">Loud</label></div></div>`);
    document.getElementById("vol").oninput = e => { S.vol = +e.target.value; if (master) master.gain.value = S.vol; }; },
  pickSound(a) { S.sound = a.dataset.k; play(); phone.querySelectorAll(".snd button").forEach(b => b.classList.toggle("on", b.dataset.k === S.sound)); const t = phone.querySelector(".fxt button"); if (t) { t.className = S.sound === "off" ? "mute" : ""; t.lastChild.textContent = SOUNDS.find(s => s[0] === S.sound)[1]; } },
  shut(a, e) { if (!e.target.closest(".sheet2")) phone.querySelector(".layer")?.remove(); },
  felt(a) { S.felt = +a.dataset.k; render(); }, again() { const m = S.min, s = S.sound, v = S.vol; S = fresh(); S.min = m; S.sound = s; S.vol = v; S.hints = false; startRun(); }, home() { location.href = "home.html"; }
};
phone.addEventListener("click", e => { const a = e.target.closest("[data-act]"); if (a) acts[a.dataset.act]?.(a, e); });
document.getElementById("reset").onclick = () => { clearInterval(timer); clearTimeout(timer); stopSound(); S = fresh(); render(); };
const want = new URLSearchParams(location.search).get("p");
if (want === "run") { S.total = S.left = 1500; S.left = 900; S.at = "run"; hintAt = 0; } else if (want === "done") { S.total = 1500; S.left = 0; S.at = "done"; } else if (want === "breath") { S.at = "breath"; S.step = 0; }
render(); if (want === "breath") breathe();
