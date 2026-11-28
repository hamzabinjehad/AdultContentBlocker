// Unrot, one design for Android and iPhone. Each screen is written once and drawn for both phones.
const A = n => `art/${n}`;
const I = n => `art/i-${n}.png`;

// one set of solid tab glyphs for both apps
const G = {
  today: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M12 2.5c-4 0-6.6 3.2-6.6 7.4V17h13.2V9.9c0-4.2-2.6-7.4-6.6-7.4Z"/><rect x="3.5" y="18" width="17" height="3.4" rx="1.4"/></svg>',
  shield: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M12 2 4 5v6.2c0 5 3.4 9.2 8 10.8 4.6-1.6 8-5.8 8-10.8V5l-8-3Z"/></svg>',
  rules: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M6 2h12v2h-1v3.2c0 1.6-.9 3-2.3 3.8l-1.6.9v.2l1.6.9A4.4 4.4 0 0 1 17 16.8V20h1v2H6v-2h1v-3.2c0-1.6.9-3 2.3-3.8l1.6-.9v-.2l-1.6-.9A4.4 4.4 0 0 1 7 7.2V4H6V2Z"/></svg>',
  progress: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M12 2c-3.6 0-6.5 2.9-6.5 6.5 0 3.2 2.3 5.9 5.4 6.4V22h2.2v-7.1c3.1-.5 5.4-3.2 5.4-6.4C18.5 4.9 15.6 2 12 2Z"/></svg>',
  you: '<svg viewBox="0 0 24 24" fill="currentColor"><circle cx="12" cy="7.5" r="4.5"/><path d="M3.5 21c.6-4.6 4-7.5 8.5-7.5s7.9 2.9 8.5 7.5H3.5Z"/></svg>',
};
const TABS = [['today', 'Today'], ['shield', 'Shield'], ['rules', 'Rules'], ['progress', 'Progress'], ['you', 'You']];

function chrome(p, tab, inner, opts = {}) {
  const and = p === 'a';
  const sb = and
    ? `<div class="sb"><span>9:41</span><span class="ic"><i style="width:14px;height:10px;clip-path:polygon(0 100%,100% 0,100% 100%)"></i><i style="width:13px;height:10px;clip-path:polygon(50% 100%,0 15%,100% 15%)"></i><i style="width:7px;height:12px"></i></span></div><div class="cam"></div>`
    : `<div class="sb"><span>9:41</span><span class="ic"><i style="width:17px;height:10px;clip-path:polygon(0 100%,0 70%,25% 70%,25% 100%,33% 100%,33% 45%,58% 45%,58% 100%,66% 100%,66% 20%,91% 20%,91% 100%)"></i><i style="width:15px;height:11px;border-radius:50% 50% 0 0/100% 100% 0 0;clip-path:polygon(50% 100%,0 0,100% 0)"></i><i style="width:25px;height:12px;border-radius:4px"></i></span></div><div class="island"></div>`;
  let nav = '';
  if (tab) {
    nav = and
      ? `<div class="fade"></div><nav class="anav">${TABS.map(([k, l]) => `<button class="${k === tab ? 'on' : ''}">${G[k]}${l}</button>`).join('')}</nav>`
      : `<div class="fade"></div><nav class="inav"><div class="bar">${TABS.map(([k, l]) => `<button class="${k === tab ? 'on' : ''}">${G[k]}${l}</button>`).join('')}</div><button class="solo" title="Help now"><img src="${I('lifebuoy')}" alt=""></button></nav>`;
  }
  return `<div class="ph ${and ? 'and' : 'ios'}"><div class="sc">${sb}<div class="body">${inner}</div>${nav}<div class="homebar"></div>${opts.over || ''}</div></div>`;
}

// the breath flower the owner chose: five solid gold layers, five soft lobes each
function flower(size = 250, open = 1) {
  const c = size / 2, R = size * 0.42, cols = ['#C98D22', '#E0A832', '#E7C684', '#FFD978', '#FFF1C4'];
  const layers = [1, .8, .6, .41, .22].map((r, i) => {
    const big = R * r * (.62 + .38 * open);
    let d = '';
    for (let deg = 0; deg <= 360; deg += 3) {
      const t = deg * Math.PI / 180, rr = big * (.8 + .2 * Math.pow(Math.abs(Math.cos(2.5 * t)), .55));
      d += (deg ? 'L' : 'M') + (c + rr * Math.cos(t - Math.PI / 2)).toFixed(1) + ' ' + (c + rr * Math.sin(t - Math.PI / 2)).toFixed(1);
    }
    return `<path d="${d}Z" fill="${cols[i]}"/>`;
  }).join('');
  return `<svg class="flower" viewBox="0 0 ${size} ${size}" width="${size}" height="${size}"><defs><radialGradient id="fg${size}"><stop offset="0" stop-color="#E7C684" stop-opacity=".35"/><stop offset="1" stop-color="#E7C684" stop-opacity="0"/></radialGradient></defs><circle cx="${c}" cy="${c}" r="${R * 1.1}" fill="url(#fg${size})"/><g class="breath">${layers}</g></svg>`;
}

function arc(size, stroke, segs) { // segs: [{from,to,color,op}] in turns 0..1
  const r = size / 2 - stroke, c = size / 2, L = 2 * Math.PI * r;
  return `<svg viewBox="0 0 ${size} ${size}" width="${size}" height="${size}">` + segs.map(s =>
    `<circle cx="${c}" cy="${c}" r="${r}" fill="none" stroke="${s.color}" stroke-opacity="${s.op ?? 1}" stroke-width="${stroke}" stroke-linecap="round" stroke-dasharray="${(s.to - s.from) * L - stroke * 1.6} ${L}" stroke-dashoffset="${-s.from * L}" transform="rotate(-90 ${c} ${c})" ${s.cls ? `class="${s.cls}"` : ''}/>`
  ).join('') + '</svg>';
}

/* ---------- screens: each returns the inner HTML for platform p ('a' or 'i') ---------- */
const S = {};

S.today = p => {
  const and = p === 'a';
  const head = and
    ? `<div class="hdr" style="top:44px"><span class="date">Saturday 28 November</span><span class="chipr">${arc(40, 3, [{ from: 0, to: .66, color: '#E7C684' }, { from: .66, to: 1, color: '#f2a65a', op: .35 }])}<img src="${I('shield')}" alt=""></span></div>`
    : `<div class="hdr" style="top:54px"><span class="date">Saturday</span><span class="chipr">${arc(40, 3, [{ from: 0, to: .66, color: '#E7C684' }, { from: .66, to: 1, color: '#f2a65a', op: .35 }])}<img src="${I('shield')}" alt=""></span></div>`;
  const bottom = and ? 84 : 98;
  return `<div class="room"><div class="light"></div><div class="cone"></div><div class="ledge" style="top:${and ? 376 : 382}px"></div></div>
  ${head}
  <div class="count" style="top:${and ? 96 : 104}px"><div class="n">11<small>d</small>5<small>h</small>9<small>m</small></div><p>clean, since 17 Nov</p></div>
  <img class="jar" src="${A('sapling.webp')}" alt="" style="top:${and ? 150 : 156}px">
  <i class="dew" style="left:146px;top:${and ? 236 : 242}px"></i><i class="dew" style="left:200px;top:${and ? 216 : 222}px"></i><i class="dew" style="left:178px;top:${and ? 282 : 288}px"></i>
  <div class="grow" style="top:${and ? 386 : 392}px"><div class="ln"><i style="width:78%"></i></div><span class="plaque">Bud · 4 of 7</span><p>1 h 09 more to Flower</p></div>
  <div style="position:absolute;left:18px;right:18px;top:${and ? 462 : 466}px">
    <div class="shelf"><div><img src="${I('pause')}"><span>Breathe</span></div><div><img src="${I('target')}"><span>Focus</span></div><div><img src="${I('notebook')}"><span>Notes</span></div><div><img src="${I('dial')}"><span>More</span></div></div>
    <div class="water" style="margin-top:12px"><img src="${I('drop')}"><b>Water with yesterday's 1 h 26</b><span>Tap</span></div>
  </div>
  <div style="position:absolute;z-index:9;left:18px;right:18px;bottom:${bottom}px"><button class="gbtn"><img src="${I('lifebuoy')}">Help now</button><p class="quiet" style="margin-top:9px">Had a hard moment</p></div>`;
};

S.shield = p => {
  const and = p === 'a';
  const panes = and
    ? [['eye', 'See which app is open', 'Unrot reads the app’s name, never what you type.'], ['magnifier', 'Filter websites', 'Closes adult sites in every browser.'], ['book', 'Adult words in apps', 'Stops adult searches before results load.']]
    : [['magnifier', 'Adult sites in Safari', 'Six blockers with the signed list.'], ['phone', 'Adult sites in every app', 'The DNS filter on this iPhone.'], ['eye', 'Apple’s adult filter', 'Screen Time, for other browsers.']];
  return `<div style="position:absolute;inset:0;overflow:hidden">
  <div class="hdr" style="top:${and ? 44 : 56}px"><span class="ttl">Shield</span></div>
  <div style="position:absolute;left:0;right:0;top:${and ? 102 : 112}px">
    <div class="ringwrap" style="width:168px;height:168px"><div class="glow"></div>${arc(168, 5, [{ from: 0, to: 1 / 3, color: '#E7C684' }, { from: 1 / 3, to: 2 / 3, color: '#E7C684' }, { from: 2 / 3, to: 1, color: '#f2a65a', op: .55, cls: 'pulse' }])}<img src="${I('shield')}" alt="" style="width:92px;margin:-46px 0 0 -46px"></div>
    <div class="verdict" style="margin-top:14px"><div class="k">2 of 3 panes closed</div><h3>One pane is still open</h3><p>Close it and adult content is shut on this ${and ? 'phone' : 'iPhone'}.</p></div>
    <div class="pad" style="margin-top:16px;display:grid;gap:10px">
      <div class="card hero next"><div class="head"><img class="obj" src="${I(panes[2][0])}"><div><b>${panes[2][1]}</b><span>${panes[2][2]}</span></div><em>Next</em></div>
        <p>${and ? 'Android asks for your OK once. Unrot shows you each tap.' : 'Turn on Content Restrictions in Screen Time. Unrot shows you each tap.'}</p><button class="gbtn" style="height:48px">Close this pane</button></div>
      <div class="card">${panes.slice(0, 2).map(x => `<div class="row"><img class="obj" src="${I(x[0])}"><div class="t"><b>${x[1]}</b><span>${x[2]}</span></div>${and ? '<span class="sw on"></span>' : '<span class="tick">✓</span>'}</div>`).join('')}</div>
    </div>
  </div></div>`;
};

S.rules = p => {
  const and = p === 'a';
  const rules = and
    ? [['hourglass', 'I give my feeds 45 minutes a day', 'Instagram, TikTok · 28 of 45 used', 62], ['pause', 'I wait 10 seconds before YouTube', 'Walked away 4 times this week'], ['moon', 'My phone sleeps from 22:30', 'Until 07:00 · calls still work']]
    : [['hourglass', 'I give my feeds 45 minutes a day', 'Screen Time limit · 28 of 45 used', 62], ['moon', 'My phone sleeps from 22:30', 'Until 07:00 · calls still work']];
  return `<div class="hdr" style="top:${and ? 44 : 56}px"><span class="ttl">Rules</span></div>
  <div style="position:absolute;left:0;right:0;top:${and ? 96 : 108}px">
    <div class="pad"><div class="card daybar"><div style="display:flex;justify-content:space-between"><b style="font:400 17px var(--serif)">Your day</b><span style="font-size:12.5px;color:var(--mut)">Quiet in 7 h 50</span></div>
      <div class="bar"><span class="q" style="left:0;width:29%"></span><span class="q" style="left:93.7%;width:6.3%"></span><span class="f" style="left:58%;width:4%"></span><span class="now" style="left:61%"></span></div>
      <div class="hrs"><span>0</span><span>6</span><span>12</span><span>18</span><span>24</span></div></div></div>
    <div class="pad" style="margin-top:10px"><div class="card">${rules.map(r => `<div class="rule"><img class="obj" src="${I(r[0])}"><div class="t"><b>${r[1]}</b><span>${r[2]}</span>${r[3] ? `<div class="lim"><i style="width:${r[3]}%"></i></div>` : ''}</div>${and ? '<span class="sw on"></span>' : '<span class="chev">›</span>'}</div>`).join('')}</div></div>
    <div class="sec">Ideas</div>
    <div class="pad ideas">
      <div class="idea goal"><em>For your goal</em><img src="${I('appplay')}"><b>Move YouTube to the web</b><span>Keep the videos, lose the pull.</span></div>
      <div class="idea"><img src="${I('bed')}" onerror="this.src='${I('moon')}'"><b>No phone in bed</b><span>Lock the feeds after 23:00.</span></div>
    </div>
    <div class="pad" style="display:grid;grid-template-columns:1fr 1.4fr;gap:10px;margin-top:14px"><button class="sbtn" style="white-space:nowrap;padding:0 12px"><img src="${I('target')}" style="width:26px">Focus now</button><button class="gbtn" style="height:46px;font-size:15px">New rule</button></div>
    ${and ? '' : '<p style="color:var(--faint);font-size:11.5px;padding:10px 22px 0">iPhone runs rules through Screen Time: limits and quiet hours.</p>'}
  </div>`;
};

S.progress = p => {
  const and = p === 'a';
  const trees = [['oak', 18, 70, 48], ['pine', 30, 78, 40], ['cherry', 44, 70, 44], ['olive', 58, 64, 50], ['maple', 72, 72, 44], ['gold', 84, 80, 40], ['oak', 10, 52, 30], ['pine', 26, 50, 28], ['maple', 90, 56, 30], ['willow', 64, 48, 30], ['sapling', 50, 44, 22]];
  const wk = [['oak', 54], ['pine', 40], ['cherry', 62], ['olive', 30], ['maple', 70], ['gold', 48], ['sapling', 26]];
  return `<div class="wood"><div class="sky"></div><div class="moon"></div>${[[40, 60], [90, 90], [150, 70], [230, 110], [300, 54], [200, 50]].map(s => `<i class="star" style="left:${s[0]}px;top:${s[1]}px"></i>`).join('')}
    <img class="hill" src="${A('t-hill.webp')}" alt="">
    ${trees.map(t => `<img class="tr" src="${A('t-' + t[0] + '.webp')}" style="left:${t[1]}%;bottom:${t[2] - 26}px;width:${t[3]}px">`).join('')}
    <div class="hdr" style="top:${and ? 44 : 56}px"><span class="ttl">Progress</span></div>
    <div class="over" style="top:${and ? 96 : 104}px"><div class="k">Given back since 17 Nov</div><div class="big">38<small> h </small>20<small> m</small></div><div class="chips"><span>11 trees</span><span>About 3 h 29 a day</span></div></div>
  </div>
  <div class="seg"><button class="on">Week</button><button>Month</button><button>All</button></div>
  <div class="pad" style="margin-top:10px"><div class="card week"><div style="display:flex;justify-content:space-between;margin-bottom:6px"><b style="font:400 16px var(--serif)">This week</b><span style="font-size:12px;color:var(--mut)">Tree height = time given back</span></div>
    <div class="days">${wk.map(d => `<div><img src="${A('t-' + d[0] + '.webp')}" style="width:${Math.round(d[1] * .62)}px;height:${d[1] + 16}px"></div>`).join('')}</div>
    <div class="lbl"><span>S</span><span>M</span><span>T</span><span>W</span><span>T</span><span>F</span><span class="on">S</span></div></div></div>
  <div class="pad" style="margin-top:10px"><div class="card gauge"><svg viewBox="0 0 220 118"><path d="M14 110a96 96 0 0 1 192 0" fill="none" stroke="#2a2a2e" stroke-width="10" stroke-linecap="round"/><path d="M14 110a96 96 0 0 1 192 0" fill="none" stroke="#E7C684" stroke-width="10" stroke-linecap="round" stroke-dasharray="302" stroke-dashoffset="${(302 * .59).toFixed(0)}"/></svg><div class="pc">41%</div><p>less time on feeds than your first week<br><span style="color:var(--faint)">Before 3 h 45 a day · now 2 h 13</span></p></div></div>`;
};

S.you = p => {
  const and = p === 'a';
  return `<div class="hdr" style="top:${and ? 44 : 56}px"><span class="ttl">You</span></div>
  <div style="position:absolute;left:0;right:0;top:${and ? 96 : 108}px" class="pad">
    <div class="card me"><div class="who"><span class="av"><img src="${A('sapling.webp')}"></span><div><b>Sam</b><span>Gardener since 17 Nov · Bud</span></div></div><q>I want my evenings back for reading and sleep.</q></div>
    <div class="recs" style="margin-top:10px"><div class="card"><b>11</b><span>days clean</span></div><div class="card"><b>38 h</b><span>given back</span></div><div class="card"><b>23</b><span>times walked away</span></div></div>
    <div class="card" style="margin-top:10px"><div class="row"><img class="obj" src="${I('leaf')}"><div class="t"><b>Share your sprout</b><span>Your plant and time back. Never anything about adult content.</span></div><span class="chev">›</span></div>
      <div class="row"><img class="obj" src="${I('tree')}"><div class="t"><b>Unrot Plus</b><span>Phone, Mac and browser as one</span></div><span class="chev">›</span></div></div>
    <div class="card" style="margin-top:10px">${[['lock', 'Lock', 'Hold to turn off · 30 s'], ['people', 'Someone who keeps me', 'Not set'], ['bell', 'Reminders', 'Morning water, evening tree']].map(r => `<div class="row"><img class="obj" src="${I(r[0])}"><div class="t"><b>${r[1]}</b><span>${r[2]}</span></div><span class="chev">›</span></div>`).join('')}</div>
  </div>`;
};

S.breathe = p => `<div class="room" style="height:100%"><div class="light" style="background:radial-gradient(60% 40% at 50% 42%,rgba(231,198,132,.2),transparent)"></div></div>
  <div class="moment" style="align-content:start;padding-top:${p === 'a' ? 110 : 120}px">
    <div class="cap">Breath 2 of 3</div>
    <div style="position:relative;margin-top:22px">${arc(270, 3, [{ from: 0, to: 1, color: '#fff', op: .08 }, { from: 0, to: .55, color: '#E7C684' }])}<div style="position:absolute;inset:10px">${flower(250, .8)}</div></div>
    <h3>Breathe in</h3><p>4 in · hold 2 · out 6. The wave passes on its own.</p>
  </div>
  <div class="mom-actions"><p class="quiet" style="color:var(--goldText)">It passed</p><p class="quiet" style="color:var(--faint);font-weight:500">Stop</p></div>`;

S.pause = p => p === 'a' ? `<div class="moment" style="align-content:start;padding-top:120px">
    <div class="apptile"><img src="${I('appplay')}"></div>
    <h3>YouTube opens in 5</h3><p>You opened it 6 times today. Is this one on purpose?</p>
    <div style="position:relative;margin-top:24px;width:190px;height:190px">${arc(190, 3, [{ from: 0, to: 1, color: '#fff', op: .08 }, { from: 0, to: .4, color: '#E7C684' }])}<div style="position:absolute;inset:8px">${flower(174, .55)}</div></div>
  </div>
  <div class="mom-actions"><button class="gbtn">I don’t need it</button><button class="sbtn">Open for 5 minutes</button></div>`
  : `<div class="room" style="height:100%"><div class="light" style="background:radial-gradient(60% 36% at 50% 34%,rgba(231,198,132,.14),transparent)"></div></div>
  <div class="moment" style="align-content:start;padding-top:190px">
    <img src="${I('hourglass')}" style="width:84px">
    <h3>YouTube is resting</h3><p>Your feeds had their 45 minutes today. They open again tomorrow.</p>
  </div>
  <div class="mom-actions"><button class="gbtn">Close</button><button class="sbtn">Ask for 5 more minutes</button></div>`;

S.closed = p => `<div class="room" style="height:100%"><div class="light" style="background:radial-gradient(60% 36% at 50% 30%,rgba(231,198,132,.16),transparent)"></div></div>
  <div class="moment" style="align-content:start;padding-top:${p === 'a' ? 96 : 108}px">
    <div class="ringwrap" style="width:150px;height:150px">${arc(150, 4, [{ from: 0, to: 1, color: '#E7C684' }])}<img src="${I('shield')}" style="width:86px;margin:-43px 0 0 -43px"></div>
    <h3>This page is closed</h3><p>You closed adult sites on 17 Nov. The urge is real, and it is a wave.</p>
    <div class="reason"><small>Your reason</small>I want my evenings back for reading and sleep.</div>
  </div>
  <div class="mom-actions"><button class="gbtn">Breathe for one minute</button><button class="sbtn">Go back</button></div>`;

S.focus = p => `<div class="moment" style="align-content:start;padding-top:${p === 'a' ? 100 : 110}px">
    <div class="cap">Focus · until 11:10</div>
    <div class="dial" style="margin-top:20px">${arc(250, 5, [{ from: 0, to: 1, color: '#fff', op: .07 }, { from: 0, to: .36, color: '#E7C684' }])}<div class="mid"><img class="mask" src="${A('sapling.webp')}"></div></div>
    <div style="font:300 46px/1 var(--serif);margin-top:16px;letter-spacing:-.03em">16:02</div>
    <p>Feeds are closed. Your plant grows while you work.</p>
    <div style="display:flex;gap:8px;margin-top:18px">${['Rain', 'Wind', 'Hum', 'Quiet'].map((s, i) => `<span class="tag" style="${i === 0 ? 'background:#241d10;color:var(--goldText)' : ''};padding:7px 12px;font-size:12.5px">${s}</span>`).join('')}</div>
  </div>
  <div class="mom-actions"><p class="quiet" style="color:var(--faint);font-weight:500">Hold to leave</p></div>`;

S.seed = p => `<div class="room" style="height:100%"><div class="light"></div><div class="cone"></div></div>
  <div class="moment" style="align-content:start;padding-top:${p === 'a' ? 96 : 108}px">
    <div class="cap">Unrot</div>
    <h3 style="margin-top:12px">Plant your seed</h3><p>It grows on the time you take back from feeds. It never goes backwards.</p>
    <div style="position:relative;width:300px;height:330px;margin-top:6px">
      <img class="mask" src="${A('base.webp')}" style="position:absolute;inset:0;width:300px">
      <img src="${I('point')}" onerror="this.remove()" style="position:absolute;right:10px;top:40px;width:70px;transform:rotate(-12deg)">
    </div>
  </div>
  <div class="mom-actions"><button class="gbtn">Swipe the seed in</button><p class="quiet" style="color:var(--faint);font-weight:500">Quick start · 1 minute</p></div>`;

S.help = p => S.today(p);
const HELP_SHEET = p => `<div class="scrim"></div><div class="sheet"><b style="font:400 24px var(--serif)">The wave will pass</b><p style="color:var(--mut);font-size:13.5px;margin-top:4px">Most urges fade in about ten minutes. Pick one thing.</p>
  <div class="plan">${[['pause', 'Breathe with me', '1 min', 1], ['shoe', 'Walk away from the phone', '10 min'], ['notebook', 'Read my reason', ''], ['people', 'Message someone', '']].map(x => `<div class="${x[3] ? 'on' : ''}"><img src="${I(x[0])}" onerror="this.src='${I('leaf')}'" style="width:30px">${x[1]}<b>${x[2]}</b></div>`).join('')}</div>
  <button class="gbtn">Start</button></div>`;

/* ---------- board ---------- */
const SCREENS = [
  { k: 'today', tab: 'today', n: 'Today', d: 'A lit room with the jar in the middle. One number, one growth line, four tools on a brass shelf, one gold button.',
    pts: ['<b>Same on both:</b> count, jar, plaque, shelf, water row, Help now.', '<b>Android:</b> full date top left, Help now sits above the bottom bar.', '<b>iPhone:</b> short date under the island; Help now is also the round button beside the tab bar, so it is one thumb away on every tab.'],
    st: ['a:built', 'i:built', 'n:round Help button on iPhone'] },
  { k: 'help', tab: 'today', n: 'Help now', d: 'A sheet over Today, not a new page: one line of comfort, four ways out, Breathe picked already.',
    pts: ['<b>Why a sheet:</b> in a hard moment, fewer screens. The room stays visible behind it.', '<b>Android:</b> Material bottom sheet with its handle. <b>iPhone:</b> system sheet at medium height.'],
    st: ['n:new on both'], over: HELP_SHEET },
  { k: 'shield', tab: 'shield', n: 'Shield', d: 'The shield in a ring of three panes. The open pane is the only expanded card and carries the only gold button.',
    pts: ['<b>Android panes:</b> see which app is open, filter websites, adult words in apps.', '<b>iPhone panes:</b> Safari blockers, DNS filter, Apple’s adult filter. Same three-arc ring.', '<b>Android</b> keeps switches on closed panes (they can be turned off); <b>iPhone</b> shows a tick, since iOS settings live in Settings.'],
    st: ['a:built', 'i:built', 'n:“Close this pane” wording'] },
  { k: 'rules', tab: 'rules', n: 'Rules', d: 'Your day as one bar, rules written as your own sentences, one idea for your goal, one gold action.',
    pts: ['<b>Android:</b> wait, daily limit and quiet hours, each with a switch.', '<b>iPhone:</b> Screen Time allows limits and quiet hours only, so the wait rule is not shown and the page says so in one line.'],
    st: ['a:built', 'i:partly', 'n:day bar on iPhone'] },
  { k: 'progress', tab: 'progress', n: 'Progress', d: 'The painted hill with a tree per day, the gold total, a week of trees whose height is the minutes, one honest comparison.',
    pts: ['<b>Same on both:</b> hill, Week/Month/All, tree week, arc gauge.', 'Habit tiles and Earned follow under the gauge (not drawn here).'],
    st: ['a:built', 'i:built'] },
  { k: 'you', tab: 'you', n: 'You', d: 'The gardener: jar avatar, own reason in serif, only records that have grown, quiet Share and Plus.',
    pts: ['Share never mentions adult content.', 'Settings rows use the brass objects, never line icons.'],
    st: ['a:built', 'i:built'] },
  { k: 'breathe', n: 'Breathe', d: 'The five-layer gold flower you chose, inside a thin ring that fills over three breaths. “It passed” is there from the start.',
    pts: ['Full screen on both, no tab bar.', '<b>iPhone:</b> light haptic on each turn of the breath. <b>Android:</b> the same with the vibrator.'],
    st: ['a:built', 'i:to build'] },
  { k: 'pause', n: 'Pause before an app', d: 'A five-second wait with the small flower. Leaving is gold, opening is stone.',
    pts: ['<b>Android:</b> shown over the app when it opens.', '<b>iPhone:</b> Apple’s Screen Time shield allows only an icon, words and two buttons. It shows when a limit ends, in Unrot’s colours, with no flower and no countdown.'],
    st: ['a:built', 'i:limited by iOS'] },
  { k: 'closed', n: 'A closed page', d: 'What someone sees when an adult page is stopped: the full ring, the date they closed it, their own reason, Breathe in gold.',
    pts: ['<b>Android:</b> Unrot’s own page. <b>iPhone:</b> Safari’s blocked page links to this screen inside the app.'],
    st: ['a:built', 'i:to build'] },
  { k: 'focus', n: 'Focus', d: 'The jar inside the timer ring, a quiet sound, hold to leave.',
    pts: ['Sounds are made on the phone, no files.', '<b>iPhone:</b> Live Activity on the lock screen while Focus runs (proposed).'],
    st: ['a:built', 'i:to build', 'n:Live Activity'] },
  { k: 'seed', n: 'First screen', d: 'Earth and a seed. Swipe it in, the glass comes down, the sprout appears. Then the setup.',
    pts: ['A brass finger shows the swipe once.', 'Quick start and the full setup both start here.'],
    st: ['a:built', 'i:built'] },
];

const TAG = { a: ['a', 'Android'], i: ['i', 'iPhone'], n: ['n', 'New'] };
document.getElementById('nav').innerHTML = '<div>' + SCREENS.map(s => `<a href="#${s.k}">${s.n}</a>`).join('') + '<a href="#diff">Differences</a></div>';
document.getElementById('screens').innerHTML = SCREENS.map((s, i) => `
  <section class="scr" id="${s.k}">
    <div class="about"><span class="no">${String(i + 1).padStart(2, '0')}</span><h2>${s.n}</h2><p>${s.d}</p>
      <div class="tags">${s.st.map(t => { const [c, ...r] = t.split(':'); return `<span class="tag ${TAG[c][0]}">${c === 'n' ? '' : TAG[c][1] + ' · '}${r.join(':')}</span>`; }).join('')}</div>
      <ul>${s.pts.map(x => `<li>${x}</li>`).join('')}</ul></div>
    <div class="pair">
      <figure>${chrome('a', s.tab, S[s.k]('a'), { over: s.over ? s.over('a') : '' })}<figcaption>Android</figcaption></figure>
      <figure>${chrome('i', s.tab, S[s.k]('i'), { over: s.over ? s.over('i') : '' })}<figcaption>iPhone</figcaption></figure>
    </div>
  </section>`).join('');

// the breath flower moves: 4 in, 2 hold, 6 out
(function breathe() {
  const gs = document.querySelectorAll('.breath');
  if (matchMedia('(prefers-reduced-motion: reduce)').matches) return;
  const t0 = performance.now();
  (function f(t) {
    const s = ((t - t0) / 1000) % 12;
    const o = s < 4 ? s / 4 : s < 6 ? 1 : 1 - (s - 6) / 6;
    const k = .82 + .18 * (o * o * (3 - 2 * o));
    gs.forEach(g => { g.style.transformOrigin = '50% 50%'; g.style.transform = `scale(${k})`; });
    requestAnimationFrame(f);
  })(t0);
})();

// the local preview server drops requests when the Mac is busy: try a picture again a few times
document.querySelectorAll('img').forEach(img => {
  let n = 0;
  const retry = () => { if (n++ < 4) setTimeout(() => { img.src = img.getAttribute('src').split('?')[0] + '?r=' + n; }, 300 * n); };
  img.addEventListener('error', retry);
  if (img.complete && img.naturalWidth === 0) retry();
});
