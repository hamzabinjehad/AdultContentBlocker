// The product page's header and footer on the Vault, partner, privacy and limits pages.
// Each of those pages has its own script for its own words and sets <html lang> when the
// language button is pressed; this swaps the shared header and footer words to match.
const english = new Map();
function apply() {
  const arabic = document.documentElement.lang === 'ar';
  for (const el of document.querySelectorAll('[data-ar]')) {
    if (!english.has(el)) english.set(el, el.textContent);
    el.textContent = arabic ? el.dataset.ar : english.get(el);
  }
}
apply();
new MutationObserver(apply).observe(document.documentElement, { attributes: true, attributeFilter: ['lang'] });
