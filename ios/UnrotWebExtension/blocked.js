// Unrot's closed page in Safari. The gold link opens the app's closed page (unrot://closed),
// where the person's own reason and Breathe wait. Nothing is recorded or sent from here.
if (String(navigator.language || "").startsWith("ar")) {
  document.documentElement.lang = "ar";
  document.documentElement.dir = "rtl";
  document.getElementById("heading").textContent = "هذه الصفحة مغلقة";
  document.getElementById("detail").textContent = "وجد فحص Unlure على هذا الآيفون كلمات إباحية في هذه الصفحة. الرغبة حقيقية، وهي موجة.";
  document.getElementById("open").textContent = "تنفّس في Unlure";
  document.getElementById("next").textContent = "أو أغلق علامة التبويب هذه. الفحص يقرأ النص فقط وقد يخطئ.";
}
