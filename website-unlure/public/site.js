// unlure.app: waitlist forms, the feed-cost calculator, the app's breath flower, gold dust in the
// hero and a gentle reveal. No third party, no cookies, no tracking.
(() => {
  window.__unlure = true;
  const reduced = matchMedia("(prefers-reduced-motion: reduce)").matches;
  const $ = (s, el = document) => el.querySelector(s);

  /* ---------- the app's breath flower (same shape and colours as Unlure's BreathRing) ---------- */
  const COLOURS = ["#C98D22", "#E0A832", "#E7C684", "#FFD978", "#FFF1C4"];
  const LAYERS = [1, 0.8, 0.6, 0.41, 0.22];
  function drawFlower(canvas, open) {
    const ratio = Math.min(3, devicePixelRatio || 1);
    const box = canvas.clientWidth || 200;
    if (canvas.width !== Math.round(box * ratio)) canvas.width = canvas.height = Math.round(box * ratio);
    const ctx = canvas.getContext("2d");
    if (!ctx) return;
    const s = Math.max(0, Math.min(1, open));
    const c = canvas.width / 2, radius = c * 0.94;
    ctx.clearRect(0, 0, canvas.width, canvas.height);
    const glow = ctx.createRadialGradient(c, c, 0, c, c, radius * 1.05);
    glow.addColorStop(0, `rgba(231, 198, 132, ${0.35 * Math.max(0.4, s)})`);
    glow.addColorStop(1, "rgba(231, 198, 132, 0)");
    ctx.fillStyle = glow;
    ctx.beginPath(); ctx.arc(c, c, radius * 1.05, 0, Math.PI * 2); ctx.fill();
    LAYERS.forEach((layer, i) => {
      const big = radius * layer * (0.62 + 0.38 * s);
      ctx.beginPath();
      for (let deg = 0; deg <= 360; deg += 3) {
        const t = deg * Math.PI / 180;
        const r = big * (0.8 + 0.2 * Math.abs(Math.cos(2.5 * t)) ** 0.55);
        const x = c + r * Math.cos(t - Math.PI / 2), y = c + r * Math.sin(t - Math.PI / 2);
        if (deg === 0) ctx.moveTo(x, y); else ctx.lineTo(x, y);
      }
      ctx.closePath();
      ctx.fillStyle = COLOURS[i];
      ctx.fill();
    });
  }
  const ease = (t) => (t < 0.5 ? 2 * t * t : 1 - (-2 * t + 2) ** 2 / 2);

  // The flower on the phone mockup breathes slowly by itself while it is on screen.
  const phoneFlower = $(".p-flower");
  if (phoneFlower) {
    let visible = false, start = 0;
    const loop = (time) => {
      if (!visible) return;
      if (!start) start = time;
      const cycle = 10000, t = ((time - start) % cycle) / cycle;           // 4 s in, 6 s out
      const open = t < 0.4 ? ease(t / 0.4) : 1 - ease((t - 0.4) / 0.6);
      drawFlower(phoneFlower, 0.3 + 0.7 * open);
      requestAnimationFrame(loop);
    };
    drawFlower(phoneFlower, 0.6);
    if (!reduced) new IntersectionObserver(([e]) => {
      visible = e.isIntersecting;
      if (visible) requestAnimationFrame(loop);
    }).observe(phoneFlower);
  }

  // One minute of guided breathing: in 4 s, out 6 s, six times.
  const brCanvas = $(".br-flower"), brWord = $("#br-word"), brGo = $("#br-go");
  if (brCanvas) {
    drawFlower(brCanvas, 0.38);
    addEventListener("resize", () => drawFlower(brCanvas, 0.38), { passive: true });
    let running = false;
    brGo.addEventListener("click", () => {
      if (running) return;
      running = true;
      brGo.disabled = true;
      brGo.textContent = "Breathing…";
      const rounds = 6, IN = 4000, OUT = 6000;
      let round = 0, phase = "in", phaseStart = performance.now(), last = "";
      const say = (text) => { if (text !== last) { brWord.textContent = text; last = text; } };
      const frame = (now) => {
        const length = phase === "in" ? IN : OUT;
        const t = Math.min(1, (now - phaseStart) / length);
        const open = phase === "in" ? 0.25 + 0.75 * ease(t) : 1 - 0.75 * ease(t);
        drawFlower(brCanvas, reduced ? 1 : open);
        const left = Math.ceil((length - (now - phaseStart)) / 1000);
        say(`${phase === "in" ? "Breathe in" : "Breathe out"} · ${Math.max(1, left)}`);
        if (t >= 1) {
          if (phase === "in") phase = "out";
          else { phase = "in"; round += 1; }
          phaseStart = now;
          if (round >= rounds) {
            running = false;
            brGo.disabled = false;
            brGo.textContent = "Breathe again";
            drawFlower(brCanvas, 1);
            say("Well done. The wave has passed.");
            return;
          }
        }
        requestAnimationFrame(frame);
      };
      requestAnimationFrame(frame);
    });
  }

  /* ---------- feed-cost calculator ---------- */
  const range = $("#mins");
  if (range) {
    const out = $("#mins-out"), days = $("#days"), weeks = $("#weeks"), ten = $("#ten");
    const fmt = (m) => (m < 60 ? `${m} min` : m % 60 ? `${Math.floor(m / 60)} h ${m % 60} min` : `${m / 60} h`);
    const update = () => {
      const m = Number(range.value);
      const perYear = (m * 365) / 60 / 24;                                  // full 24-hour days
      const awakeWeeks = (m * 365) / 60 / 16 / 7;                             // weeks of 16 waking hours
      out.textContent = fmt(m);
      days.textContent = Math.round(perYear);
      weeks.textContent = awakeWeeks >= 1.5 ? `${Math.round(awakeWeeks)} weeks` : `${Math.round(awakeWeeks * 7)} days`;
      ten.textContent = `${Math.round(perYear * 10)} days`;
      range.style.setProperty("--fill", `${((m - range.min) / (range.max - range.min)) * 100}%`);
      range.setAttribute("aria-valuetext", `${fmt(m)} a day`);
    };
    range.addEventListener("input", update);
    update();
  }

  /* ---------- gold dust in the hero ---------- */
  const dust = $(".dust");
  if (dust && !reduced) {
    const ctx = dust.getContext("2d");
    let w = 0, h = 0, motes = [], on = true;
    const size = () => {
      const r = Math.min(2, devicePixelRatio || 1);
      w = dust.clientWidth; h = dust.clientHeight;
      dust.width = w * r; dust.height = h * r;
      ctx.setTransform(r, 0, 0, r, 0, 0);
      const count = Math.round(Math.min(70, (w * h) / 16000));
      motes = Array.from({ length: count }, () => ({
        x: Math.random() * w, y: Math.random() * h,
        r: 0.6 + Math.random() * 1.6, s: 0.08 + Math.random() * 0.25,
        a: Math.random() * Math.PI * 2, tw: 0.002 + Math.random() * 0.004,
      }));
    };
    const tick = () => {
      if (!on) return;
      ctx.clearRect(0, 0, w, h);
      for (const m of motes) {
        m.y -= m.s; m.a += m.tw * 16; m.x += Math.sin(m.a) * 0.15;
        if (m.y < -4) { m.y = h + 4; m.x = Math.random() * w; }
        const alpha = 0.25 + 0.35 * (0.5 + 0.5 * Math.sin(m.a));
        ctx.beginPath(); ctx.arc(m.x, m.y, m.r, 0, Math.PI * 2);
        ctx.fillStyle = `rgba(240, 210, 150, ${alpha})`; ctx.fill();
      }
      requestAnimationFrame(tick);
    };
    size(); addEventListener("resize", size, { passive: true });
    new IntersectionObserver(([e]) => { const was = on; on = e.isIntersecting; if (on && !was) requestAnimationFrame(tick); }).observe(dust);
    requestAnimationFrame(tick);
  }

  /* ---------- drag through your day: the tree grows with the clock ---------- */
  const dayBox = $("#day");
  if (dayBox) {
    const hour = $("#hour"), time = $("#day-time"), stageEl = $("#day-stage"), say = $("#day-say");
    const imgs = [...dayBox.querySelectorAll(".day-jar img")], marks = [...dayBox.querySelectorAll(".day-marks button")];
    const STAGES = [
      [7, "Seed", "A new seed goes under your glass."],
      [9, "Sprout", "The first leaves open while you start your day."],
      [11, "Sapling", "It keeps growing as long as the day stays clean."],
      [13, "Young tree", "Half the day done. The tree is taking shape."],
      [18, "Full tree", "Fully grown. Only the end of the day is left."],
      [24, "Planted", "Your day ended clean. The tree is in your forest, for good."],
    ];
    const clock = (h) => (h >= 24 ? "Night" : `${Math.floor(h)}:${String(Math.round((h % 1) * 60)).padStart(2, "0")}`);
    let shown = -1;
    const set = (h) => {
      let i = 0;
      STAGES.forEach((st, k) => { if (h >= st[0]) i = k; });
      time.textContent = clock(h);
      if (i !== shown) {
        shown = i;
        stageEl.textContent = STAGES[i][1];
        say.textContent = STAGES[i][2];
        imgs.forEach((im, k) => im.classList.toggle("on", k === i));
        marks.forEach((m, k) => m.classList.toggle("on", k === i));
      }
      hour.style.setProperty("--fill", `${((h - 7) / 17) * 100}%`);
      hour.setAttribute("aria-valuetext", `${clock(h)}, ${STAGES[i][1]}`);
    };
    let playing = false;
    hour.addEventListener("input", () => { playing = false; set(Number(hour.value)); });
    marks.forEach((m) => m.addEventListener("click", () => { playing = false; hour.value = m.dataset.h; set(Number(m.dataset.h)); }));
    set(7);
    // Once, when it first comes into view, play the day through by itself.
    if (!reduced) new IntersectionObserver(([e], o) => {
      if (!e.isIntersecting) return;
      o.disconnect();
      playing = true;
      const t0 = performance.now(), len = 6500;
      const step = (now) => {
        if (!playing) return;
        const t = Math.min(1, (now - t0) / len), h = 7 + 17 * t;
        hour.value = h; set(h);
        if (t < 1) requestAnimationFrame(step); else playing = false;
      };
      setTimeout(() => requestAnimationFrame(step), 500);
    }, { threshold: 0.3 }).observe(dayBox);
  }

  /* ---------- the scrolling tour: the step in the middle of the screen picks the phone screen ---------- */
  const tour = $(".tour-in");
  if (tour) {
    const steps = [...tour.querySelectorAll(".tour-steps li")], scr = [...tour.querySelectorAll(".tour-phone .scr")];
    const pick = (i) => { steps.forEach((s, k) => s.classList.toggle("on", k === i)); scr.forEach((s, k) => s.classList.toggle("on", k === i)); };
    pick(0);
    const io2 = new IntersectionObserver((entries) => entries.forEach((e) => { if (e.isIntersecting) pick(steps.indexOf(e.target)); }),
      { rootMargin: "-45% 0px -45% 0px" });
    steps.forEach((s) => io2.observe(s));
  }

  /* ---------- the urge wave: dots sit on the curve, the line draws itself once ---------- */
  const fig = $(".wave-fig");
  if (fig) {
    const svg = $(".wave", fig), line = $(".w-line", fig);
    const len = line.getTotalLength();
    fig.style.setProperty("--len", len);
    const place = () => {
      const box = svg.getBoundingClientRect(), sy = box.height / 300;
      fig.querySelectorAll(".w-steps li").forEach((li) => {
        const x = (parseFloat(getComputedStyle(li).getPropertyValue("--x")) / 100) * 1000;
        let lo = 0, hi = len;
        for (let i = 0; i < 24; i++) { const mid = (lo + hi) / 2; if (line.getPointAtLength(mid).x < x) lo = mid; else hi = mid; }
        li.style.setProperty("--y", `${line.getPointAtLength(lo).y * sy}px`);
      });
    };
    place(); addEventListener("resize", place, { passive: true });
    new IntersectionObserver(([e], o) => { if (e.isIntersecting) { fig.classList.add("drawn"); o.disconnect(); } }, { threshold: 0.3 }).observe(fig);
  }

  /* ---------- phone join bar: shown between the hero form and the last form ---------- */
  const dock = $(".dock");
  if (dock) {
    let pastHero = false, atEnd = false;
    const sync = () => dock.classList.toggle("show", pastHero && !atEnd);
    new IntersectionObserver(([e]) => { pastHero = !e.isIntersecting && e.boundingClientRect.top < 0; sync(); }).observe($("#join"));
    new IntersectionObserver(([e]) => { atEnd = e.isIntersecting; sync(); }).observe($("#end"));
  }

  /* ---------- bar border once scrolled, reveal on scroll ---------- */
  const bar = $(".bar");
  const onScroll = () => bar.classList.toggle("scrolled", scrollY > 8);
  addEventListener("scroll", onScroll, { passive: true }); onScroll();

  const io = new IntersectionObserver((entries) => entries.forEach((e) => {
    if (!e.isIntersecting) return;
    const items = [...e.target.parentElement.children].filter((x) => x.classList.contains("rv"));
    e.target.style.transitionDelay = `${Math.max(0, items.indexOf(e.target)) * 70}ms`;
    e.target.classList.add("in");
    io.unobserve(e.target);
  }), { rootMargin: "0px 0px -8% 0px" });
  document.querySelectorAll(".rv").forEach((el) => io.observe(el));

  /* ---------- the waitlist: join, two optional questions, place in line and an invite link ---------- */
  const card = $("#join");
  if (card) {
    const KEY = "unlure-join";
    const store = { get() { try { return JSON.parse(localStorage.getItem(KEY) || "null"); } catch { return null; } },
                    set(v) { try { localStorage.setItem(KEY, JSON.stringify(v)); } catch {} },
                    clear() { try { localStorage.removeItem(KEY); } catch {} } };
    const ss = { get(k) { try { return sessionStorage.getItem(k) || ""; } catch { return ""; } },
                 set(k, v) { try { sessionStorage.setItem(k, v); } catch {} } };
    const params = new URLSearchParams(location.search);
    if (/^[a-z2-9]{6}$/i.test(params.get("r") || "")) ss.set("unlure-invite", params.get("r").toLowerCase());
    if (params.get("ref")) ss.set("unlure-src", params.get("ref").slice(0, 40));
    if (ss.get("unlure-invite")) $("#wl-invite").hidden = false;
    const conf = params.get("confirmed");
    if (conf === "1" || conf === "0") {
      const note = $("#wl-confirmed");
      note.textContent = conf === "1" ? "Email confirmed. Your place is safe." : "That confirmation link did not work. Join again with the same email to see your place.";
      note.classList.toggle("bad", conf === "0");
      note.hidden = false;
    }

    const panes = [$("#wl-1"), $("#wl-2"), $("#wl-3")];
    const f1 = panes[0], f2 = panes[1];
    const email = $("#wl-email"), msg = f1.querySelector(".msg"), joinBtn = f1.querySelector("button[type=submit]");
    const show = (i, focus) => { panes.forEach((p, k) => { p.hidden = k !== i; }); if (focus) focus.focus({ preventScroll: true }); };
    // A wrong email also marks the field (set where it is found), so it is heard on the input too.
    const say = (text, kind) => {
      msg.textContent = text; msg.className = "msg " + (kind || "");
      email.removeAttribute("aria-invalid");
    };
    // Changing panes moves focus to a button, so the result itself is spoken from here.
    const announce = (text) => { const live = $("#wl-live"); if (live) live.textContent = text; };
    const NEXT3 = {
      ios: "Early 2027: Unlure for iPhone opens, and we write to you first",
      other: "1 January: Unlure opens and you plant your first seed",
    };

    // Guess the device from the browser; the person can change it with one tap.
    const ua = navigator.userAgent || "";
    const guess = /Android/i.test(ua) ? "android" : /iPhone|iPad|iPod/i.test(ua) || (/Macintosh/.test(ua) && navigator.maxTouchPoints > 1) ? "ios" : /Macintosh/.test(ua) ? "mac" : /Windows|Linux|CrOS/.test(ua) ? "browser" : "android";
    f1.querySelector(`input[name=platform][value=${guess}]`).checked = true;
    const HINTS = {
      android: "Use the Google account on your Android phone, so we can invite you to the early test.",
      ios: "iPhone comes in early 2027. Use your Apple ID email, so we can invite you to the iPhone test.",
      mac: "We will write when the free Mac beta is ready to download.",
      browser: "We will write when the extension is ready for Chrome, Edge and Brave.",
    };
    const platform = () => (f1.querySelector("input[name=platform]:checked") || {}).value || "android";
    const hint = () => { $("#wl-hint").textContent = HINTS[platform()]; };
    f1.querySelectorAll("input[name=platform]").forEach((r) => r.addEventListener("change", hint));
    hint();

    // Typo help for the most common email providers (gmial.com, hotmial.com, gmx.dee ...).
    const DOMAINS = ["gmail.com", "googlemail.com", "outlook.com", "hotmail.com", "live.com", "yahoo.com", "icloud.com", "me.com", "proton.me", "protonmail.com", "gmx.de", "gmx.net", "web.de", "t-online.de", "aol.com", "orange.fr", "free.fr", "libero.it", "hotmail.fr", "hotmail.co.uk", "yahoo.fr", "outlook.de"];
    const dist = (a, b) => { const d = Array.from({ length: a.length + 1 }, (_, i) => [i]); for (let j = 1; j <= b.length; j++) d[0][j] = j;
      for (let i = 1; i <= a.length; i++) for (let j = 1; j <= b.length; j++) d[i][j] = Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + (a[i - 1] === b[j - 1] ? 0 : 1)); return d[a.length][b.length]; };
    const suggest = (v) => {
      const m = v.trim().toLowerCase().match(/^([^@\s]+)@([^@\s]+)$/);
      if (!m || DOMAINS.includes(m[2])) return "";
      let best = "", bestD = 3;
      for (const d of DOMAINS) { const x = dist(m[2], d); if (x < bestD) { bestD = x; best = d; } }
      return best && bestD <= 2 ? `${m[1]}@${best}` : "";
    };
    const typo = $("#wl-typo"), fix = $("#wl-typo-fix");
    const checkTypo = () => { const s = suggest(email.value); fix.textContent = s; typo.hidden = !s; };
    email.addEventListener("blur", checkTypo);
    email.addEventListener("input", () => { if (!typo.hidden) checkTypo(); if (msg.classList.contains("err")) say(""); });
    fix.addEventListener("click", () => { email.value = fix.textContent; typo.hidden = true; email.focus(); });

    fetch("/api/stats").then((r) => r.json()).then((s) => {
      if (s && s.count) { $("#wl-count-n").textContent = Number(s.count).toLocaleString("en"); $("#wl-count").hidden = false; }
    }).catch(() => {});

    const fill = (st) => {
      card.querySelectorAll(".wl-place-n").forEach((el) => { el.textContent = "#" + Number(st.place || 0).toLocaleString("en"); });
      const link = `unlure.app/r/${st.code}`;
      $("#wl-link").value = link;
      $("#wl-invited").textContent = st.invited || 0;
      const text = "Have a look at Unlure. It opens on 1 January: ";
      $("#wl-wa").href = "https://wa.me/?text=" + encodeURIComponent(text + "https://" + link);
      $("#wl-tg").href = "https://t.me/share/url?url=" + encodeURIComponent("https://" + link) + "&text=" + encodeURIComponent(text.trim());
      $("#wl-x").href = "https://x.com/intent/post?text=" + encodeURIComponent(text + "https://" + link);
      $("#wl-next-2").hidden = st.platform !== "android";
      $("#wl-next-3").textContent = NEXT3[st.platform === "ios" ? "ios" : "other"];
      $("#wl-brand").hidden = st.platform !== "android";
      $("#wl-again").hidden = !st.again;
      $("#wl-check").hidden = !st.confirm;
      $("#wl-invite").hidden = true;   // the friend has their bump now
    };
    const ERRORS = {
      email: "That email doesn’t look right. Check it and try again.",
      platform: "Pick the device you use most, then try again.",
      origin: "Please join from unlure.app.",
      server: "Something went wrong on our side. Please try again in a minute.",
      network: "You seem to be offline. Check your connection and try again.",
    };

    f1.addEventListener("submit", async (event) => {
      event.preventDefault();
      if (joinBtn.disabled) return;
      const value = email.value.trim();
      if (!/^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(value) || value.length > 200) { say(ERRORS.email, "err"); email.setAttribute("aria-invalid", "true"); email.focus(); return; }
      // The device as it was when Join was pressed; the answer can take a while on a slow line.
      const chosen = platform();
      joinBtn.disabled = true; joinBtn.textContent = "Joining…"; f1.setAttribute("aria-busy", "true"); say("");
      let out = {}, res;
      try {
        res = await fetch("/api/join", {
          method: "POST", headers: { "content-type": "application/json" },
          body: JSON.stringify({ email: value, platform: chosen, consent: "yes", website: f1.website.value,
            ref: ss.get("unlure-invite"), source: ss.get("unlure-src"), lang: (navigator.language || "").slice(0, 12) }),
        });
        out = await res.json().catch(() => ({}));
      } catch { out = { error: "network" }; }
      joinBtn.disabled = false; joinBtn.textContent = "Join"; f1.removeAttribute("aria-busy");
      if (!out.ok) { say(ERRORS[out.error] || ERRORS.server, "err"); if (out.error === "email") email.setAttribute("aria-invalid", "true"); return; }
      if (out.bot) return;
      const st = { code: out.code, place: out.place, invited: out.invited || 0, platform: chosen, again: !!out.existed, confirm: !!out.confirm };
      store.set({ code: st.code, place: st.place, invited: st.invited, platform: st.platform });
      fill(st);
      announce((st.again ? "You were already on the waitlist. " : "You’re on the waitlist. ") + "Your place in line: " + Number(st.place || 0).toLocaleString("en") + "."
        + (st.confirm ? " Check your inbox to confirm." : ""));
      if (out.key && !out.existed) { f2.dataset.key = out.key; show(1, f2.querySelector("input")); }
      else show(2, $("#wl-copy"));
    });

    const finish = () => show(2, $("#wl-copy"));
    $("#wl-skip").addEventListener("click", finish);
    f2.addEventListener("submit", async (event) => {
      event.preventDefault();
      const pick = (n) => (f2.querySelector(`input[name=${n}]:checked`) || {}).value || "";
      if (pick("phone_brand") || pick("heard")) {
        try {
          const res = await fetch("/api/details", { method: "POST", headers: { "content-type": "application/json" },
            body: JSON.stringify({ key: f2.dataset.key, phone_brand: pick("phone_brand"), heard: pick("heard") }) });
          const out = await res.json().catch(() => ({}));
          if (out.ok) { const st = Object.assign(store.get() || {}, { place: out.place, invited: out.invited }); store.set(st); fill(st); }
        } catch {}
      }
      finish();
    });

    $("#wl-copy").addEventListener("click", async () => {
      const input = $("#wl-link"), btn = $("#wl-copy");
      try { await navigator.clipboard.writeText("https://" + input.value); btn.textContent = "Copied"; }
      catch { input.select(); btn.textContent = "Selected, copy it"; }
      setTimeout(() => { btn.textContent = "Copy link"; }, 2200);
    });

    // Someone else on this browser, or a second address: start again.
    $("#wl-reset").addEventListener("click", () => {
      store.clear(); f1.reset(); f2.reset();
      f1.querySelector(`input[name=platform][value=${guess}]`).checked = true; hint();
      typo.hidden = true; say(""); announce(""); $("#wl-invite").hidden = !ss.get("unlure-invite"); show(0, email);
    });

    // Back again: show the place in line, refreshed from the server.
    const saved = store.get();
    if (saved && saved.code) {
      fill(saved); show(2);
      fetch("/api/me?c=" + encodeURIComponent(saved.code)).then((r) => r.json()).then((out) => {
        if (out.ok) { Object.assign(saved, { place: out.place, invited: out.invited }); store.set(saved); fill(saved); }
        else if (out.error === "code") { store.clear(); show(0); }   // the code is gone: let them join again
      }).catch(() => {});
    }
  }
})();
