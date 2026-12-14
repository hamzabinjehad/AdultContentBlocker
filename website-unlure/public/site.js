// unlure.app: the waitlist forms and a gentle reveal. Cloudflare Turnstile checks signups.
(() => {
  window.__unlure = true;
  // One anonymous interaction count per homepage load. Never send the event itself.
  if (document.getElementById("wl-1")) {
    const count = event => {
      if (!event.isTrusted || document.hidden) return;
      for (const type of ["pointerdown", "keydown", "wheel"]) window.removeEventListener(type, count);
      fetch("/api/engaged", { method: "POST", credentials: "omit", keepalive: true }).catch(() => {});
    };
    for (const type of ["pointerdown", "keydown", "wheel"]) window.addEventListener(type, count, { passive: true });
  }
  const $ = (s, el = document) => el.querySelector(s);

  const motionQuery = typeof matchMedia === "function" ? matchMedia("(prefers-reduced-motion: reduce)") : null;
  const reducedMotion = () => !!motionQuery && motionQuery.matches;

  /* ---------- bar, reading progress and quiet reveal on scroll ---------- */
  const bar = $(".bar");
  const progress = $(".scroll-progress");
  const countdown = $("#countdown");
  let scrollFrame = 0;
  const onScroll = () => {
    scrollFrame = 0;
    if (bar) bar.classList.toggle("scrolled", window.scrollY > 8);
    if (countdown) countdown.classList.toggle("show", window.scrollY > innerHeight * .9 && window.scrollY + innerHeight < document.documentElement.scrollHeight - 400);
    if (progress) {
      const distance = Math.max(1, document.documentElement.scrollHeight - innerHeight);
      progress.style.transform = `scaleX(${Math.min(1, Math.max(0, scrollY / distance))})`;
    }
  };
  const queueScroll = () => { if (!scrollFrame) scrollFrame = requestAnimationFrame(onScroll); };
  addEventListener("scroll", queueScroll, { passive: true });
  addEventListener("resize", queueScroll, { passive: true });
  onScroll();

  const reveals = [...document.querySelectorAll(".rv")];
  const revealAll = () => reveals.forEach((el) => {
    el.style.transitionDelay = "0ms";
    el.classList.add("in");
  });
  if (reducedMotion() || !("IntersectionObserver" in window)) {
    revealAll();
  } else {
    const io = new IntersectionObserver((entries) => entries.forEach((entry) => {
      if (!entry.isIntersecting) return;
      const items = [...entry.target.parentElement.children].filter((x) => x.classList.contains("rv"));
      const position = Math.max(0, items.indexOf(entry.target));
      entry.target.style.transitionDelay = `${Math.min(position, 3) * 45}ms`;
      entry.target.classList.add("in");
      io.unobserve(entry.target);
    }), { rootMargin: "0px 0px -6% 0px", threshold: 0.04 });
    reveals.forEach((el) => io.observe(el));
    if (motionQuery && motionQuery.addEventListener) motionQuery.addEventListener("change", (event) => {
      if (event.matches) { io.disconnect(); revealAll(); }
    });
  }

  /* Opal-inspired scroll statement: each word brightens in reading order. The full sentence
     remains readable before and without JavaScript, and reduced-motion users see it at full strength. */
  const wordBlocks = [...document.querySelectorAll("[data-word-reveal]")].map((el) => {
    const text = el.textContent.trim().replace(/\s+/g, " ");
    el.setAttribute("aria-label", text);
    el.innerHTML = text.split(" ").map((word) => `<span class="reveal-word" aria-hidden="true">${word}</span>`).join(" ");
    return { el, section: el.closest(".feat, .say, .manifesto"), words: [...el.querySelectorAll(".reveal-word")] };
  });
  let wordFrame = 0;
  const drawWords = () => {
    wordFrame = 0;
    wordBlocks.forEach(({ el, section, words }) => {
      const rect = (section || el).getBoundingClientRect();
      const longScene = section && rect.height > innerHeight * 1.5;
      const start = longScene ? .82 : .9;
      const duration = longScene ? 1.85 : .95;
      const amount = reducedMotion() ? 1 : Math.min(1, Math.max(0, (innerHeight * start - rect.top) / (innerHeight * duration)));
      words.forEach((word, index) => {
        const local = Math.min(1, Math.max(0, amount * (words.length + 3) - index));
        word.style.opacity = String(.4 + .6 * local);
      });
    });
  };
  const queueWords = () => { if (!wordFrame) wordFrame = requestAnimationFrame(drawWords); };
  if (wordBlocks.length) {
    addEventListener("scroll", queueWords, { passive: true });
    addEventListener("resize", queueWords, { passive: true });
    if (motionQuery && motionQuery.addEventListener) motionQuery.addEventListener("change", queueWords);
    drawWords();
  }

  /* A small, interruptible tilt gives the real product screens depth on precise pointers. */
  const phoneStage = $(".top-phones");
  if (phoneStage && typeof matchMedia === "function" && matchMedia("(pointer: fine)").matches) {
    let tiltFrame = 0, latestPointer;
    phoneStage.addEventListener("pointermove", (event) => {
      latestPointer = event;
      if (tiltFrame) return;
      tiltFrame = requestAnimationFrame(() => {
        tiltFrame = 0;
        if (reducedMotion()) return;
        const rect = phoneStage.getBoundingClientRect();
        const x = (latestPointer.clientX - rect.left) / rect.width - .5;
        const y = (latestPointer.clientY - rect.top) / rect.height - .5;
        phoneStage.style.setProperty("--phone-y", `${x * 3.2}deg`);
        phoneStage.style.setProperty("--phone-x", `${y * -2.4}deg`);
      });
    });
    phoneStage.addEventListener("pointerleave", () => {
      phoneStage.style.setProperty("--phone-y", "0deg");
      phoneStage.style.setProperty("--phone-x", "0deg");
    });
  }

  /* Cinematic product chapters: one bounded scroll value moves each real app visual.
     Text stays readable, only transforms/glow change, and reduced motion gets a static layout. */
  const sceneVisuals = [...document.querySelectorAll(".feat .vis, .say .vis")];
  let sceneFrame = 0;
  const drawScenes = () => {
    sceneFrame = 0;
    const still = reducedMotion();
    sceneVisuals.forEach((visual) => {
      const section = visual.closest(".feat, .say");
      const rect = section.getBoundingClientRect();
      const progress = Math.min(1, Math.max(0, (innerHeight - rect.top) / (innerHeight + rect.height)));
      const entrance = Math.min(1, Math.max(0, (innerHeight - rect.top) / (innerHeight * .72)));
      visual.style.setProperty("--scene-y", still ? "0px" : `${(0.5 - progress) * 120}px`);
      visual.style.setProperty("--scene-scale", still ? "1" : String(.9 + .1 * entrance));
      visual.style.setProperty("--scene-glow", still ? ".55" : String(.25 + .55 * entrance));
    });
  };
  const queueScenes = () => { if (!sceneFrame) sceneFrame = requestAnimationFrame(drawScenes); };
  if (sceneVisuals.length) {
    addEventListener("scroll", queueScenes, { passive: true });
    addEventListener("resize", queueScenes, { passive: true });
    if (motionQuery && motionQuery.addEventListener) motionQuery.addEventListener("change", queueScenes);
    drawScenes();
  }

  /* ---------- waitlist: email first, optional multi-platform details, place and invite link ---------- */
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
    const JOIN_HTML = joinBtn.innerHTML;
    const show = (i, focus) => {
      panes.forEach((pane, k) => { pane.hidden = k !== i; });
      const pane = panes[i];
      // Focus moves immediately; the visual transition never holds up the next task.
      if (focus) focus.focus({ preventScroll: true });
      if (focus && !reducedMotion() && typeof pane.animate === "function") {
        pane.animate([{ opacity: 0, transform: "translateY(8px)" }, { opacity: 1, transform: "translateY(0)" }],
          { duration: 220, easing: "cubic-bezier(.2,.7,.2,1)" });
      }
    };
    document.querySelectorAll('a[href="#join"]').forEach((link) => link.addEventListener("click", () => {
      setTimeout(() => {
        const target = !f1.hidden ? email : !panes[2].hidden ? $("#wl-copy") : f2.querySelector("button[type=submit]");
        if (target) target.focus({ preventScroll: true });
      }, reducedMotion() ? 0 : 280);
    }));
    // A wrong email also marks the field (set where it is found), so it is heard on the input too.
    const say = (text, kind) => {
      msg.textContent = text; msg.className = "msg " + (kind || "");
      email.removeAttribute("aria-invalid");
    };
    // Changing panes moves focus to a button, so the result itself is spoken from here.
    const announce = (text) => { const live = $("#wl-live"); if (live) live.textContent = text; };
    const releaseNote = $("#wl-next-3").textContent;

    // Start with a device guess so the first step only needs an email. After joining, the
    // person can choose every device they use; the worker stores the validated list as CSV.
    const ua = navigator.userAgent || "";
    const guess = /Android/i.test(ua) ? "android" : /iPhone|iPad|iPod/i.test(ua) || (/Macintosh/.test(ua) && navigator.maxTouchPoints > 1) ? "ios" : /Macintosh/.test(ua) ? "mac" : /Windows/.test(ua) ? "windows" : /Linux|CrOS/.test(ua) ? "browser" : "android";
    const platformList = (value) => (Array.isArray(value) ? value : String(value || "").split(",")).filter((x) => ["android", "ios", "mac", "windows", "browser"].includes(x));
    const setPlatforms = (value) => {
      const chosen = platformList(value);
      f2.querySelectorAll("input[name=platforms]").forEach((input) => { input.checked = chosen.includes(input.value); });
      $("#wl-brand").hidden = !chosen.includes("android");
    };
    f2.querySelectorAll("input[name=platforms]").forEach((input) => input.addEventListener("change", () => {
      const chosen = [...f2.querySelectorAll("input[name=platforms]:checked")].map((x) => x.value);
      $("#wl-brand").hidden = !chosen.includes("android");
    }));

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
    fix.addEventListener("click", () => {
      email.value = fix.textContent; typo.hidden = true; fix.textContent = "";
      email.focus({ preventScroll: true }); announce("Email address corrected.");
    });

    fetch("/api/stats").then((r) => r.json()).then((s) => {
      if (s && s.count) { $("#wl-count-n").textContent = Number(s.count).toLocaleString("en"); $("#wl-count").hidden = false; }
    }).catch(() => {});

    const fill = (st) => {
      card.querySelectorAll(".wl-place-n").forEach((el) => { el.textContent = "#" + Number(st.place || 0).toLocaleString("en"); });
      const link = `unlure.app/r/${st.code}`;
      $("#wl-link").value = link;
      $("#wl-invited").textContent = st.invited || 0;
      const text = $('meta[property="og:description"]').content + " ";
      $("#wl-wa").href = "https://wa.me/?text=" + encodeURIComponent(text + "https://" + link);
      $("#wl-tg").href = "https://t.me/share/url?url=" + encodeURIComponent("https://" + link) + "&text=" + encodeURIComponent(text.trim());
      $("#wl-x").href = "https://x.com/intent/post?text=" + encodeURIComponent(text + "https://" + link);
      const platforms = platformList(st.platform);
      $("#wl-next-2").hidden = !platforms.includes("android");
      $("#wl-next-3").textContent = platforms.includes("mac") && !platforms.includes("android")
        ? "Unlure for Mac is coming soon. There’s no release date yet."
        : releaseNote;
      $("#wl-brand").hidden = !platforms.includes("android");
      $("#wl-again").hidden = !st.again;
      $("#wl-check").hidden = !st.confirm;
      $("#wl-invite").hidden = true;   // the friend has their bump now
    };
    const ERRORS = {
      email: "That email doesn’t look right. Check it and try again.",
      platform: "Pick the device you use most, then try again.",
      challenge: "Please complete the security check and try again. If it doesn’t load, refresh the page.",
      domain: "This domain doesn’t appear to receive email. Check the spelling.",
      origin: "Please join from unlure.app.",
      server: "Something went wrong on our side. Please try again in a minute.",
      network: "You seem to be offline. Check your connection and try again.",
    };

    f1.addEventListener("submit", async (event) => {
      event.preventDefault();
      if (joinBtn.disabled) return;
      const value = email.value.trim();
      if (!/^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(value) || value.length > 200) { say(ERRORS.email, "err"); email.setAttribute("aria-invalid", "true"); email.focus(); return; }
      // The guessed device keeps the existing join contract; it can be refined on the next step.
      const token = new FormData(f1).get("cf-turnstile-response");
      if (!token) { say(ERRORS.challenge, "err"); return; }
      const chosen = guess;
      joinBtn.disabled = true; joinBtn.textContent = "Joining…"; f1.setAttribute("aria-busy", "true"); say("");
      let out = {}, res;
      try {
        res = await fetch("/api/join", {
          method: "POST", headers: { "content-type": "application/json" },
          body: JSON.stringify({ token, email: value, platform: chosen, consent: "yes", website: f1.website.value,
            ref: ss.get("unlure-invite"), source: ss.get("unlure-src"), lang: (navigator.language || "").slice(0, 12) }),
        });
        out = await res.json().catch(() => ({}));
      } catch { out = { error: "network" }; }
      window.turnstile?.reset();
      joinBtn.disabled = false; joinBtn.innerHTML = JOIN_HTML; f1.removeAttribute("aria-busy");
      if (!out.ok) { say(ERRORS[out.error] || ERRORS.server, "err"); if (out.error === "email") email.setAttribute("aria-invalid", "true"); return; }
      if (out.bot) return;
      const st = { code: out.code, place: out.place, invited: out.invited || 0, platform: chosen, again: !!out.existed, confirm: !!out.confirm };
      store.set({ code: st.code, place: st.place, invited: st.invited, platform: st.platform });
      fill(st);
      announce((st.again ? "You were already on the waitlist. " : "You’re on the waitlist. ") + "Your place in line: " + Number(st.place || 0).toLocaleString("en") + "."
        + (st.confirm ? " Check your inbox to confirm." : ""));
      if (out.key && !out.existed) { f2.dataset.key = out.key; setPlatforms(chosen); show(1, f2.querySelector("input")); }
      else show(2, $("#wl-copy"));
    });

    const finish = () => show(2, $("#wl-copy"));
    $("#wl-skip").addEventListener("click", finish);
    const detailsBtn = f2.querySelector("button[type=submit]");
    f2.addEventListener("submit", async (event) => {
      event.preventDefault();
      if (detailsBtn.disabled) return;
      const pick = (n) => (f2.querySelector(`input[name=${n}]:checked`) || {}).value || "";
      const platforms = [...f2.querySelectorAll("input[name=platforms]:checked")].map((input) => input.value);
      let detailsNote = "";
      if (platforms.length || pick("phone_brand") || pick("heard")) {
        detailsBtn.disabled = true; detailsBtn.textContent = "Saving…"; f2.setAttribute("aria-busy", "true");
        try {
          const res = await fetch("/api/details", { method: "POST", headers: { "content-type": "application/json" },
            body: JSON.stringify({ key: f2.dataset.key, platforms, phone_brand: pick("phone_brand"), heard: pick("heard") }) });
          const out = await res.json().catch(() => ({}));
          if (out.ok) {
            const st = Object.assign(store.get() || {}, { place: out.place, invited: out.invited, platform: out.platform || platforms.join(",") });
            store.set(st); fill(st);
          } else detailsNote = " Your place is safe, but the optional answers were not saved.";
        } catch { detailsNote = " Your place is safe, but the optional answers were not saved."; }
        detailsBtn.disabled = false; detailsBtn.textContent = "Save and continue"; f2.removeAttribute("aria-busy");
      }
      finish();
      if (detailsNote) announce(detailsNote.trim());
    });

    const copyBtn = $("#wl-copy");
    let copyTimer;
    const resetCopy = () => {
      clearTimeout(copyTimer); copyBtn.textContent = "Copy link"; copyBtn.removeAttribute("data-state");
    };
    copyBtn.addEventListener("click", async () => {
      const input = $("#wl-link");
      clearTimeout(copyTimer);
      try {
        if (!navigator.clipboard || !navigator.clipboard.writeText) throw new Error("Clipboard unavailable");
        await navigator.clipboard.writeText("https://" + input.value);
        copyBtn.textContent = "Copied ✓"; copyBtn.dataset.state = "copied";
        announce("Invite link copied to the clipboard.");
      } catch {
        input.focus({ preventScroll: true }); input.select();
        copyBtn.textContent = "Selected — press copy"; copyBtn.dataset.state = "selected";
        announce("Clipboard access is unavailable. The invite link is selected; copy it with your device.");
      }
      copyTimer = setTimeout(resetCopy, 3200);
    });

    // Someone else on this browser, or a second address: start again.
    $("#wl-reset").addEventListener("click", () => {
      store.clear(); f1.reset(); f2.reset(); resetCopy(); setPlatforms(guess);
      typo.hidden = true; fix.textContent = ""; say(""); $("#wl-confirmed").hidden = true;
      $("#wl-invite").hidden = !ss.get("unlure-invite"); show(0, email); announce("Ready for another email address.");
    });

    // Back again: show the place in line, refreshed from the server.
    const saved = store.get();
    if (saved && saved.code) {
      fill(saved); show(2);
      fetch("/api/me?c=" + encodeURIComponent(saved.code)).then((r) => r.json()).then((out) => {
        if (out.ok) { Object.assign(saved, { place: out.place, invited: out.invited }); store.set(saved); fill(saved); }
        else if (out.error === "code") {
          store.clear(); show(0);
          announce("This saved waitlist code is no longer available. Join again to receive a new place.");
        }
      }).catch(() => {});
    }
  }
})();
