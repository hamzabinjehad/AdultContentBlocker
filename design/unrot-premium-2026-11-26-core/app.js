// The whole Unrot app in order, one live phone. Loads the existing prototypes in a frame.
// [group, name, status, src, run-in-frame, Arabic title, Arabic body, Arabic list of what gets added, Arabic source line]
const H = "home.html", I = p => "ideas.html?p=" + p;
const tab = t => `closeAll(); S.tab='${t}'; render();`, mom = m => `closeAll(); S.tab='today'; render(); acts.${m}();`;
const STEPS = [
  ["The first minutes", "Plant your first sprout", "des", "first.html", "", "البداية: ازرع بيدك", "أول شاشة ليست شرحاً. تسحب البذرة إلى الأسفل فتنبت، ثم أربع لقطات قصيرة بأزرار بصوتك أنت.", ["8 شاشات بدل 31", "أزرار مثل «I will walk away» بدل «Next»", "صفحة ثقة: ماذا يقرأ التطبيق وماذا لا يقرأ أبداً"], "مصمَّمة في النموذج السابق، لم تُبنَ في التطبيق بعد."],
  ["", "Three honest questions", "built", I("q"), "", "ثلاثة أسئلة صادقة", "قبل أي إعداد يسألك التطبيق سؤالاً يجعلك تعترف لنفسك، والزر هو جوابك.", ["3 شاشات قصيرة قبل الأذونات", "كل زر بصيغة المتكلّم: «That is me»", "ساعة رملية وهاتف ودرع من أدواتنا النحاسية"], "من Forest: «هل تعرف كم تتصفح كل يوم؟»"],
  ["", "Close your glass", "built", I("sw"), "", "أغلق جرّتك", "كل الأذونات في صفحة واحدة. كل مفتاح تحته سطر يقول لماذا نحتاجه، وثلاثة أقواس فوقها تمتلئ ذهباً.", ["3 مفاتيح بدل ثلاث صفحات متفرقة", "سطر «كل شيء يبقى على هذا الهاتف»", "الزر الذهبي يستيقظ بعد أول مفتاح ويغيّر كلامه"], "من Forest: صفحة «Turn on Time Guard»."],
  ["", "This is your day", "built", I("day"), "", "هذا يومك", "لحظة إعطاء الإذن ترى يومك ساعة بساعة: التغذيات بلون، وكل شيء آخر بلون. هذه مكافأة الإذن.", ["بلاطتان: Feeds مقابل Everything else", "رسم 24 ساعة بلونين", "قائمة «ما سحبك أكثر» وزر واحد: اصنع قاعدة له", "لا مقارنة مزيّفة في اليوم الأول"], "من Forest: تقرير الاستخدام بعد الإذن مباشرة."],
  ["", "Your first rule, as a sentence", "built", I("rule"), "", "قاعدتك الأولى جملة", "القاعدة تُقرأ بصوت عالٍ: «أريد أن أتوقّف قبل إنستغرام من 20:00 إلى 07:00». تلمس الكلمة الذهبية فتتغيّر.", ["جملة واحدة بدل نموذج من خمسة حقول", "أيام الأسبوع كأزرار", "شريط اليوم يُريك أثر القاعدة قبل الحفظ"], "من Forest: «I want to limit the use of…»."],
  ["Every day", "Today", "built", H, tab("today"), "اليوم", "الجرّة في الوسط تحت المصباح، رقم واحد، الأدوات على الرف، زر ذهبي واحد للمساعدة.", [], "مبنيّة في تطبيق الأندرويد."],
  ["", "Shield", "built", H, tab("shield"), "الدرع", "الألواح الثلاثة وحالة كل واحد.", ["سيأخذ شكل المفاتيح الجديد نفسه حتى تتطابق الصفحتان"], "مبنيّة؛ التعديل الصغير جديد."],
  ["", "Rules", "built", H, tab("rules"), "القواعد", "قواعدك وأفكار لقواعد جديدة.", ["زر «إضافة» يفتح صفحة الجملة الجديدة", "كل قاعدة في القائمة تُكتب كجملة أيضاً"], "مبنيّة؛ الربط بالجملة جديد."],
  ["", "Progress", "built", H, tab("progress"), "التقدّم", "التلّة المرسومة وأشجارك، الأسبوع كصفّ أشجار، ومقياس «أقل من قبل».", ["صفحة «هذا يومك» تسكن هنا بعد اليوم الأول", "مدخل إلى صندوق البذور تحت التلّة"], "مبنيّة؛ الإضافتان جديدتان."],
  ["", "Seed box", "built", I("box"), "", "صندوق البذور", "تسعة أنواع من الأشجار. الملوّن عندك، والرمادي ينتظر يومه. اضغط أي نوع لتراه.", ["9 أنواع تُكسب بالأيام فقط", "النوع التالي بإطار ذهبي و«بعد يومين»", "نوع «Gold seam» يُكسب بعد لحظة صعبة", "لا عملات ولا شراء"], "من Forest: متجر النباتات، بلا المتجر."],
  ["", "You", "built", H, tab("you"), "أنت", "اسمك، جرّتك، وأرقامك الحقيقية فقط.", [], "مبنيّة في تطبيق الأندرويد."],
  ["Moments", "A closed page", "built", H, mom("blocked"), "صفحة مغلقة", "عند فتح صفحة ممنوعة: درع داخل حلقة، وزر ذهبي واحد للتنفّس.", [], "مبنيّة. صفحة التنفّس نفسها تبقى بالزهرة الذهبية القديمة كما طلبت."],
  ["", "Stage reached", "built", H, mom("stage"), "مرحلة جديدة", "حين تكبر النبتة مرحلة تظهر لحظة احتفال قصيرة.", ["بعدها مباشرة: «نوع جديد في صندوق البذور»"], "مبنيّة؛ الربط بالصندوق جديد."],
  ["", "Focus", "built", H, mom("focus"), "التركيز", "حلقة تعدّ الوقت ثانية بثانية.", [], "مبنيّة في تطبيق الأندرويد."],
  ["", "Focus, made into a place", "des", "focus.html", "", "التركيز كمكان", "الجلسة نفسها، لكن لها مدخل وصوت ومخرج. شغّل الصوت في جهازك. الدقيقة هنا ثانية واحدة.", ["قرص لاختيار أي مدة من 10 إلى 120 دقيقة", "نَفَس واحد موجَّه قبل البدء", "النبتة داخل الحلقة وتكبر مع الوقت", "أصوات: مطر، ريح، همهمة عميقة، صمت", "ثلاث تلميحات أول مرة تشرح كيف تفعلها", "اضغط مطوّلاً للخروج", "سؤال في النهاية ثم خطوة واحدة واضحة"], "من Forest: جلسة «Mindfulness». نموذج فقط، ينتظر موافقتك."]
];
const TAG = { new: "New", des: "Designed", built: "Built" }, TAGAR = { new: "جديد: سأضيفه", des: "مصمَّم، لم يُبنَ", built: "موجود في التطبيق" };
const f = document.getElementById("f"), stepsEl = document.getElementById("steps"), say = document.getElementById("say"), only = document.getElementById("only");
let cur = Math.min(STEPS.length - 1, +new URLSearchParams(location.search).get("i") || 0), loaded = "";
const shown = () => STEPS.map((s, i) => i).filter(i => !only.checked || STEPS[i][2] === "new");
function fit() { const d = f.contentDocument, p = d && d.querySelector(".phone"); if (!p) return;
  const r = p.getBoundingClientRect(), w = Math.ceil(r.right) + 14, h = Math.ceil(r.bottom) + 14, z = Math.min(1, (innerHeight - 96) / h);
  f.style.width = w + "px"; f.style.height = h + "px"; f.style.zoom = z; }
function dress() { const d = f.contentDocument; if (!d || !d.body) return;
  const st = d.createElement("style"); st.textContent = ".side{display:none!important}.stagewrap{padding:14px!important;gap:0!important;display:block!important}body{background:transparent!important;overflow:hidden}html{background:transparent}";
  d.head.appendChild(st); fit();
  const run = STEPS[cur][4]; if (run && d.location.pathname.endsWith(STEPS[cur][3])) { try { f.contentWindow.eval(run); } catch (e) { console.warn(e); } }
  f.style.opacity = 1; }
f.addEventListener("load", dress); addEventListener("resize", fit);
function show(i) { cur = i; const s = STEPS[i];
  stepsEl.innerHTML = shown().map(k => { const [g, n, t] = STEPS[k]; return `${g && !only.checked ? `<p class="grp">${g}</p>` : ""}<button class="stp ${k === cur ? "on" : ""}" data-i="${k}"><span>${n}</span><i class="${t}">${TAG[t]}</i></button>`; }).join("");
  say.innerHTML = `<span class="tag ${s[2]}">${TAGAR[s[2]]}</span><h2>${s[5]}</h2><p>${s[6]}</p>${s[7].length ? `<h3>${s[2] === "built" ? "ما سأضيفه هنا" : "ما فيها"}</h3><ul>${s[7].map(x => `<li>${x}</li>`).join("")}</ul>` : ""}<p class="from">${s[8]}</p>`;
  if (loaded === s[3] && s[4]) { try { f.contentWindow.eval(s[4]); } catch (e) { loaded = ""; } }
  if (loaded !== s[3] || !s[4]) { f.style.opacity = 0; loaded = s[3]; f.src = s[3]; }
}
stepsEl.addEventListener("click", e => { const b = e.target.closest(".stp"); if (b) show(+b.dataset.i); });
const move = d => { const l = shown(), at = l.indexOf(cur); show(l[(Math.max(0, at) + d + l.length) % l.length]); };
document.getElementById("next").onclick = () => move(1); document.getElementById("prev").onclick = () => move(-1);
only.onchange = () => { const l = shown(); show(l.includes(cur) ? cur : l[0]); };
show(cur);
