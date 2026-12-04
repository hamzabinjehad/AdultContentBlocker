// The site-access answer the heartbeat carries: true, false, or no answer.
let checks = 0, failures = 0;
function check(ok, label) { checks++; if (!ok) { failures++; print(`  FAIL  ${label}`); } }
globalThis.setTimeout = globalThis.setTimeout ?? (() => 0);
globalThis.clearTimeout = globalThis.clearTimeout ?? (() => {});
globalThis.chrome = { storage: { local: { get: async () => ({}), set: async () => {} }, session: { get: async () => ({}), set: async () => {} } },
  runtime: {}, permissions: {} };
const { siteAccess } = await import("../worker/native.js");

let asked = null;
chrome.permissions.contains = (query, callback) => { asked = query; callback(true); };
check(await siteAccess() === true && JSON.stringify(asked) === '{"origins":["<all_urls>"]}', "asks the browser about every site and reports full access");
chrome.permissions.contains = (_query, callback) => callback(false);
check(await siteAccess() === false, "on click or specific sites is reported as limited");
chrome.permissions.contains = async () => false;
check(await siteAccess() === false, "a promise-style answer is read too");
chrome.permissions.contains = () => { throw new Error("no"); };
check(await siteAccess() === undefined, "an error is no answer, never limited");
// Safari on iPhone, as measured: with every-website access it says no to
// <all_urls> and yes to the pattern of every web address; with Ask, no to both.
const asks = [];
chrome.permissions.contains = async (query) => { asks.push(query.origins[0]); return query.origins[0] === "*://*/*"; };
check(await siteAccess() === true && asks.join(" ") === "<all_urls> *://*/*", "Safari's no for <all_urls> is checked against every web address");
chrome.permissions.contains = async () => false;
check(await siteAccess() === false, "Safari with access set to Ask is limited");
chrome.permissions.contains = async (query) => { if (query.origins[0] === "*://*/*") throw new Error("no"); return false; };
check(await siteAccess() === false, "a first no stands when the second question fails");
delete chrome.permissions.contains;
check(await siteAccess() === undefined, "a browser without the question gives no answer");

print(`  ${checks - failures}/${checks} site access checks passed`);
if (failures) throw new Error(`${failures} site access check(s) failed`);
