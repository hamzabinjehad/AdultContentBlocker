// Renders a .dc.html artboard to plain HTML for a local look: node dcrender.js <file> <out> '<state json>'
const fs = require('fs'), path = require('path');
const [file, out, stateJson] = process.argv.slice(2);
const D = '/Users/x/Desktop/GitHub/AdultContentBlocker/design/unlure-forest-ux-2026-12-13/';
const src = fs.readFileSync(file, 'utf8');

// asset ids -> local files
const local = {
  hill: 'a/unrot_wood_hill.webp', grain: 'a/grain.png', sun3d: 'a/s_unrot_3d_sun.webp',
  seed: 'a/s_unrot_glass_seed.webp', buoy: 'a/s_unrot_3d_lifebuoy.webp', shield3d: 'a/s_unrot_3d_shield.webp',
  sun: 'a/s_unlure_obj_sun.webp', sprout: 'a/s_unlure_obj_sprout.webp', shieldtab: 'a/s_unlure_obj_shield.webp', people: 'a/s_unlure_obj_people.webp',
};
for (const t of ['cherry', 'dry', 'gold', 'lemon', 'maple', 'oak', 'olive', 'pine', 'sapling', 'willow']) local[t] = 'a/s_unrot_tree_' + t + '.webp';
for (const t of ['hourglass', 'leaf', 'medal', 'moon', 'star', 'trophy']) local[t] = 'a/s_unrot_3d_' + t + '.webp';
for (let i = 1; i <= 5; i++) local['now' + i] = 'before/forest-' + i + '.webp';
const outDir = path.dirname(out);
fs.mkdirSync(path.join(outDir, '_blob'), { recursive: true });
const idMap = {};
for (const line of fs.readFileSync(D + 'blobs.txt', 'utf8').trim().split('\n')) {
  const [name, id] = line.split(/\s+/);
  if (!local[name] && fs.existsSync(D + 'a/' + name + '.webp')) local[name] = 'a/' + name + '.webp';
  if (!local[name]) continue;
  const ext = path.extname(local[name]);
  fs.copyFileSync(D + local[name], path.join(outDir, '_blob', id + ext));
  idMap[id] = '_blob/' + id + ext;
}

const helmet = (src.match(/<helmet>([\s\S]*?)<\/helmet>/) || [, ''])[1];
let body = src.match(/<x-dc>([\s\S]*?)<\/x-dc>/)[1].replace(/<helmet>[\s\S]*?<\/helmet>/, '');
const script = src.match(/<script type="text\/x-dc"[^>]*>([\s\S]*?)<\/script>/)[1];

class DCLogic {
  constructor(props) { this.props = props || {}; this.state = {}; }
  setState(o) { Object.assign(this.state, typeof o === 'function' ? o(this.state) : o); }
  forceUpdate() {}
}
const Component = new Function('DCLogic', script + '\n;return Component;')(DCLogic);
const c = new Component({});
Object.assign(c.state, JSON.parse(stateJson || '{}'));
const vals = c.renderVals();

const resolve = (p, scope) => {
  p = p.trim();
  if (p === 'true') return true; if (p === 'false') return false;
  if (/^-?\d+(\.\d+)?$/.test(p)) return Number(p);
  return p.split('.').reduce((o, k) => (o == null ? undefined : o[k]), scope);
};
const hole = (s) => (s || '').replace(/^\s*\{\{|\}\}\s*$/g, '');
const attrs = (s) => { const a = {}; s.replace(/([\w-]+)="([^"]*)"/g, (_, k, v) => { a[k] = v; }); return a; };
const holes = (s, scope) => s
  .replace(/\s(on[A-Z]\w*)="\{\{[^}]*\}\}"/g, '')
  .replace(/\{\{([^}]*)\}\}/g, (_, p) => { const v = resolve(p, scope); return v == null || typeof v === 'function' ? '' : String(v); });
function expand(tpl, scope) {
  let outS = '', i = 0;
  const re = /<(sc-for|sc-if)\b([^>]*)>/g;
  for (;;) {
    re.lastIndex = i;
    const m = re.exec(tpl);
    if (!m) { outS += holes(tpl.slice(i), scope); break; }
    outS += holes(tpl.slice(i, m.index), scope);
    const tag = m[1], start = re.lastIndex;
    const tr = new RegExp('<(/?)' + tag + '\\b[^>]*>', 'g'); tr.lastIndex = start;
    let depth = 1, mm, endS = tpl.length, endE = tpl.length;
    while ((mm = tr.exec(tpl))) { if (mm[1]) { if (--depth === 0) { endS = mm.index; endE = tr.lastIndex; break; } } else depth++; }
    const inner = tpl.slice(start, endS), a = attrs(m[2]);
    if (tag === 'sc-for') {
      (resolve(hole(a.list), scope) || []).forEach((item, idx) => {
        const sc = Object.create(scope); sc[a.as] = item; sc.$index = idx; outS += expand(inner, sc);
      });
    } else if (resolve(hole(a.value), scope)) outS += expand(inner, scope);
    i = endE;
  }
  return outS;
}
let html = '<!doctype html><html><head><meta charset="utf-8">' + helmet + '<style>body{margin:0}</style></head><body>' + expand(body, vals) + '</body></html>';
html = html.replace(/\/_blob\/([0-9a-f]{32})/g, (_, id) => idMap[id] || ('missing-' + id));
fs.writeFileSync(out, html);
console.log('wrote', out, html.length);
