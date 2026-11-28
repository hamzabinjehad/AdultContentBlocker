// Live scenes for Unrot's first run: the problem, the solution and the daily use are done by hand, not read. Uses ic(), glass() from core.js.
const $p = s => document.querySelector("#phone " + s);
const unlock = () => { const g = $p(".stick .gold"); if (g) g.disabled = false; };
const sHead = (eb, t, sub) => `${eb ? `<p class="eb">${eb}</p>` : ""}<h1 class="t">${t}</h1>${sub ? `<p class="sub" id="ssub">${sub}</p>` : ""}`;
let sTimer = [];
const later2 = (f, ms) => sTimer.push(setTimeout(f, ms)), every = (f, ms) => sTimer.push(setInterval(f, ms));
const stopScenes = () => { sTimer.forEach(t => { clearTimeout(t); clearInterval(t); }); sTimer = []; };

const SC = {
  // The problem, by hand: four tricks, each one you can try.
  tricks: { h: () => `${sHead("The problem", "Four tricks. Try each one.", "Tap a trick, then touch the little phone.")}<div class="trtabs">${["No end", "Maybe next", "Red dot", "Autoplay"].map((t, i) => `<button data-tr="${i}" class="${i ? "" : "on"}">${t}</button>`).join("")}</div><div class="mp" id="mp"></div><p class="say2" id="say2"></p>`,
    i() { const seen = new Set(); const mp = $p("#mp"), say = $p("#say2");
      const done = k => { seen.add(k); $p(`[data-tr="${k}"]`).classList.add("did"); if (seen.size >= 2) unlock(); };
      const show = k => { stopScenes(); document.querySelectorAll("#phone [data-tr]").forEach(b => b.classList.toggle("on", +b.dataset.tr === k));
        if (k === 0) { let pos = 0; mp.innerHTML = `<div class="feed0" id="f0"></div><span class="cnt" id="cnt">Scroll it</span>`; say.textContent = "Look for the last post.";
          const f = $p("#f0"), move = d => { pos += d; f.style.backgroundPositionY = -pos + "px"; const n = Math.floor(pos / 96) + 1; $p("#cnt").textContent = "Post " + n; if (n > 6) { say.textContent = "There is no last post. That is the trick."; done(0); } };
          mp.onwheel = e => { e.preventDefault(); move(Math.abs(e.deltaY)); }; let y0 = null; mp.onpointerdown = e => { y0 = e.clientY; }; mp.onpointermove = e => { if (y0 !== null) { move(Math.abs(y0 - e.clientY)); y0 = e.clientY; } }; mp.onpointerup = () => { y0 = null; move(96); }; }
        if (k === 1) { let pulls = 0; mp.onwheel = mp.onpointerdown = mp.onpointermove = null; mp.innerHTML = `<div class="reels"><i></i><i></i><i></i></div><button class="pull2" id="pull">Pull to refresh</button>`; say.textContent = "Pull it a few times.";
          mp.onpointerup = () => { pulls++; const win = pulls % 3 === 0; mp.querySelectorAll(".reels i").forEach((r, n) => { r.className = "spin"; r.style.animationDelay = n * .12 + "s"; r.innerHTML = ""; later2(() => { r.className = ""; r.innerHTML = `<img src="${ic(win ? "heart" : ["news", "chat", "frame"][n])}" alt="">`; }, 700 + n * 120); });
            later2(() => { say.textContent = win ? "A reward. Not every time, and that is why you pull again." : "Nothing new. So you pull again."; if (pulls >= 3) done(1); }, 1150); }; }
        if (k === 2) { let n = 3, taps = 0; mp.onwheel = mp.onpointerdown = mp.onpointermove = null; mp.innerHTML = `<div class="appi"><img src="${ic("chat")}" alt=""><b id="bdg">3</b></div>`; say.textContent = "Clear the red dot.";
          mp.onpointerup = () => { const b = $p("#bdg"); b.style.transform = "scale(0)"; taps++; later2(() => { n = 1 + (taps * 2) % 5; b.textContent = n; b.style.transform = "scale(1)"; say.textContent = "It comes back. It is built to feel unfinished."; if (taps >= 2) done(2); }, 1100); }; }
        if (k === 3) { let v = 1, c = 3; mp.onwheel = mp.onpointerdown = mp.onpointermove = mp.onpointerup = null; mp.innerHTML = `<div class="auto"><b id="an">3</b><small id="av">Video 1</small></div>`; say.textContent = "Do nothing. Watch what happens.";
          every(() => { c--; if (c < 0) { c = 3; v++; $p("#av").textContent = "Video " + v; say.textContent = "The next one started. You did not choose it."; if (v >= 2) done(3); } $p("#an").textContent = c; }, 800); } };
      document.querySelectorAll("#phone [data-tr]").forEach(b => b.onclick = () => show(+b.dataset.tr)); show(0); } },

  // One sentence at a time (Opal's way), for the one idea that matters most.
  design: { h: () => `<div class="lines" id="lines">${["It is not willpower.", "It is design.", "Thousands of people work to keep you on that feed.", "You were never the weak one."].map((t, i) => `<p class="${i === 0 ? "in" : ""}">${t}</p>`).join("")}<small id="tapc">Tap to continue</small></div>`,
    i() { let at = 0; const ps = [...document.querySelectorAll("#phone #lines p")]; $p("#lines").onclick = () => { if (at < ps.length - 1) { at++; ps[at].classList.add("in"); ps.slice(0, at).forEach(p => p.classList.add("past")); } if (at === ps.length - 1) { $p("#tapc").style.opacity = 0; unlock(); } }; } },

  // The solution in one move: pull the glass down over the feed.
  glass: { h: () => `${sHead("The solution", "Put the glass over it", "Pull the glass down over the feed.")}<div class="gl" id="gl"><div class="dome"><i></i></div><div class="mp sm"><div class="feed0 run"></div></div><span class="arrow2">↓ Pull down</span></div>`,
    i() { const gl = $p("#gl"); const go = () => { if (gl.classList.contains("on")) return; gl.classList.add("on"); later2(() => { $p("h1.t").textContent = "The feed stops. You are still here."; $p("#ssub").textContent = "The app still opens. Only the endless part is under glass."; unlock(); }, 900); }; gl.onclick = go; let y0 = null; gl.onpointerdown = e => y0 = e.clientY; gl.onpointermove = e => { if (y0 !== null && e.clientY - y0 > 12) go(); }; } },

  // How to use it, 1: the feed closes, the app stays.
  closes: { h: () => `${sHead("How it works, 1 of 3", "Open the feed", "Tap For You in this little app.")}<div class="mp app1" id="a1"><div class="tabs1"><b data-t="msg">Messages</b><b data-t="fy" class="hot">For You</b><b data-t="se">Search</b></div><div class="body1" id="b1"><span>Pick a tab</span></div></div><p class="say2" id="say2"></p>`,
    i() { const b = $p("#b1"), say = $p("#say2"); let closed = false, other = false; document.querySelectorAll("#phone .tabs1 b").forEach(t => t.onclick = () => {
        if (t.dataset.t === "fy") { b.innerHTML = `<div class="card1"><i></i><b>Feed closed</b><span>“Go to sleep. Tomorrow is yours.”</span></div>`; say.textContent = "Closed in a second, with your own words on it. Now try Messages."; closed = true; }
        else { b.innerHTML = `<span class="ok1">${t.dataset.t === "msg" ? "Messages open as always" : "Search works as always"}</span>`; if (closed) { say.textContent = "Only the endless part is gone."; other = true; } }
        if (closed && other) unlock(); }); } },

  // How to use it, 2: a breath before the app.
  waits: { h: () => `${sHead("How it works, 2 of 3", "Open Instagram", "Tap the icon, as you always do.")}<div class="mp tall grid2" id="g2"><div class="ico hot" id="ig"><img src="${ic("appcam")}" alt=""><small>Instagram</small></div><div class="ico dim"><img src="${ic("map")}" alt=""><small>Maps</small></div><div class="ico dim"><img src="${ic("handset")}" alt=""><small>Calls</small></div></div><p class="say2" id="say2"></p>`,
    i() { const g = $p("#g2"), say = $p("#say2"); $p("#ig").onclick = () => { g.classList.remove("grid2"); g.style.cursor = "default";
        g.innerHTML = `<img class="realin" src="real/wait.png" alt=""><span class="realtag">The real screen, from the app</span>`; say.textContent = "Unrot steps in front. A breath of 10 seconds, counted for you.";
        later2(() => { say.textContent = "Then two honest buttons: close it, or open it on purpose."; unlock(); }, 2600); }; } },

  // An urge is a wave: hold on and it passes.
  wave: { h: () => `${sHead("The solution", "An urge is a wave", "Press and hold. Stay on it until it passes.")}<div class="wv" id="wv"><svg viewBox="0 0 320 150" preserveAspectRatio="none"><path id="wp" d=""/><circle id="wd" r="7" cx="0" cy="0"/></svg><span id="wl">Hold</span></div><p class="say2" id="say2"></p>`,
    i() { const path = $p("#wp"), dot = $p("#wd"), box = $p("#wv"), say = $p("#say2"); let t = 0, raf = null, ok = false; const Y = x => 130 - 105 * Math.exp(-Math.pow((x - 160) / 70, 2));
      let d = "M0 130"; for (let x = 0; x <= 320; x += 4) d += ` L${x} ${Y(x)}`; path.setAttribute("d", d); dot.setAttribute("cx", 0); dot.setAttribute("cy", Y(0));
      const step = () => { t = Math.min(1, t + .006); const x = 320 * t; dot.setAttribute("cx", x); dot.setAttribute("cy", Y(x)); $p("#wl").textContent = t < .35 ? "It rises" : t < .62 ? "The peak. Stay." : "It is passing"; if (t >= 1) { ok = true; $p("#wl").textContent = "It passed"; say.textContent = "A few seconds here. A few minutes in life. You never had to obey it."; unlock(); return; } raf = requestAnimationFrame(step); };
      box.onpointerdown = () => { if (!ok) { cancelAnimationFrame(raf); raf = requestAnimationFrame(step); } }; const up = () => { cancelAnimationFrame(raf); if (!ok && t > 0) say.textContent = "You let go. Hold again."; }; box.onpointerup = up; box.onpointerleave = up; } },

  // What you do each day: four moments on one line.
  day: { h: () => `${sHead("What you do", "Your day with Unrot", "Four small moments. Tap each one.")}<div class="dl">${[["sun", "Morning", "Water the plant", "Open Unrot once. One tap. It takes ten seconds."], ["pause", "An urge", "Take the breath", "It appears by itself before the apps you chose. Breathe, then choose."], ["lifebuoy", "A hard moment", "Press Help now", "The gold button on Today. One breath, your own note, and it passes."], ["moon", "Night", "Let it rest", "Quiet hours close the feeds. Look at your wood before you sleep."]].map(([i, w, t, d], k) => `<button data-d="${k}"><img src="${ic(i)}" alt=""><span><small>${w}</small><b>${t}</b><em>${d}</em></span></button>`).join("")}</div>`,
    i() { const seen = new Set(); document.querySelectorAll("#phone [data-d]").forEach(b => b.onclick = () => { document.querySelectorAll("#phone [data-d]").forEach(x => x.classList.remove("on")); b.classList.add("on", "did"); seen.add(b.dataset.d); if (seen.size >= 2) unlock(); }); $p('[data-d="0"]').click(); } },

  // Why: the same year, with half of it given back.
  back: { h: () => `${sHead("Why", "41 days of this year", "Each dot is a day. Tap to take half of them back.")}<div class="dots" id="dots2">${Array.from({ length: 365 }, (_, i) => `<i class="${i < 41 ? "f" : ""}"></i>`).join("")}</div><p class="say2" id="say2">That is where your year goes at 2 h 42 a day.</p>`,
    i() { $p("#dots2").onclick = () => { [...document.querySelectorAll("#phone #dots2 i.f")].slice(20).forEach((d, n) => later2(() => { d.classList.remove("f"); d.classList.add("g"); }, n * 45)); later2(() => { $p("h1.t").textContent = "20 days back"; $p("#say2").textContent = "Half is the aim you can choose. Progress will show what really happens."; unlock(); }, 1100); }; } }
};
