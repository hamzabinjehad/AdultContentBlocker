// The page check closes a page for its text; the picture check (?reason=pictures)
// closes one whose pictures proved it adult. Say which.
const pictures = new URLSearchParams(location.search).get("reason") === "pictures";
if (pictures) {
  document.getElementById("detail").textContent = "Several pictures on this page were judged adult by the on-device picture check, so the whole page is closed. The check can make mistakes.";
}
if (String(navigator.language || "").startsWith("ar")) {
  document.documentElement.lang = "ar";
  document.documentElement.dir = "rtl";
  document.getElementById("heading").textContent = "حظر حصن هذه الصفحة";
  document.getElementById("detail").textContent = pictures
    ? "حكم فحص الصور على الجهاز بأن عدة صور في هذه الصفحة فاضحة، فأُغلقت الصفحة كلها. وقد يخطئ الفحص."
    : "توجد في نص هذه الصفحة إشارات إلى محتوى إباحي. يجري الفحص على الجهاز وقد يخطئ؛ حُظرت هذه الصفحة بناءً على النص، وليس حكمًا على صورة أو فيديو.";
  document.getElementById("next").textContent = "يمكنك إغلاق علامة التبويب هذه ومتابعة التصفح في مكان آخر.";
}
