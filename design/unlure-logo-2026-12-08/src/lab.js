import * as THREE from 'three';
import { SVGLoader } from 'three/addons/loaders/SVGLoader.js';

const V3 = THREE.Vector3;
const N = 1024;
const log = (t) => { document.getElementById('log').textContent = t; document.title = t; };
const params = new URLSearchParams(location.search);
const only = params.get('only');

const glCanvas = document.createElement('canvas');
const G = 2048; glCanvas.width = glCanvas.height = G;
const renderer = new THREE.WebGLRenderer({ canvas: glCanvas, antialias: true, alpha: true, preserveDrawingBuffer: true });
renderer.setPixelRatio(1);
renderer.setSize(G, G, false);
renderer.toneMapping = THREE.ACESFilmicToneMapping;
renderer.toneMappingExposure = 1.0;
renderer.outputColorSpace = THREE.SRGBColorSpace;
renderer.setClearColor(0x000000, 0);

// ---------- studio environment: dark room with soft boxes ----------
function studio(kind = 'warm') {
  const s = new THREE.Scene();
  const room = new THREE.Mesh(new THREE.BoxGeometry(20, 20, 20), new THREE.MeshBasicMaterial({ color: 0x070605, side: THREE.BackSide }));
  s.add(room);
  const box = (w, h, pos, col, k) => {
    const m = new THREE.MeshBasicMaterial({ color: new THREE.Color(col).multiplyScalar(k), side: THREE.DoubleSide });
    const p = new THREE.Mesh(new THREE.PlaneGeometry(w, h), m);
    p.position.copy(pos); p.lookAt(0, 0, 0); s.add(p);
  };
  box(9, 5, new V3(0, 8, 2), '#fff6e6', 9);        // big top key
  box(2.2, 9, new V3(-8, 1, 3), '#ffffff', 7);      // left strip
  box(5, 5, new V3(8, 2, 1), '#ffd9a0', 2.2);       // right warm fill
  box(12, 4.5, new V3(0, 3.2, 9), '#fff0d6', 1.9);    // front upper soft
  box(12, 4.5, new V3(0, -2.6, 9), '#ffdca0', 0.95);   // front lower soft
  box(9, 3, new V3(0, -8, 2), '#b8792e', 0.9);      // warm bounce from below
  box(3, 3, new V3(5, 6, -6), '#ffffff', 5);        // back rim
  if (kind === 'cool') box(4, 8, new V3(8, 0, -3), '#bfe6d8', 2.5);
  if (kind === 'opal') { box(5, 6, new V3(-8, -2, 2), '#35e0c0', 3.2); box(5, 6, new V3(8, 3, 2), '#ff7ac8', 2.6); box(6, 4, new V3(3, -8, 3), '#7a7cff', 2.6); box(4, 4, new V3(-5, 7, -4), '#ffe08a', 3); }
  const pm = new THREE.PMREMGenerator(renderer);
  const tex = pm.fromScene(s, 0.035).texture;
  pm.dispose();
  return tex;
}
const envWarm = studio('warm');
const envCool = studio('cool');
const envOpal = studio('opal');

// ---------- materials ----------
const gold = (rough = 0.2) => {
  const m = new THREE.MeshPhysicalMaterial({ metalness: 1, roughness: rough, clearcoat: 0.25, clearcoatRoughness: 0.2 });
  m.color.setRGB(1.0, 0.71, 0.29);
  return m;
};
const softGold = () => { const m = gold(0.34); m.color.setRGB(0.98, 0.78, 0.42); return m; };
const jade = (c = '#0d5a41') => new THREE.MeshPhysicalMaterial({ color: c, metalness: 0, roughness: 0.1, clearcoat: 1, clearcoatRoughness: 0.04, sheen: 0.4, sheenColor: new THREE.Color('#6fe0b0'), sheenRoughness: 0.4 });
const stone = () => new THREE.MeshPhysicalMaterial({ color: '#15130f', metalness: 0, roughness: 0.16, clearcoat: 1, clearcoatRoughness: 0.05 });
const enamel = (c = '#1f8a55') => new THREE.MeshPhysicalMaterial({ color: c, metalness: 0, roughness: 0.18, clearcoat: 1, clearcoatRoughness: 0.05 });
const glass = (tint = '#ffffff') => new THREE.MeshPhysicalMaterial({ color: tint, metalness: 0, roughness: 0.04, transmission: 1, thickness: 0.55, ior: 1.5, clearcoat: 1, clearcoatRoughness: 0.02, attenuationColor: new THREE.Color('#bfeedd'), attenuationDistance: 1.6 });
const opal = (kind = 'pearl') => new THREE.MeshPhysicalMaterial(kind === 'pearl'
  ? { color: '#d6efe4', metalness: 0.85, roughness: 0.2, iridescence: 1, iridescenceIOR: 1.7, iridescenceThicknessRange: [260, 620], clearcoat: 1, clearcoatRoughness: 0.06 }
  : { color: '#12382c', metalness: 0.55, roughness: 0.14, iridescence: 1, iridescenceIOR: 1.9, iridescenceThicknessRange: [300, 520], clearcoat: 1, clearcoatRoughness: 0.04 });
const ivory = () => new THREE.MeshPhysicalMaterial({ color: '#f3ead8', metalness: 0, roughness: 0.42, clearcoat: 0.4, clearcoatRoughness: 0.3 });

// ---------- helpers ----------
function fit(g, size) {
  const b = new THREE.Box3().setFromObject(g);
  const c = b.getCenter(new V3()), s = b.getSize(new V3());
  const k = size / Math.max(s.x, s.y);
  const w = new THREE.Group();
  g.position.sub(c);
  w.add(g); w.scale.setScalar(k);
  return w;
}
function tube(points, r, mat, seg = 240) {
  const curve = new THREE.CatmullRomCurve3(points, false, 'centripetal');
  const g = new THREE.Group();
  g.add(new THREE.Mesh(new THREE.TubeGeometry(curve, seg, r, 40, false), mat));
  for (const p of [points[0], points[points.length - 1]]) {
    const s = new THREE.Mesh(new THREE.SphereGeometry(r, 40, 24), mat); s.position.copy(p); g.add(s);
  }
  return g;
}
function taperTube(points, rFn, mat, seg = 320, rad = 48) {
  const curve = new THREE.CatmullRomCurve3(points, false, 'centripetal');
  const geo = new THREE.TubeGeometry(curve, seg, 1, rad, false);
  const pos = geo.attributes.position, v = new V3(), c = new V3();
  for (let i = 0; i <= seg; i++) {
    curve.getPointAt(i / seg, c); const k = rFn(i / seg);
    for (let j = 0; j <= rad; j++) { const n = i * (rad + 1) + j; v.fromBufferAttribute(pos, n).sub(c).multiplyScalar(k).add(c); pos.setXYZ(n, v.x, v.y, v.z); }
  }
  const g = new THREE.Group();
  g.add(new THREE.Mesh(geo, mat));
  const a = new THREE.Mesh(new THREE.SphereGeometry(rFn(0), 40, 24), mat); a.position.copy(points[0]); g.add(a);
  const b = new THREE.Mesh(new THREE.SphereGeometry(rFn(1), 40, 24), mat); b.position.copy(points[points.length - 1]); g.add(b);
  return g;
}
function leafMesh(mat, { len = 1, fat = 1, depth = 0.02, bevel = 0.07 } = {}) {
  const sh = new THREE.Shape();
  sh.moveTo(0, 0);
  sh.bezierCurveTo(0.52 * fat, 0.1, 0.5 * fat, 0.72, 0, 1);
  sh.bezierCurveTo(-0.3 * fat, 0.74, -0.36 * fat, 0.22, 0, 0);
  const geo = new THREE.ExtrudeGeometry(sh, { depth, bevelEnabled: true, bevelThickness: bevel, bevelSize: bevel * 0.85, bevelSegments: 10, curveSegments: 48 });
  geo.translate(0, 0, -depth / 2);
  const m = new THREE.Mesh(geo, mat); m.scale.setScalar(len);
  return m;
}

function foldedLeaf(mat, { len = 1, fold = 0.5, fat = 1 } = {}) {
  const half = (sign) => {
    const sh = new THREE.Shape();
    sh.moveTo(0, 0);
    sh.bezierCurveTo(0.6 * fat, 0.14, 0.55 * fat, 0.74, 0, 1.2);
    sh.lineTo(0, 0);
    const geo = new THREE.ExtrudeGeometry(sh, { depth: 0.05, bevelEnabled: true, bevelThickness: 0.03, bevelSize: 0.03, bevelSegments: 8, curveSegments: 48 });
    geo.translate(0, 0, -0.025);
    const mm = mat.clone(); mm.side = THREE.DoubleSide;
    const m = new THREE.Mesh(geo, mm);
    if (sign < 0) m.scale.x = -1;
    const p = new THREE.Group(); p.add(m); p.rotation.y = sign * -fold;
    return p;
  };
  const g = new THREE.Group(); g.add(half(1)); g.add(half(-1)); g.scale.setScalar(len);
  return g;
}

// a leaf with a centre ridge and gently domed faces, pointed tip
function ridgeLeaf(mat, { len = 1, wide = 0.36, deep = 0.13, lean = 0.1 } = {}) {
  const prof = (t) => Math.pow(t, 0.82) * Math.pow(1 - t, 1.0);
  let pm = 0; for (let i = 0; i <= 200; i++) pm = Math.max(pm, prof(i / 200));
  const T = 90, U = 28;
  const patch = (sx, sz) => {
    const pos = [], idx = [];
    for (let i = 0; i <= T; i++) for (let j = 0; j <= U; j++) {
      const t = i / T, u = j / U, w = prof(t) / pm;
      const x = sx * u * w * wide + lean * Math.sin(t * Math.PI * 0.5) * t * 0.6;
      const z = sz * deep * Math.pow(w, 0.6) * Math.pow(1 - u, 0.8);
      pos.push(x, t, z);
    }
    for (let i = 0; i < T; i++) for (let j = 0; j < U; j++) {
      const a = i * (U + 1) + j, b = a + 1, c = a + U + 1, d = c + 1;
      if (sx * sz > 0) idx.push(a, b, c, b, d, c); else idx.push(a, c, b, b, c, d);
    }
    const g = new THREE.BufferGeometry();
    g.setAttribute('position', new THREE.Float32BufferAttribute(pos, 3)); g.setIndex(idx); g.computeVertexNormals();
    return new THREE.Mesh(g, mat);
  };
  const g = new THREE.Group();
  const mm = mat.clone(); mm.side = THREE.DoubleSide;
  for (const [sx, sz] of [[1, 1], [-1, 1], [1, -1], [-1, -1]]) { const m = patch(sx, sz); m.material = mm; g.add(m); }
  g.scale.setScalar(len);
  return g;
}

// ---------- designs ----------
const designs = {};

// A. the hook that grew a leaf (reads as a u)
designs.hook = ({ leaf = 'gold', body = 'gold', r = 0.19, tilt = -0.2, lz = -0.4, lean = 0.08, rough = 0.2 } = {}) => {
  const R = 0.4, top = 0.64, right = 0.1;
  const pts = [];
  for (let y = top; y > 0.001; y -= 0.05) pts.push(new V3(-R, y, 0));
  for (let i = 0; i <= 40; i++) { const a = Math.PI + Math.PI * i / 40; pts.push(new V3(R * Math.cos(a), R * Math.sin(a), 0)); }
  for (let y = 0.03; y <= right; y += 0.03) pts.push(new V3(R, y, 0));
  const bodyMat = body === 'gold' ? gold(rough) : body === 'jade' ? jade() : body === 'glass' ? glass() : ivory();
  const g = tube(pts, r, bodyMat);
  const lm = leaf === 'gold' ? gold(rough) : leaf === 'green' ? enamel('#23a565') : ivory();
  const l = ridgeLeaf(lm, { len: 1.16, wide: 0.315, deep: 0.15, lean });
  l.position.set(R - 0.01, right - 0.05, 0.0);
  l.rotation.z = lz;
  g.add(l);
  const w = fit(g, 1.62);
  w.rotation.set(-0.05, tilt, 0);
  return w;
};

// A2. a real hook: eye at the top of the shank, a body that thins to the point, and the point is a leaf blade
designs.hook2 = ({ leaf = 'gold', eye = true, rough = 0.34, tilt = -0.2, r0 = 0.17, r1 = 0.075, top = 0.74, right = 0.2, lz = -0.34, lean = 0.14, len = 1.1, wide = 0.3, size = 1.66 } = {}) => {
  const R = 0.4, pts = [];
  for (let y = top; y > 0.001; y -= 0.05) pts.push(new V3(-R, y, 0));
  for (let i = 0; i <= 40; i++) { const a = Math.PI + Math.PI * i / 40; pts.push(new V3(R * Math.cos(a), R * Math.sin(a), 0)); }
  for (let y = 0.03; y <= right; y += 0.03) pts.push(new V3(R, y, 0));
  const sm = (t) => t * t * (3 - 2 * t);
  const rFn = (u) => u < 0.42 ? r0 : r0 + (r1 - r0) * sm((u - 0.42) / 0.58);
  const m = gold(rough);
  const g = taperTube(pts, rFn, m);
  if (eye) {
    const er = 0.165;
    const t = new THREE.Mesh(new THREE.TorusGeometry(er, 0.066, 40, 120), m);
    t.position.set(-R, top + er + 0.07, 0); g.add(t);
  }
  const lm = leaf === 'gold' ? gold(rough) : enamel('#23a565');
  const l = ridgeLeaf(lm, { len, wide, deep: 0.135, lean });
  l.position.set(R, right - 0.07, 0);
  l.rotation.z = lz;
  g.add(l);
  const w = fit(g, size);
  w.rotation.set(-0.05, tilt, 0);
  return w;
};

// B. mended orb: polished stone with one gold seam
designs.orb = ({ mat = 'jade' } = {}) => {
  const g = new THREE.Group();
  const R = 0.72;
  // seed: a pebble that narrows a little towards the top
  const def = (p) => { const t = Math.max(0, p.y / R); const k = 1 - 0.34 * Math.pow(t, 1.6); p.x *= k; p.z *= k * 0.82; p.y *= 1.06; if (p.y < 0) p.z *= 1; return p; };
  const geo = new THREE.SphereGeometry(R, 200, 160);
  const pos = geo.attributes.position, v = new V3();
  for (let i = 0; i < pos.count; i++) { v.fromBufferAttribute(pos, i); def(v); pos.setXYZ(i, v.x, v.y, v.z); }
  geo.computeVertexNormals();
  g.add(new THREE.Mesh(geo, mat === 'jade' ? jade() : stone()));
  const on = (lonDeg, latDeg, k = 0.992) => {
    const lon = lonDeg * Math.PI / 180, lat = latDeg * Math.PI / 180;
    return def(new V3(R * k * Math.cos(lat) * Math.sin(lon), R * k * Math.sin(lat), R * k * Math.cos(lat) * Math.cos(lon)));
  };
  const path = (knots, n = 14) => {
    const out = [];
    for (let i = 0; i < knots.length - 1; i++) for (let j = 0; j < n; j++) {
      const t = j / n; out.push(on(knots[i][0] + (knots[i + 1][0] - knots[i][0]) * t, knots[i][1] + (knots[i + 1][1] - knots[i][1]) * t));
    }
    const last = knots[knots.length - 1]; out.push(on(last[0], last[1]));
    return out;
  };
  const gm = gold(0.16);
  const seam = (knots, r) => { const c = new THREE.CatmullRomCurve3(path(knots), false, 'catmullrom', 0.08); g.add(new THREE.Mesh(new THREE.TubeGeometry(c, 500, r, 24, false), gm)); };
  seam([[-88, 34], [-52, 22], [-30, 30], [-6, 4], [14, -2], [34, -26], [62, -34], [88, -52]], 0.042);
  seam([[-6, 4], [6, 30], [-4, 48], [8, 80]], 0.03);
  seam([[34, -26], [26, -52], [34, -84]], 0.026);
  const w = fit(g, 1.5);
  w.rotation.set(0.05, -0.1, 0);
  return w;
};

// C. sculpted serif u (the wordmark's own letter)
designs.letter = ({ mat = 'gold', ch = 'u' } = {}, glyphs) => {
  const data = new SVGLoader().parse(`<svg xmlns="http://www.w3.org/2000/svg"><path d="${glyphs[ch].d}"/></svg>`);
  const shapes = data.paths.flatMap((p) => SVGLoader.createShapes(p));
  const geo = new THREE.ExtrudeGeometry(shapes, { depth: 150, bevelEnabled: true, bevelThickness: 110, bevelSize: 46, bevelSegments: 16, curveSegments: 24 });
  const m = new THREE.Mesh(geo, mat === 'gold' ? gold(0.2) : ivory());
  const g = new THREE.Group(); g.add(m);
  const w = fit(g, 1.5);
  w.rotation.set(-0.06, -0.22, 0);
  return w;
};

// D. one folded gold leaf
designs.leaf = ({ mat = 'gold' } = {}) => {
  const half = (sign) => {
    const sh = new THREE.Shape();
    sh.moveTo(0, 0);
    sh.bezierCurveTo(0.62, 0.16, 0.56, 0.86, 0, 1.4);
    sh.lineTo(0, 0);
    const geo = new THREE.ExtrudeGeometry(sh, { depth: 0.035, bevelEnabled: true, bevelThickness: 0.02, bevelSize: 0.018, bevelSegments: 6, curveSegments: 48 });
    const m = new THREE.Mesh(geo, mat === 'gold' ? gold(0.22) : enamel());
    const p = new THREE.Group(); p.add(m);
    if (sign < 0) { m.scale.x = -1; m.material = m.material.clone(); m.material.side = THREE.DoubleSide; }
    p.rotation.y = sign * -0.62;
    return p;
  };
  const g = new THREE.Group();
  g.add(half(1)); g.add(half(-1));
  g.rotation.z = -0.5;
  const w = fit(g, 1.4);
  w.rotation.set(-0.1, 0.25, 0);
  return w;
};

// E. the ring of light: open gold ring, a leaf closing the gap
designs.ring = ({ leaf = 'gold' } = {}) => {
  const g = new THREE.Group();
  const R = 0.6, pts = [];
  const a0 = 78, a1 = 78 - 318;
  for (let i = 0; i <= 120; i++) { const a = (a0 + (a1 - a0) * i / 120) * Math.PI / 180; pts.push(new V3(R * Math.cos(a), R * Math.sin(a), 0)); }
  g.add(tube(pts, 0.1, gold()));
  const end = pts[0];
  const l = leafMesh(leaf === 'gold' ? gold(0.24) : enamel(), { len: 0.56, fat: 1.05, bevel: 0.07 });
  l.position.set(end.x - 0.02, end.y - 0.02, 0);
  l.rotation.z = -1.05;
  g.add(l);
  const w = fit(g, 1.44);
  w.rotation.set(-0.05, -0.3, 0);
  return w;
};

// F. ring of light on the ground, one leaf pair rising inside it
designs.halo = ({ leaf = 'gold' } = {}) => {
  const g = new THREE.Group();
  const ring = new THREE.Mesh(new THREE.TorusGeometry(0.66, 0.075, 40, 200), gold(0.18));
  ring.rotation.x = Math.PI / 2 - 0.42; ring.position.y = -0.36;
  g.add(ring);
  const lm = leaf === 'gold' ? gold(0.2) : enamel('#23a565');
  const stem = tube([new V3(0, -0.4, 0), new V3(0.01, -0.1, 0), new V3(0, 0.16, 0)], 0.045, lm);
  g.add(stem);
  const a = foldedLeaf(lm, { len: 0.6, fold: 0.5 }); a.position.set(0.02, 0.1, 0); a.rotation.z = -0.62; g.add(a);
  const b = foldedLeaf(lm, { len: 0.44, fold: 0.5 }); b.position.set(-0.02, 0.02, 0); b.rotation.z = 0.78; g.add(b);
  const w = fit(g, 1.46);
  w.rotation.set(0, -0.12, 0);
  return w;
};

// leaf with a raised midrib, side veins and a short curved stem
function veinedLeaf(mat, { len = 1, wide = 0.36, deep = 0.13, lean = 0.1, veins = 4, stem = 0.2 } = {}) {
  const prof = (t) => Math.pow(t, 0.82) * Math.pow(1 - t, 1.0);
  let pm = 0; for (let i = 0; i <= 200; i++) pm = Math.max(pm, prof(i / 200));
  const S = (t, u, sx, lift = 0.006) => { const w = prof(t) / pm; return new V3(sx * u * w * wide + lean * Math.sin(t * Math.PI * 0.5) * t * 0.6, t, deep * Math.pow(w, 0.6) * Math.pow(1 - u, 0.8) + lift); };
  const g = new THREE.Group();
  const body = ridgeLeaf(mat, { len: 1, wide, deep, lean }); g.add(body);
  const rib = []; for (let i = 0; i <= 30; i++) rib.push(S(0.02 + 0.93 * i / 30, 0, 1, 0.004));
  g.add(taperTube(rib, (u) => 0.02 * (1 - 0.8 * u), mat, 80, 16));
  for (let k = 0; k < veins; k++) for (const sx of [1, -1]) {
    const t0 = 0.16 + 0.6 * k / Math.max(1, veins - 1), pts = [];
    for (let i = 0; i <= 12; i++) { const a = i / 12; pts.push(S(Math.min(0.97, t0 + 0.2 * a * (1 - 0.3 * a)), 0.86 * a, sx)); }
    g.add(taperTube(pts, (u) => 0.012 * (1 - 0.85 * u), mat, 40, 12));
  }
  if (stem > 0) g.add(taperTube([new V3(-0.05 - stem * 0.35, -stem, 0), new V3(-0.02 - stem * 0.08, -stem * 0.45, 0.01), new V3(0, 0.04, deep * 0.2)], (u) => 0.032 - 0.012 * u, mat, 40, 20));
  g.scale.setScalar(len);
  return g;
}

// sunburst engraving (guilloche) as a bump map, rays leaving the point (ox, oy) given in shape units
function raysTexture(ox, oy, n = 48) {
  const W = 1024, c = document.createElement('canvas'); c.width = c.height = W;
  const x = c.getContext('2d'), im = x.createImageData(W, W), d = im.data;
  const cx = (ox * 0.5 + 0.5) * W, cy = (1 - (oy * 0.5 + 0.5)) * W;
  for (let j = 0; j < W; j++) for (let i = 0; i < W; i++) {
    const a = Math.atan2(j - cy, i - cx), r = Math.hypot(i - cx, j - cy) / W;
    const v = 0.5 + 0.5 * Math.sin(a * n) * Math.min(1, r * 14);
    const k = (j * W + i) * 4, g = Math.round(v * 255); d[k] = d[k + 1] = d[k + 2] = g; d[k + 3] = 255;
  }
  x.putImageData(im, 0, 0);
  const t = new THREE.CanvasTexture(c); t.wrapS = t.wrapT = THREE.RepeatWrapping; t.repeat.set(0.5, 0.5); t.offset.set(0.5, 0.5); t.anisotropy = 16;
  return t;
}

// X1d. shield, third pass: engraved rays under glassy enamel, fine inner bead, bolder in the icon
designs.shield3 = ({ panel = 'green', rough = 0.3, rays = true, bead = true, tilt = -0.2, size = 1.62, bump = 1.3, leafLen = 0.9 } = {}) => {
  const mk = (k = 1) => { const sh = new THREE.Shape(), X = 0.53 * k, T = 0.5 * k, P = 0.6 * k;
    sh.moveTo(0, P); sh.bezierCurveTo(0.18 * k, P - 0.02 * k, 0.36 * k, T + 0.04 * k, X, T - 0.03 * k); sh.lineTo(X, 0.04 * k);
    sh.bezierCurveTo(X, -0.36 * k, 0.26 * k, -0.6 * k, 0, -0.76 * k); sh.bezierCurveTo(-0.26 * k, -0.6 * k, -X, -0.36 * k, -X, 0.04 * k);
    sh.lineTo(-X, T - 0.03 * k); sh.bezierCurveTo(-0.36 * k, T + 0.04 * k, -0.18 * k, P - 0.02 * k, 0, P); return sh; };
  const g = new THREE.Group(), gm = gold(rough);
  g.add(new THREE.Mesh(new THREE.ExtrudeGeometry(mk(), { depth: 0.03, bevelEnabled: true, bevelThickness: 0.12, bevelSize: 0.09, bevelSegments: 24, curveSegments: 96 }), gm));
  if (bead) { const b = new THREE.Mesh(new THREE.ExtrudeGeometry(mk(0.84), { depth: 0.001, bevelEnabled: true, bevelThickness: 0.022, bevelSize: 0.02, bevelSegments: 12, curveSegments: 96 }), gm); b.position.set(0, -0.008, 0.135); g.add(b); }
  const col = panel === 'green' ? '#0b7a50' : '#1a1712';
  const im = new THREE.MeshPhysicalMaterial({ color: col, metalness: rays ? 0.75 : 0, roughness: rays ? 0.3 : 0.16, clearcoat: 1, clearcoatRoughness: 0.03 });
  if (rays) { im.bumpMap = raysTexture(-0.15, -0.37); im.bumpScale = bump; }
  const inn = new THREE.Mesh(new THREE.ExtrudeGeometry(mk(0.78), { depth: 0.001, bevelEnabled: true, bevelThickness: 0.04, bevelSize: 0.045, bevelSegments: 14, curveSegments: 96 }), im);
  inn.position.set(0, -0.008, 0.135); g.add(inn);
  const l = veinedLeaf(gm, { len: leafLen, wide: 0.32, deep: 0.11, lean: 0.14, veins: 4, stem: 0.14 });
  l.position.set(-0.15, -0.38, 0.2); l.rotation.z = -0.36; g.add(l);
  const w = fit(g, size);
  w.rotation.set(-0.04, tilt, 0);
  return w;
};

// X1c. refined shield: slimmer rim, domed enamel panel, veined leaf
designs.shield2 = ({ inner = 'green', rough = 0.32, leafScale = 1 } = {}) => {
  const mk = (k = 1) => { const sh = new THREE.Shape(), X = 0.53 * k, T = 0.5 * k, P = 0.6 * k;
    sh.moveTo(0, P); sh.bezierCurveTo(0.18 * k, P - 0.02 * k, 0.36 * k, T + 0.04 * k, X, T - 0.03 * k); sh.lineTo(X, 0.04 * k);
    sh.bezierCurveTo(X, -0.36 * k, 0.26 * k, -0.6 * k, 0, -0.76 * k); sh.bezierCurveTo(-0.26 * k, -0.6 * k, -X, -0.36 * k, -X, 0.04 * k);
    sh.lineTo(-X, T - 0.03 * k); sh.bezierCurveTo(-0.36 * k, T + 0.04 * k, -0.18 * k, P - 0.02 * k, 0, P); return sh; };
  const g = new THREE.Group();
  g.add(new THREE.Mesh(new THREE.ExtrudeGeometry(mk(), { depth: 0.03, bevelEnabled: true, bevelThickness: 0.12, bevelSize: 0.09, bevelSegments: 24, curveSegments: 96 }), gold(rough)));
  const im = inner === 'green' ? enamel('#0c6444') : stone();
  const inn = new THREE.Mesh(new THREE.ExtrudeGeometry(mk(0.8), { depth: 0.001, bevelEnabled: true, bevelThickness: 0.05, bevelSize: 0.055, bevelSegments: 16, curveSegments: 96 }), im);
  inn.position.set(0, -0.008, 0.118); g.add(inn);
  const l = veinedLeaf(gold(rough), { len: 0.96 * leafScale, wide: 0.31, deep: 0.1, lean: 0.14, veins: 4, stem: 0.14 });
  l.position.set(-0.15, -0.38, 0.19); l.rotation.z = -0.36; g.add(l);
  const w = fit(g, 1.58);
  w.rotation.set(-0.04, -0.2, 0);
  return w;
};

// X1. shield with a leaf: protection that grows
designs.shield = ({ inner = 'green', rough = 0.34 } = {}) => {
  const mk = () => { const sh = new THREE.Shape();
    sh.moveTo(0, 0.6); sh.quadraticCurveTo(0.3, 0.6, 0.54, 0.45); sh.lineTo(0.54, 0.02);
    sh.bezierCurveTo(0.54, -0.34, 0.24, -0.57, 0, -0.72); sh.bezierCurveTo(-0.24, -0.57, -0.54, -0.34, -0.54, 0.02);
    sh.lineTo(-0.54, 0.45); sh.quadraticCurveTo(-0.3, 0.6, 0, 0.6); return sh; };
  const g = new THREE.Group();
  const outer = new THREE.Mesh(new THREE.ExtrudeGeometry(mk(), { depth: 0.06, bevelEnabled: true, bevelThickness: 0.1, bevelSize: 0.09, bevelSegments: 14, curveSegments: 48 }), gold(rough));
  g.add(outer);
  if (inner !== 'none') {
    const im = inner === 'green' ? enamel('#0e6a48') : stone();
    const inn = new THREE.Mesh(new THREE.ExtrudeGeometry(mk(), { depth: 0.03, bevelEnabled: true, bevelThickness: 0.05, bevelSize: 0.03, bevelSegments: 8, curveSegments: 48 }), im);
    inn.scale.set(0.86, 0.86, 1); inn.position.set(0, -0.005, 0.135); g.add(inn);
  }
  const l = ridgeLeaf(gold(rough), { len: 0.92, wide: 0.27, deep: 0.1, lean: 0.08 });
  l.position.set(-0.17, -0.42, 0.24); l.rotation.z = -0.38; g.add(l);
  const w = fit(g, 1.56);
  w.rotation.set(-0.04, -0.2, 0);
  return w;
};

// X2. phone with a leaf growing in it: a better use of the screen
designs.phone = ({ leaf = 'gold', rough = 0.34 } = {}) => {
  const W = 0.4, H = 0.7, c = 0.2, pts = [];
  const arc = (cx, cy, a0) => { for (let i = 0; i <= 10; i++) { const a = a0 + Math.PI / 2 * i / 10; pts.push(new V3(cx + c * Math.cos(a), cy + c * Math.sin(a), 0)); } };
  arc(W - c, H - c, 0); arc(-W + c, H - c, Math.PI / 2); arc(-W + c, -H + c, Math.PI); arc(W - c, -H + c, Math.PI * 1.5);
  const dense = []; for (let i = 0; i < pts.length; i++) { const a = pts[i], b = pts[(i + 1) % pts.length]; const n = Math.max(1, Math.round(a.distanceTo(b) / 0.04)); for (let j = 0; j < n; j++) dense.push(a.clone().lerp(b, j / n)); }
  const curve = new THREE.CatmullRomCurve3(dense, true, 'centripetal');
  const g = new THREE.Group();
  g.add(new THREE.Mesh(new THREE.TubeGeometry(curve, 400, 0.085, 40, true), gold(rough)));
  const lm = leaf === 'gold' ? gold(rough) : enamel('#23a565');
  const l = ridgeLeaf(lm, { len: 1.12, wide: 0.3, deep: 0.12, lean: 0.1 });
  l.position.set(-0.16, -0.52, 0.05); l.rotation.z = -0.3; g.add(l);
  const w = fit(g, 1.6);
  w.rotation.set(-0.04, -0.22, 0);
  return w;
};

// X3. ring of light around a young plant: the app's own picture of protection
designs.halo2 = ({ rough = 0.34 } = {}) => {
  const g = new THREE.Group(), m = gold(rough);
  const ring = new THREE.Mesh(new THREE.TorusGeometry(0.7, 0.085, 40, 200), m);
  ring.rotation.x = Math.PI / 2 - 0.5; ring.position.y = -0.42; g.add(ring);
  g.add(taperTube([new V3(0, -0.46, 0), new V3(0.01, -0.2, 0), new V3(0, 0.05, 0)], (u) => 0.07 - 0.02 * u, m, 60, 32));
  const a = ridgeLeaf(m, { len: 0.86, wide: 0.3, deep: 0.12, lean: 0.1 }); a.position.set(0.0, 0.0, 0); a.rotation.z = -0.62; g.add(a);
  const b = ridgeLeaf(m, { len: 0.62, wide: 0.3, deep: 0.12, lean: -0.1 }); b.position.set(0.0, -0.06, 0); b.rotation.z = 0.8; g.add(b);
  const w = fit(g, 1.56);
  w.rotation.set(0, -0.14, 0);
  return w;
};

// O. opal-like gems in our own shapes
designs.gemLeaf = ({ kind = 'pearl' } = {}) => {
  const g = new THREE.Group();
  const l = ridgeLeaf(opal(kind), { len: 1.5, wide: 0.5, deep: 0.26, lean: 0.12 });
  l.rotation.z = -0.5; g.add(l);
  const w = fit(g, 1.5); w.rotation.set(-0.05, -0.18, 0); return w;
};
designs.gemShield = ({ kind = 'pearl', leaf = true } = {}) => {
  const sh = new THREE.Shape();
  sh.moveTo(0, 0.6); sh.quadraticCurveTo(0.3, 0.6, 0.54, 0.45); sh.lineTo(0.54, 0.02);
  sh.bezierCurveTo(0.54, -0.34, 0.24, -0.57, 0, -0.72); sh.bezierCurveTo(-0.24, -0.57, -0.54, -0.34, -0.54, 0.02);
  sh.lineTo(-0.54, 0.45); sh.quadraticCurveTo(-0.3, 0.6, 0, 0.6);
  const g = new THREE.Group();
  g.add(new THREE.Mesh(new THREE.ExtrudeGeometry(sh, { depth: 0.02, bevelEnabled: true, bevelThickness: 0.2, bevelSize: 0.17, bevelSegments: 24, curveSegments: 64 }), opal(kind)));
  if (leaf) { const l = ridgeLeaf(gold(0.3), { len: 0.92, wide: 0.27, deep: 0.1, lean: 0.08 }); l.position.set(-0.17, -0.44, 0.26); l.rotation.z = -0.38; g.add(l); }
  const w = fit(g, 1.5); w.rotation.set(-0.04, -0.2, 0); return w;
};
designs.gemSeed = ({ kind = 'pearl' } = {}) => {
  const R = 0.72, geo = new THREE.SphereGeometry(R, 200, 160), pos = geo.attributes.position, v = new V3();
  for (let i = 0; i < pos.count; i++) { v.fromBufferAttribute(pos, i); const t = Math.max(0, v.y / R); const k = 1 - 0.42 * Math.pow(t, 1.5); v.x *= k; v.z *= k * 0.7; v.y *= 1.12; pos.setXYZ(i, v.x, v.y, v.z); }
  geo.computeVertexNormals();
  const g = new THREE.Group(); g.add(new THREE.Mesh(geo, opal(kind)));
  const w = fit(g, 1.46); w.rotation.set(0.05, -0.15, 0.18); return w;
};
designs.gemHook = ({ kind = 'pearl' } = {}) => {
  const w = designs.hook2({});
  w.traverse((o) => { if (o.isMesh) o.material = opal(kind); if (o.isMesh && o.material) o.material.side = THREE.DoubleSide; });
  return w;
};

// ---------- backgrounds ----------
const BG = {
  black: (c) => { const g = c.createRadialGradient(N / 2, N * 0.46, 40, N / 2, N / 2, N * 0.75); g.addColorStop(0, '#16181a'); g.addColorStop(1, '#030303'); return g; },
  onyx: (c) => { const g = c.createRadialGradient(N / 2, N * 0.44, 40, N / 2, N / 2, N * 0.78); g.addColorStop(0, '#2a251d'); g.addColorStop(0.55, '#14120e'); g.addColorStop(1, '#070605'); return g; },
  green: (c) => { const g = c.createRadialGradient(N / 2, N * 0.42, 40, N / 2, N / 2, N * 0.8); g.addColorStop(0, '#12533f'); g.addColorStop(0.6, '#07382a'); g.addColorStop(1, '#03211a'); return g; },
  cream: (c) => { const g = c.createLinearGradient(0, 0, 0, N); g.addColorStop(0, '#fbf6ea'); g.addColorStop(1, '#eadfc8'); return g; },
};

async function shoot(name, build, { bg = 'onyx', env = envWarm, glow = true, exposure = 1.0, solid = null } = {}) {
  const scene = new THREE.Scene();
  scene.environment = env;
  scene.environmentIntensity = 1.0;
  if (solid) scene.background = new THREE.Color(solid);
  const cam = new THREE.PerspectiveCamera(22, 1, 0.1, 50);
  cam.position.set(0, 0, 6.2);
  scene.add(build);
  renderer.toneMappingExposure = exposure;
  renderer.render(scene, cam);

  const out = document.createElement('canvas'); out.width = out.height = N;
  const c = out.getContext('2d');
  c.fillStyle = BG[bg](c); c.fillRect(0, 0, N, N);
  if (glow && bg !== 'cream' && bg !== 'black') {
    const g = c.createRadialGradient(N / 2, N / 2, 0, N / 2, N / 2, N * 0.5);
    g.addColorStop(0, 'rgba(255,196,96,0.16)'); g.addColorStop(1, 'rgba(255,196,96,0)');
    c.fillStyle = g; c.fillRect(0, 0, N, N);
  }
  c.save();
  c.filter = 'blur(26px) brightness(0)'; c.globalAlpha = bg === 'cream' ? 0.38 : 0.7;
  c.drawImage(glCanvas, 0, 34, N, N);
  c.restore();
  c.imageSmoothingQuality = 'high';
  c.drawImage(glCanvas, 0, 0, N, N);
  c.save(); c.globalCompositeOperation = 'screen'; c.filter = 'blur(16px)'; c.globalAlpha = 0.14; c.drawImage(glCanvas, 0, 0, N, N); c.restore();
  document.getElementById('wrap').appendChild(out);
  await fetch('/save/' + name, { method: 'POST', body: out.toDataURL('image/png') });
  const cc = document.createElement('canvas'); cc.width = cc.height = N; const c2 = cc.getContext('2d'); c2.imageSmoothingQuality = 'high'; c2.drawImage(glCanvas, 0, 0, N, N); const cut = cc.toDataURL('image/png');
  await fetch('/save/' + name + '_cut', { method: 'POST', body: cut });
  scene.remove(build);
}

const glyphs = await (await fetch('./glyphs.json')).json();
const jobs = [
  ['t1_rays_forest', () => designs.shield3(), { bg: 'green' }],
  ['t2_rays_onyx', () => designs.shield3(), {}],
  ['t3_rays_front', () => designs.shield3({ tilt: 0 }), { bg: 'green' }],
  ['t4_plain_bead', () => designs.shield3({ rays: false }), { bg: 'green' }],
  ['t5_rays_dark_onyx', () => designs.shield3({ panel: 'dark' }), {}],
];
let done = 0;
for (const [name, build, opt] of jobs) {
  if (only && !name.startsWith(only)) continue;
  try { await shoot(name, build(), opt); done++; log('done ' + done + ' ' + name); }
  catch (e) { log('ERR ' + name + ' ' + e.message); console.error(e); throw e; }
}
log('ALL DONE ' + done);
