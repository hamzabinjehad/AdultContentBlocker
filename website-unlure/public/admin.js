// Owner dashboard for the waitlist: asks /api/admin with the admin key and draws the counts.
(() => {
  const $ = (s) => document.querySelector(s);
  const KEY = "unlure-admin";
  const get = () => { try { return sessionStorage.getItem(KEY) || ""; } catch { return ""; } };
  const set = (v) => { try { v ? sessionStorage.setItem(KEY, v) : sessionStorage.removeItem(KEY); } catch {} };
  const fmt = (n) => Number(n || 0).toLocaleString("en");

  const table = (el, rows) => {
    el.textContent = "";
    if (!rows || !rows.length) { el.innerHTML = "<tr><td class=\"none\">Nothing yet</td></tr>"; return; }
    const max = Math.max(...rows.map((r) => r.n));
    for (const r of rows) {
      const tr = document.createElement("tr");
      const k = document.createElement("td"); k.textContent = r.k;
      const bar = document.createElement("td"); bar.className = "bar";
      const fill = document.createElement("i"); fill.style.width = `${Math.max(4, (r.n / max) * 100)}%`; bar.append(fill);
      const n = document.createElement("td"); n.className = "n"; n.textContent = fmt(r.n);
      tr.append(k, bar, n); el.append(tr);
    }
  };

  const days = (el, rows) => {
    el.textContent = "";
    const byDay = new Map((rows || []).map((r) => [r.k, r.n]));
    const out = [];
    for (let i = 59; i >= 0; i--) { const d = new Date(Date.now() - i * 864e5).toISOString().slice(0, 10); out.push([d, byDay.get(d) || 0]); }
    const max = Math.max(1, ...out.map((x) => x[1]));
    for (const [d, n] of out) {
      const b = document.createElement("i");
      b.style.height = `${(n / max) * 100}%`;
      b.title = `${d}: ${n}`;
      el.append(b);
    }
  };

  const load = async (key) => {
    const msg = $("#adm-msg");
    msg.textContent = "Loading…"; msg.className = "msg";
    try {
      const res = await fetch("/api/admin", { headers: { Authorization: `Bearer ${key}` }, cache: "no-store" });
      const out = await res.json().catch(() => ({}));
      if (!out.ok) throw new Error(out.error || res.status);
      set(key);
      $("#adm-login").hidden = true; $("#adm-out").hidden = false;
      $("#k-total").textContent = fmt(out.total); $("#k-today").textContent = fmt(out.today);
      $("#k-invited").textContent = fmt(out.invited); $("#k-confirmed").textContent = fmt(out.confirmed);
      days($("#adm-engaged"), out.engaged);
      days($("#adm-days"), out.days);
      for (const k of ["platform", "heard", "source", "brand", "lang", "inviters"]) table($(`#t-${k}`), out[k]);
    } catch (e) {
      set("");
      msg.textContent = String(e.message) === "auth" ? "That key is not right." : "Could not load the numbers. Try again.";
      msg.className = "msg err";
    }
  };

  $("#adm-login").addEventListener("submit", (e) => { e.preventDefault(); load($("#adm-key").value.trim()); });
  $("#adm-out-btn").addEventListener("click", () => { set(""); location.reload(); });
  if (get()) load(get());
})();
