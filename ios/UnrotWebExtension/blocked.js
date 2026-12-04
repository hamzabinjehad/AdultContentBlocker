// Unlure's closed page in Safari: what differs from Chrome's. unrot/blocked.js does the page
// (reason, places, the breath flower, the gold seal); unrot/blocked-life.js wakes the jar.
// Here: the Safari word check closes a page without a ?reason, so the line says so, and one
// more way out opens the app's own closed page (unrot://closed). Nothing is recorded or sent.
import { initLanguage } from "./lib/i18n.js";

const $ = (id) => document.getElementById(id);
const AR = {
  safariReason: "وجد فحص Unlure على هذا الجهاز كلمات إباحية في هذه الصفحة.",
  openApp: "افتح تطبيق Unlure",
  appNote: "الفحص يقرأ الصفحة على هذا الجهاز وقد يخطئ.",
};

// No reason in the address: the page came from this extension's own word check.
const reason = new URLSearchParams(location.search).get("reason");
if (!reason) {
  $("reason").hidden = true;
  $("safariReason").hidden = false;
}
if (reason === "shortvideo") $("appNote").hidden = true;

const { language } = await initLanguage(null).catch(() => ({ language: "en" }));
if (language === "ar") for (const [id, text] of Object.entries(AR)) $(id).textContent = text;
