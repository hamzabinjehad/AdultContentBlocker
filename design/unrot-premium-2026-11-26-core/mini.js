// Mini onboardings: the first time in a place, a hand shows the one thing to do. Real screenshots underneath.
// hint: [x%, y%, hole size px (or [w,h]), hand move, caption y%, title, text]
const PLACES = [
  ["Breathe", "real/breathe.png", [[50, 29, 300, "follow", 66, "Breathe with the flower", "In as it opens, out as it closes. Nothing to tap."], [76, 9, [170, 56], "tap", 16, "Two ways to breathe", "Sigh calms fastest. Even 4·6 is slower and steadier."], [11, 9, 64, "tap", 16, "Leave any time", "Even one breath counts."]],
    ["التنفّس", "أول مرة فقط: اليد «تتنفّس» مع الزهرة حتى يفهم المستخدم أنه لا يضغط شيئاً، فقط يتبع. ثم تُريه طريقتَي التنفّس وزر الخروج.", ["تنفّس مع الزهرة", "طريقتان: Sigh أو Even", "اخرج متى شئت"]]],
  ["Focus: choosing the time", "real/focus-dial.png", [[50, 45, 290, "turn", 70, "Turn the dial", "Drag the gold dot round, from 10 to 120 minutes."], [50, 64, [250, 56], "tap", 71, "Or take a usual length", "25, 50 or 90 minutes."], [50, 90, [320, 70], "tap", 68, "Then say it", "The button starts one breath, then the ring."]],
    ["التركيز: اختيار المدة", "اليد تدور حول القرص لتُري أن النقطة الذهبية تُسحب، ثم تشير إلى الأزرار السريعة وزر البدء.", ["أدر القرص", "أو اختر مدة معتادة", "ثم ابدأ"]]],
  ["Focus: while it runs", "real/focus-ring.png", [[50, 52, 300, "follow", 22, "Now put the phone down", "The plant grows while the ring empties. Feeds stay closed."], [20, 91, 96, "tap", 68, "A sound to stay with", "Rain, wind, a deep hum, or silence."], [50, 91, 96, "hold", 68, "Hold to leave", "A full second, so leaving is a choice."]],
    ["التركيز: أثناء الجلسة", "هذه هي التلميحات الثلاث المبنيّة أصلاً في التطبيق، لكن مع يد تُري الحركة: ضغطة للصوت، وضغطة مطوّلة للخروج.", ["ضع الهاتف جانباً", "اختر صوتاً", "اضغط مطوّلاً للخروج"]]],
  ["Today", "real/today.png", [[50, 37, 250, "tap", 62, "This is your plant", "It grows with the time you take back. Tap it to see the stages."], [50, 80, [320, 70], "tap", 56, "Help now", "For a hard moment. One tap, one breath."], [16, 71, 110, "tap", 46, "Breathe any time", "You do not have to wait for an urge."]],
    ["اليوم", "جولة قصيرة على الشاشة الحقيقية بدل شرحها في الإعداد: الجرّة، زر المساعدة، والتنفّس.", ["هذه نبتتك", "زر المساعدة", "تنفّس متى شئت"]]],
  ["Shield", "real/shield-reasons.png", [[50, 52, [320, 76], "tap", 62, "Close the next pane", "One button. Android asks once, then it is done."], [86, 36, 84, "tap", 44, "A switch per pane", "Each line under it says what the switch is for."]],
    ["الدرع", "اليد تشير إلى الزر الوحيد المطلوب الآن، ثم إلى المفاتيح.", ["أغلق اللوح التالي", "مفتاح لكل لوح"]]],
  ["A new rule", "real/rule-sentence.png", [[39, 23, [96, 50], "tap", 40, "Tap a gold word", "It changes: pause before, limit, close."], [34, 28, [300, 50], "tap", 40, "Read it aloud", "If the sentence sounds right, the rule is right."], [50, 90, [320, 70], "tap", 68, "Save this rule", "It starts at once."]],
    ["قاعدة جديدة", "أكثر مكان يحتار فيه المستخدم. اليد تضغط الكلمة الذهبية لتُري أنها تتغيّر.", ["اضغط كلمة ذهبية", "اقرأها بصوتك", "احفظ القاعدة"]]],
  ["Seed box", "real/seedbox.png", [[50, 27, [108, 124], "tap", 52, "Your next tree", "The gold frame is the one coming next. Tap any tree to see it."]],
    ["صندوق البذور", "تلميح واحد يكفي: الإطار الذهبي هو الشجرة القادمة.", ["شجرتك القادمة"]]]
];
const shot = document.getElementById("shot"), hole = document.getElementById("hole"), hnd = document.getElementById("hnd"), cap = document.getElementById("cap");
let pi = 0, hi = 0;
function draw() { const [name, img, hints, ar] = PLACES[pi]; document.getElementById("pic").src = img;
  document.getElementById("places").innerHTML = PLACES.map((p, i) => `<button class="pl ${i === pi ? "on" : ""}" data-i="${i}"><span>${p[0]}</span><i>${p[2].length} ${p[2].length > 1 ? "hints" : "hint"}</i></button>`).join("");
  document.getElementById("say").innerHTML = `<h2>${ar[0]}</h2><p>${ar[1]}</p><ul>${ar[2].map(x => `<li>${x}</li>`).join("")}</ul><p class="rule">القاعدة: تظهر مرة واحدة فقط في كل مكان، تلميحاً واحداً في كل مرة، وتُتخطّى بضغطة. من «أنت» يمكن إعادتها. لا تظهر أبداً فوق لحظة صعبة (صفحة مغلقة أو زر المساعدة).</p>`;
  if (hi >= hints.length) { shot.classList.add("done"); document.getElementById("cnt").textContent = "Done. The place is yours."; return; }
  shot.classList.remove("done"); const [x, y, d, mv, cy, t, s] = hints[hi]; const wide = Array.isArray(d);
  hole.style.cssText = `--x:${x}%;--y:${y}%;--d:${wide ? d[1] : d}px;${wide ? `--w:${d[0]}px;--r:${Math.min(28, d[1] / 2)}px;` : ""}`; hole.className = "hole" + (wide ? " w" : "");
  hnd.style.cssText = `--x:${x}%;--y:${y}%`; hnd.className = "hnd " + mv; cap.style.cssText = `--cy:${cy}%`;
  cap.innerHTML = `<b>${t}</b><span>${s}</span><em>${hi + 1} of ${hints.length} · tap to go on</em>`; document.getElementById("cnt").textContent = `${name}: hint ${hi + 1} of ${hints.length}`; }
shot.onclick = () => { hi++; draw(); };
document.getElementById("places").onclick = e => { const b = e.target.closest(".pl"); if (b) { pi = +b.dataset.i; hi = 0; draw(); } };
document.getElementById("again").onclick = () => { hi = 0; draw(); };
pi = Math.min(PLACES.length - 1, +new URLSearchParams(location.search).get("p") || 0); draw();
