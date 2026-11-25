// Applies the look (Fajr, Madinah or Layl) the visitor picked on the product page, before the page paints.
// Loaded as a plain script in <head>; it only reads this browser's own storage.
try {
  const look = localStorage.getItem('hisn-look');
  if (look === 'fajr' || look === 'madinah' || look === 'layl') document.documentElement.dataset.look = look;
} catch { /* storage blocked: the page follows the system light or dark setting */ }
