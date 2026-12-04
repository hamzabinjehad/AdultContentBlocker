// Page evidence: once a page's own pictures prove it adult, the whole page
// closes instead of showing a page of covered holes. Both scanners below (img
// and video, and CSS backgrounds) report every adult verdict they get. The rule
// is visual/decisions.js pageEscalates (BlockNSFW's idea): at least 3 adult
// pictures or videos, and at least a quarter of everything checked on this
// address. A new address (including a pushState route) starts the count again.
// Nothing is stored: the counts live in this page and die with it.
if (!globalThis.HisnPageEvidence) {
  globalThis.HisnPageEvidence = (() => {
    const MIN_ADULT = 3, MIN_SHARE = 0.25;
    const escalates = (adult, checked) => checked > 0 && adult <= checked && adult >= MIN_ADULT && adult / checked >= MIN_SHARE;
    // Each picture or video counts once; one that turns adult later (a video
    // frame) still counts as adult, once.
    let route = null, seen, adultSeen, adult = 0, checked = 0, closed = false;
    const fresh = () => ({ keys: new Set(), nodes: new WeakSet() });
    const has = (set, item) => (typeof item === 'object' ? set.nodes.has(item) : set.keys.has(item));
    const add = (set, item) => { if (typeof item === 'object') set.nodes.add(item); else set.keys.add(item); };
    const here = () => { try { return String(location.href).split('#')[0]; } catch { return ''; } };
    function record(item, isAdult) {
      if (closed || item == null) return false;
      const now = here();
      if (now !== route) { route = now; seen = fresh(); adultSeen = fresh(); adult = 0; checked = 0; }
      if (!has(seen, item)) { add(seen, item); checked++; }
      if (isAdult === true && !has(adultSeen, item)) { add(adultSeen, item); adult++; }
      if (!escalates(adult, checked)) return false;
      closed = true;
      const api = globalThis.browser ?? globalThis.chrome;
      try { api?.runtime?.sendMessage?.({ type: 'visualPageAdult' })?.catch?.(() => {}); } catch { /* the page still closes */ }
      try { location.replace(api.runtime.getURL('blocked.html') + '?reason=pictures'); } catch { /* nothing else to do */ }
      return true;
    }
    return Object.freeze({ record, escalates, counts: () => ({ adult, checked, closed }) });
  })();
}

(() => {
  if (globalThis.__hisnVisualScanner) return;
  const api = globalThis.browser ?? globalThis.chrome;
  if (!api?.runtime?.sendMessage || !globalThis.HisnVisualCapture) return;
  // A fresh injection must not reuse DOM reveal markers from an old scanner.
  document.documentElement?.setAttribute?.('data-hisn-visual-gate','pending');
  document.documentElement?.setAttribute?.('data-hisn-visual-images','pending');
  document.documentElement?.setAttribute?.('data-hisn-visual-videos','pending');
  for (const node of document.querySelectorAll('img,video')) delete node.dataset.hisnVisual;
  const media = new Map();
  // Completed verdicts belong to their DOM nodes, independently of the 128
  // active preparation slots. Weak keys do not retain old gallery/feed nodes.
  const retained = new WeakMap();
  let prefs = { inspectVisual: false, personBlur: 'off' }, inflight = 0, stopped = false, policyRevision = 0, admissionCursor = 0;
  // True only when the worker says this browser cannot host the local engine
  // at all. Such a browser will never produce a ready verdict, so the
  // pre-display gate must open instead of leaving every image hidden forever.
  // Transient inference failures keep the fail-closed gate.
  let engineUnavailable = false;
  let pumpTimer;
  let viewportTimer;
  let freshStreak = 0;
  let requestSequence = 0;
  function requestId() {
    try {
      if (typeof crypto.randomUUID === 'function') return `v_${crypto.randomUUID().replaceAll('-', '')}`;
      if (typeof crypto.getRandomValues === 'function') return `v_${Array.from(crypto.getRandomValues(new Uint8Array(16)), value => value.toString(16).padStart(2,'0')).join('')}`;
    } catch { /* These are correlation IDs, not credentials. */ }
    return `v_${Date.now()}_${++requestSequence}`;
  }
  let preferencesReady = false, preferenceRequest = false;
  let warmed = false;
  const MAX_INFLIGHT = 4;
  // Pictures this far below the screen are checked before they are scrolled
  // to, so reading down a page does not wait on each new row.
  const AHEAD_PX = 700;
  function queuePass() {
    if (stopped || pumpTimer !== undefined) return;
    // Yield to the browser, but do not add a one-second wait per ready image.
    pumpTimer = setTimeout(() => { pumpTimer = undefined; void pass(); }, 0);
  }
  const active = () => !engineUnavailable && (prefs.inspectVisual || prefs.personBlur !== 'off');
  const personApplies = node => prefs.personBlur !== 'off' && (prefs.personMedia === 'both'
    || prefs.personMedia === (node.tagName === 'VIDEO' ? 'videos' : 'images'));
  const applies = node => !engineUnavailable && (prefs.inspectVisual || personApplies(node));
  const presentation = () => JSON.stringify([prefs.personRegion,prefs.personEffect,prefs.personMedia]);
  function applyGate() {
    const root=document.documentElement;
    root?.setAttribute?.('data-hisn-visual-gate',active()?'on':'off');
    // People only, covered with a blur: unchecked pictures wait blurred, not removed (visual-gate.css).
    root?.setAttribute?.('data-hisn-visual-wait',!prefs.inspectVisual&&prefs.personEffect==='blur'?'blur':'hide');
    root?.setAttribute?.('data-hisn-visual-images',applies({tagName:'IMG'})?'on':'off');
    root?.setAttribute?.('data-hisn-visual-videos',applies({tagName:'VIDEO'})?'on':'off');
  }
  const source = node => node.srcObject || node.currentSrc || node.src || '';
  const corsMode = node => node.tagName === 'IMG' ? node.getAttribute?.('crossorigin') ?? null : null;
  const held = record => record.hidden && record.blockedSource === source(record.node)
    && (record.blockKind === 'person' ? personApplies(record.node) && record.blockedPreference === prefs.personBlur && record.blockedPresentation === presentation() : prefs.inspectVisual);
  const visible = node => {
    const rect = node.getBoundingClientRect();
    // Size is not evidence of safety. Every nonzero visible selected image or
    // video is admitted, including 16/32px thumbnails. Zero-area media has an
    // explicit unknown state and is reconsidered when its layout changes.
    return rect.width > 0 && rect.height > 0 && rect.bottom >= 0 && rect.top <= innerHeight + AHEAD_PX
      && rect.right >= 0 && rect.left <= innerWidth;
  };
  // A playing video is sampled every half second of playback, whether the
  // page can read its frames or the extension follows it by address. It was
  // every two seconds, and once only for a video from another site, which
  // left everything after its opening frames unchecked. One check takes some
  // 20-40 ms, so this is a small part of one core while a video plays.
  const VIDEO_STEP = 0.5;
  const signature = node => node.tagName === 'VIDEO' ? Math.floor(node.currentTime / VIDEO_STEP)
    : `${node.naturalWidth}:${node.naturalHeight}:${Math.floor(Date.now() / 10000)}`;
  const captureKey = result => typeof result?.captureKey === 'string' && /^[a-f0-9]{64}$/.test(result.captureKey)
    ? result.captureKey : null;
  function mark(record, state, reason) {
    record.state = state; record.reason = reason || null;
    if (record.node.dataset.hisnVisual !== state) record.node.dataset.hisnVisual = state;
    if (reason) {
      if (record.node.dataset.hisnVisualReason !== reason) record.node.dataset.hisnVisualReason = reason;
    }
    else delete record.node.dataset.hisnVisualReason;
  }
  function restore(record) {
    const { node } = record;
    record.effect?.dispose(); record.effect = null;
    record.effectIdentity = null;
    if (node.style.getPropertyValue('filter') === 'blur(24px)') {
      if (record.filter) node.style.setProperty('filter', record.filter, record.filterPriority);
      else node.style.removeProperty('filter');
    }
    if (node.style.getPropertyValue('visibility') === 'hidden' && record.hidden) {
      if (record.visibility) node.style.setProperty('visibility', record.visibility, record.visibilityPriority);
      else node.style.removeProperty('visibility');
    }
    delete node.dataset.hisnVisual;
    delete node.dataset.hisnVisualReason;
    record.state = null; record.reason = null;
    record.hidden = false;
  }
  function cancel(record) {
    record.generation++;
    if (record.request) {
      record.signature = null;
      api.runtime.sendMessage({ type: 'cancelVisualMedia', id: record.request }).catch(() => {});
    }
    record.request = null;
  }
  function restoreImageMode(record) {
    // Only release our own anonymous load. A page's later authored mode is
    // never ours to overwrite. Normal clean verdicts must NOT undo this: doing
    // so would reload opaque pixels that were not the pixels just inspected.
    if (record.corsOwned && corsMode(record.node) === 'anonymous') {
      record.node.removeAttribute('crossorigin');
      record.corsAttemptSource = null;
    }
    record.corsOwned = false;
  }
  function retryImageMode(record) {
    const { node } = record, url = source(node);
    // Preserve explicit author modes, including use-credentials. Retry once
    // per selected source without creating a privileged URL-fetch proxy.
    if (node.tagName !== 'IMG' || corsMode(node) !== null || !/^https?:\/\//i.test(url)
        || record.corsAttemptSource === url || typeof node.setAttribute !== 'function') return false;
    record.corsAttemptSource = url;
    mark(record, 'pending', 'awaiting-image-reload');
    node.setAttribute('crossorigin', 'anonymous');
    record.corsOwned = true;
    record.corsMutationPending = true;
    record.corsMode = corsMode(node);
    return true;
  }
  // The anonymous reload failed: this server does not let pages read its
  // pictures. Give the page its own image back and have the extension fetch
  // the same address instead (see visual/fetch-capture.js). Once per source.
  function fetchFallback(record) {
    const { node } = record, url = source(node);
    if (node.tagName !== 'IMG' || !record.corsOwned || corsMode(node) !== 'anonymous'
        || !/^https?:\/\//i.test(url) || record.urlSource === url) return false;
    restoreImageMode(record);
    record.corsMode = corsMode(node);
    // The reload was tried for this source; do not start it again.
    record.corsAttemptSource = url;
    record.urlSource = url;
    record.signature = null; record.retryAt = 0; record.failures = 0;
    record.preparedSource = url;
    if (!held(record)) mark(record, 'pending', 'awaiting-check');
    queuePass();
    return true;
  }
  const failedReload = node => node.tagName === 'IMG' && node.complete === true && !(node.naturalWidth > 0);
  function invalidate(record) {
    cancel(record);
    // A seek or stronger person preference is not permission to reveal a
    // video already classified adult. Keep that source withheld until it is
    // replaced or adult filtering is deliberately disabled while unlocked.
    if (!held(record)) restore(record);
    record.source = source(record.node);
    record.policyRevision = policyRevision;
    record.route = location.href;
    record.signature = null;
    record.retryAt = 0; record.failures = 0;
    record.preparedSource = null;
    if (!held(record) && applies(record.node)) mark(record, 'pending', 'awaiting-check');
    queuePass();
  }
  // A seek, a quality switch or a loop restart of a video that is already
  // showing is the same source at another moment. Blanking it until the next
  // verdict made videos flicker and hid the first second after every seek,
  // while protecting nothing: between two samples a playing video is not
  // re-judged either. So it stays visible and is sampled again at once; a
  // positive verdict still hides it. A new source is never treated this way.
  const SOFT_EVENTS = ['seeking', 'resize', 'loadeddata', 'loadedmetadata'];
  function resample(record, type) {
    const { node } = record;
    if (node.tagName !== 'VIDEO' || !SOFT_EVENTS.includes(type) || record.state !== 'checked' || record.hidden
        || record.source !== source(node) || record.policyRevision !== policyRevision || record.route !== location.href
        || !applies(node)) return false;
    cancel(record);
    record.signature = null; record.retryAt = 0;
    queuePass();
    return true;
  }
  function suspend(record) {
    record.resizeObserver?.disconnect();
    record.resizeObserver = null;
    for (const [event, handler] of record.listeners) record.node.removeEventListener(event, handler);
    record.listeners = [];
    media.delete(record.node);
  }
  function release(record) {
    cancel(record); restore(record); restoreImageMode(record); suspend(record);
    retained.delete(record.node);
  }
  function releaseAll() {
    for (const record of [...media.values()]) release(record);
    for (const node of document.querySelectorAll('img,video')) {
      const record = retained.get(node);
      if (record) release(record);
    }
    media.clear();
  }
  function detach(record) {
    cancel(record); suspend(record);
    if (record.corsOwned) {
      // Weak retained records cannot be enumerated at stop(). Release the
      // attribute on removal and revoke any old reveal before reinsertion.
      if (!held(record)) restore(record);
      restoreImageMode(record); record.signature = null;
      record.corsMode = corsMode(record.node);
      if (!held(record)) mark(record, 'pending', 'awaiting-check');
    } else if (record.effect) {
      restore(record); record.signature = null; mark(record, 'pending', 'awaiting-check');
    }
  }
  function unknown(record, reason) {
    mark(record, 'unknown', typeof reason === 'string' ? reason.slice(0, 80) : 'inspection-failed');
    record.failures = Math.min((record.failures || 0) + 1, 6);
    record.retryAt = Date.now() + Math.min(30000, 1000 * 2 ** (record.failures - 1));
    suspend(record);
  }
  function needsWork(record) {
    return !held(record) && !record.request && !(record.retryAt > Date.now())
      && (record.signature === null || record.signature !== signature(record.node) || record.state === 'unknown');
  }
  function discover() {
    if (stopped) return;
    for (const [node, record] of media) if (!node.isConnected) {
      detach(record);
    }
    const nodes = document.querySelectorAll('img,video');
    // Check weak verdicts against current source, route and policy before using
    // a reveal marker. This also covers detached nodes when they return.
    for (const node of nodes) {
      const record = retained.get(node);
      if (!record) continue;
      if (!applies(node)) { release(record); continue; }
      const mode = corsMode(node);
      if (record.corsMode !== mode) {
        record.corsOwned = false;
        record.corsMode = mode;
        invalidate(record);
      }
      if (record.source !== source(node) || record.policyRevision !== policyRevision || record.route !== location.href
          || record.effect?.valid && !record.effect.valid()) invalidate(record);
      if (record.state && (node.dataset.hisnVisual !== record.state || (node.dataset.hisnVisualReason || null) !== record.reason)) {
        mark(record, record.state, record.reason);
      }
      if (!record.request && !visible(node)) suspend(record);
    }
    if (!active() || document.hidden) return;
    for (const node of nodes) {
      if (!applies(node)) continue;
      let record = retained.get(node);
      if (!record) {
        record = { node, source: source(node), corsMode: corsMode(node), generation: 0, signature: null, request: null,
          policyRevision, route: location.href,
          filter: node.style.getPropertyValue('filter'), filterPriority: node.style.getPropertyPriority('filter'),
          visibility: node.style.getPropertyValue('visibility'), visibilityPriority: node.style.getPropertyPriority('visibility'), hidden: false, blockedSource: null, listeners: [] };
        retained.set(node, record);
        mark(record, 'pending', 'awaiting-check');
        // The first picture on a page starts the models while it is still
        // downloading. One message per page; a failure changes nothing.
        if (!warmed) { warmed = true; api.runtime.sendMessage({ type: 'warmVisualEngine' }).catch(() => {}); }
      }
      const rect = node.getBoundingClientRect();
      if (!(rect.width > 0 && rect.height > 0)) {
        if (!held(record)) mark(record, 'unknown', 'zero-area');
      }
    }
    // First checks/source replacements precede periodic resampling. Otherwise
    // a slow model can make the first gallery items due again before item 129
    // gets a slot. Repeat work rotates its admission point for the same reason.
    for (let repeat = 0; repeat < 2; repeat++) {
      const start = repeat ? admissionCursor % Math.max(1, nodes.length) : 0;
      for (let offset = 0; offset < nodes.length && media.size < 128; offset++) {
        const index = (start + offset) % nodes.length, node = nodes[index], record = retained.get(node);
        if (!record || media.has(node) || !visible(node) || !needsWork(record)) continue;
        if ((record.signature === null) !== (repeat === 0)) continue;
        media.set(node, record);
        admissionCursor = index + 1;
        if(typeof ResizeObserver==='function') {
          record.resizeObserver=new ResizeObserver(()=>{
            if(record.effect?.valid&&!record.effect.valid())invalidate(record);
          });
          record.resizeObserver.observe(node);
        }
        queuePass();
        // Only active preparation owns node listeners. Settled weak verdicts
        // use shared document handlers, so completion releases this capacity.
        for (const event of ['load', 'loadeddata', 'loadedmetadata', 'resize', 'seeking', 'emptied']) {
          const handler = () => { if (!resample(record, event)) invalidate(record); };
          record.listeners.push([event, handler]); node.addEventListener(event, handler);
        }
        record.listeners.push(['playing', onMediaEvent]); node.addEventListener('playing', onMediaEvent);
      }
    }
  }
  function onMediaEvent(event) {
    const record = retained.get(event.target);
    if (!record || stopped) return;
    if (event.type === 'playing') {
      // Buffering recovery also emits playing. It does not replace decoded
      // media, and must not cancel an inspection or restart unknown backoff.
      if (record.source !== source(record.node) || record.policyRevision !== policyRevision || record.route !== location.href) invalidate(record);
      if (held(record)) record.node.pause();
      else queuePass();
      return;
    }
    if (!resample(record, event.type)) invalidate(record);
  }
  function prepareImages() {
    if (typeof globalThis.HisnVisualCapture.probe !== 'function') return;
    let prepared = 0;
    for (const record of media.values()) {
      const node = record.node, url = source(node);
      if (node.tagName !== 'IMG' || record.request || record.signature !== null
          || record.retryAt > Date.now() || record.preparedSource === url || corsMode(node) !== null
          || !visible(node) || !applies(node) || !(node.naturalWidth > 0 && node.naturalHeight > 0)) continue;
      if (prepared++ === 4) break;
      record.preparedSource = url;
      let result;
      try { result = globalThis.HisnVisualCapture.probe(node); } catch { continue; }
      if (result?.reason === 'inaccessible-pixels' && retryImageMode(record)) unknown(record, 'awaiting-image-reload');
    }
  }
  async function pass() {
    if (stopped || document.hidden || !active()) return;
    discover();
    prepareImages();
    // A few pictures may be on their way at once: the model judges the ones
    // that are waiting together in a single call, so sending them one by one
    // would waste it.
    if (inflight >= MAX_INFLIGHT) return;
    // Favor fresh visible items, but reserve a video-monitoring slot after four
    // first checks so continuous scrolling cannot starve a playing source.
    // The inference engine itself remains strictly serialized.
    const priority = record => record.signature === null ? 0
      : freshStreak >= 4 && record.node.tagName === 'VIDEO' ? -1 : 1;
    // Among equals: what is on screen before what is just below it, then the
    // largest first, so the picture someone is looking at is not queued behind
    // a row of icons.
    const weight = record => {
      const rect = record.node.getBoundingClientRect();
      return (rect.top <= innerHeight ? 1e9 : 0) + Math.min(1e8, rect.width * rect.height);
    };
    const weights = new Map();
    for (const record of media.values()) weights.set(record, weight(record));
    const records = [...media.values()].sort((a,b) => priority(a) - priority(b) || weights.get(b) - weights.get(a));
    for (const record of records) {
      const node = record.node;
      if (record.request || !visible(node) || !applies(node)) continue;
      if (record.retryAt > Date.now()) continue;
      // currentSrc covers <picture>/srcset choices; srcObject must be compared
      // by identity because distinct MediaStreams stringify identically.
      if (record.source !== source(node)) invalidate(record);
      const video = node.tagName === 'VIDEO';
      // Images can animate or be updated behind an unchanged URL. Periodic
      // bounded rechecks improve that coverage; they are not every-frame scans.
      const sample = signature(node);
      const firstCheck = record.signature === null;
      if (held(record)) {
        node.style.setProperty('visibility', 'hidden', 'important');
        if (video) node.pause();
        suspend(record);
        continue;
      }
      if (record.signature === sample && record.state !== 'unknown') { suspend(record); continue; }
      // New sources, seeks and policy changes already revoke their verdict.
      // Periodic monitoring of an unchanged, checked source must not blank a
      // normal player on every sample. A failed/unknown or positive result
      // still withholds it. This is sampling, not every-frame certification.
      if (record.state !== 'checked') mark(record, 'pending', 'awaiting-check');
      const route = location.href, generation = record.generation, capturedSource = source(node), capturedMode = corsMode(node);
      let capture;
      // A video the page cannot read has no reload to try: its address goes
      // to the extension the first time its pixels are refused.
      const byURL = typeof record.urlSource === 'string' && record.urlSource === source(node) && (video || corsMode(node) === null);
      if (byURL) capture = video ? { url: record.urlSource, at: node.currentTime } : { url: record.urlSource };
      else {
        try { capture = globalThis.HisnVisualCapture.capture(node, document, { adultOnly: !personApplies(node) }); }
        catch { capture = { state: 'unknown', reason: 'capture-failed' }; }
      }
      if ((!capture || capture.state) && record.corsOwned && failedReload(node) && fetchFallback(record)) continue;
      if (video && capture?.reason === 'inaccessible-pixels' && typeof source(node) === 'string'
          && /^https?:\/\//i.test(source(node)) && record.urlSource !== source(node)) {
        record.urlSource = source(node); record.signature = null;
        queuePass();
        continue;
      }
      record.signature = sample;
      if (!capture || capture.state) {
        const retry = capture?.reason === 'inaccessible-pixels' && retryImageMode(record);
        // Setting CORS on the actual IMG makes the browser reload it. Never
        // certify an opaque original using a separate request's pixels. Only
        // a later origin-clean capture of this very node reaches inference.
        unknown(record, retry ? 'awaiting-image-reload' : capture?.reason || 'capture-failed');
        queuePass();
        continue;
      }
      inflight++;
      // Let the next picture start while this one waits for its verdict.
      if (inflight < MAX_INFLIGHT) queuePass();
      freshStreak = firstCheck ? Math.min(4, freshStreak + 1) : 0;
      let id;
      let timeout;
      const current = () => !stopped && node.isConnected && generation === record.generation
        && location.href === route && source(node) === capturedSource && corsMode(node) === capturedMode && applies(node);
      try {
        id = requestId();
        record.request = id;
        const result = await Promise.race([
          api.runtime.sendMessage({ type: 'inspectVisualMedia', id, mediaKind:video?'video':'image', ...capture }),
          new Promise(resolve => { timeout = setTimeout(() => {
            api.runtime.sendMessage({ type: 'cancelVisualMedia', id }).catch(() => {});
            resolve({ state: 'unknown', reason: 'timeout' });
          }, 20000); }),
        ]);
        if (!current()) continue;
        // Normal playback may advance during inference. Seek/source/route
        // generations invalidate results; elapsed playback alone must not
        // discard every slower first inference.
        const adultPositive = prefs.inspectVisual && result?.adult?.block === true;
        const verified = result?.state === 'ready'
          && (!prefs.inspectVisual || typeof result.adult?.block === 'boolean')
          && (adultPositive || !personApplies(node) || typeof result.persons?.blur === 'boolean');
        if (!verified) {
          unknown(record, result?.reason || 'unverified-result');
          continue;
        }
        record.retryAt = 0; record.failures = 0;
        const key = captureKey(result), identity = record.effectIdentity;
        // An occasional later false negative must not remove a positive face
        // mask from identical still-image pixels. This is not a URL latch:
        // changed pixels, policy, route, source or mask geometry require an
        // independent verdict. Unknown results never reach this branch.
        if (!adultPositive && personApplies(node) && result.persons?.blur === false
            && node.tagName === 'IMG' && prefs.personRegion === 'faces' && key && identity?.key === key
            && identity.source === capturedSource && identity.policyRevision === policyRevision
            && identity.route === route && record.effect?.valid?.() === true) {
          mark(record, 'checked');
          continue;
        }
        restore(record);
        if (prefs.inspectVisual) globalThis.HisnPageEvidence?.record(node, result.adult?.block === true);
        if (prefs.inspectVisual && result.adult?.block === true) {
          record.hidden = true;
          record.blockKind = 'adult';
          record.blockedSource = capturedSource;
          node.style.setProperty('visibility', 'hidden', 'important');
          mark(record, 'adult-hidden');
          if (video) node.pause();
        } else if (personApplies(node) && result.persons?.blur === true) {
          const effect=globalThis.HisnVisualEffects?.apply(node,result.persons.regions,prefs);
          if (effect) {
            record.effect=effect;
            if (node.tagName === 'IMG' && prefs.personRegion === 'faces' && key) {
              record.effectIdentity = { key, source: capturedSource, policyRevision, route };
            }
            mark(record, 'checked');
            continue;
          }
          record.hidden = true;
          record.blockKind = 'person';
          record.blockedPreference = prefs.personBlur;
          record.blockedPresentation = presentation();
          record.blockedSource = capturedSource;
          node.style.setProperty('visibility', 'hidden', 'important');
          mark(record, 'person-hidden');
          if (video) node.pause();
        } else mark(record, 'checked');
      } catch { if (current()) unknown(record, 'inspection-failed'); }
      finally {
        clearTimeout(timeout);
        if (capture && typeof capture === 'object') capture.rgba = null;
        record.request = null;
        suspend(record);
        if (record.state === 'pending') record.signature = null;
        inflight--;
        queuePass();
      }
      break; // one model request per tick, not a page-sized frame flood
    }
  }
  function update(next) {
    if (stopped) return;
    // Missing/error replies are not confirmation that protection is disabled.
    if (typeof next?.inspectVisual !== 'boolean' || !['off','all','female','male'].includes(next?.personBlur)) return;
    preferencesReady = true;
    // Only a reply that carries the field may change availability: a local
    // storage change republishes the saved preferences without it.
    const availabilityChanged = typeof next?.available === 'boolean'
      && (next.available === false) !== engineUnavailable;
    if (typeof next?.available === 'boolean') engineUnavailable = next.available === false;
    const normalized = { inspectVisual: next?.inspectVisual === true,
      personBlur: ['all', 'female', 'male'].includes(next?.personBlur) ? next.personBlur : 'off',
      personRegion:['full','faces'].includes(next?.personRegion)?next.personRegion:'full',
      personEffect:['solid','blur'].includes(next?.personEffect)?next.personEffect:'solid',
      personMedia:['images','videos'].includes(next?.personMedia)?next.personMedia:'both'};
    const preferencesChanged = JSON.stringify(normalized) !== JSON.stringify(prefs);
    if (preferencesChanged) { prefs = normalized; policyRevision++; }
    applyGate();
    // An engine that can never answer has no pending verdict to wait for.
    if (availabilityChanged && engineUnavailable) { releaseAll(); return; }
    if (availabilityChanged || preferencesChanged) discover();
  }
  async function refreshPreferences() {
    if (stopped || preferencesReady || preferenceRequest) return;
    preferenceRequest = true;
    let timeout;
    try {
      const reply = await Promise.race([api.runtime.sendMessage({type:'getVisualSettings'}),
        new Promise(resolve => {timeout = setTimeout(() => resolve(undefined),3000);})]);
      update(reply);
    } catch { /* Keep the startup gate, then retry without starting models. */ }
    finally {clearTimeout(timeout);preferenceRequest = false;}
  }
  void refreshPreferences();
  api.storage?.onChanged?.addListener((changes, area) => {
    if (area === 'local' && changes.state?.newValue) update(changes.state.newValue);
  });
  const timer = setInterval(() => {void refreshPreferences();void pass();}, 1000);
  const observer = new MutationObserver(mutations => {
    for (const mutation of mutations ?? []) {
      for (const removed of mutation.removedNodes ?? []) {
        const nodes = ['IMG','VIDEO'].includes(removed.tagName) ? [removed] : [];
        nodes.push(...(removed.querySelectorAll?.('img,video') ?? []));
        for (const node of nodes) {
          const record = retained.get(node);
          if (!record || node.isConnected) continue;
          detach(record);
          // A face-effect SVG lives outside the media node. Dispose it when
          // the node leaves the document; a reinserted image is checked again.
        }
      }
      if (mutation.type === 'attributes' && !['style','class'].includes(mutation.attributeName)) {
        const record = retained.get(mutation.target);
        if (record) {
          if (mutation.attributeName === 'crossorigin') {
            // Own writes already recorded their mode synchronously. A later
            // page-authored change relinquishes ownership before invalidation.
            const mode = corsMode(record.node);
            if (!(record.corsMutationPending && mode === 'anonymous')) record.corsOwned = false;
            record.corsMutationPending = false;
            record.corsMode = mode;
          }
          invalidate(record);
        }
        if (mutation.target.tagName === 'SOURCE') for (const image of mutation.target.parentElement?.querySelectorAll?.('img') ?? []) {
          const candidate = retained.get(image);
          if (candidate) invalidate(candidate);
        }
      }
    }
    discover();
  });
  function observe() {
    if (stopped || !document.documentElement) return;
    if (preferencesReady) applyGate();
    observer.observe(document.documentElement, { childList: true, subtree: true, attributes:true, attributeFilter:['src','srcset','sizes','poster','crossorigin','style','class'] });
  }
  observe();
  for (const event of ['load', 'loadeddata', 'loadedmetadata', 'resize', 'seeking', 'emptied', 'playing']) {
    document.addEventListener(event, event => {
      // Active nodes already have their own listeners; capturing the same
      // event twice would cancel the new request immediately after a load.
      if (!media.has(event.target)) onMediaEvent(event);
    }, true);
  }
  // Playback reaches the next sample time between the one-second passes.
  document.addEventListener('timeupdate', event => {
    const record = retained.get(event.target);
    if (record && !stopped && record.state === 'checked' && record.signature !== signature(event.target)) queuePass();
  }, true);
  // An image whose anonymous reload was refused fires error, not load.
  document.addEventListener('error', event => {
    const record = retained.get(event.target);
    if (record && !stopped) fetchFallback(record);
  }, true);
  document.addEventListener('DOMContentLoaded', observe, { once: true });
  document.addEventListener('visibilitychange', () => {
    if (document.hidden) for (const record of media.values()) cancel(record);
    else queuePass();
  });
  addEventListener('pagehide', () => { for (const record of media.values()) cancel(record); });
  addEventListener('resize', () => { discover(); queuePass(); });
  addEventListener('scroll', () => {
    if (stopped || viewportTimer !== undefined) return;
    viewportTimer = setTimeout(() => { viewportTimer = undefined; queuePass(); }, 50);
  }, { capture: true, passive: true });
  globalThis.__hisnVisualScanner = { stop() {
    if (stopped) return;
    stopped = true;
    prefs = { inspectVisual: false, personBlur: 'off' };
    document.documentElement?.setAttribute?.('data-hisn-visual-gate', 'off');
    clearInterval(timer); observer.disconnect();
    clearTimeout(pumpTimer); pumpTimer = undefined;
    clearTimeout(viewportTimer); viewportTimer = undefined;
    for (const record of media.values()) release(record);
    for (const node of document.querySelectorAll('img,video')) {
      const record = retained.get(node);
      if (record) release(record);
    }
    media.clear();
  } };
})();

// Background pictures.
//
// The scanner above checks <img> and <video>. A picture set as a CSS
// background was never looked at, in this extension or in HaramBlur, and photo
// sites, cards and banners use them all the time. This finds large elements
// with a background picture near the screen, has the extension fetch the same
// address (visual/fetch-capture.js) and judge it like any picture, and takes
// the background away while it waits and for good when the verdict says so.
//
// Deliberately narrower than the image path: only http(s) addresses, only the
// first picture of a background, and only elements at least BACKGROUND_EDGE
// wide and high, because icons and sprites are not pictures the models can
// judge. No verdict keeps the background away, as everywhere else.
(() => {
  if (globalThis.__hisnBackgroundScanner) return;
  const api = globalThis.browser ?? globalThis.chrome;
  if (!api?.runtime?.sendMessage || typeof getComputedStyle !== 'function' || typeof MutationObserver !== 'function'
      || typeof document?.querySelectorAll !== 'function') return;
  const BACKGROUND_EDGE = 96, AHEAD_PX = 700, MAX_INFLIGHT = 2, PASS_BUDGET_MS = 8, MAX_RETRIES = 2, RETRY_MS = 3000;
  const now = () => (typeof performance?.now === 'function' ? performance.now() : Date.now());
  let prefs = null, stopped = false, inflight = 0, scanTimer, settingsTimer, sequence = 0, cursor = null;
  // address -> 'clean' | 'cover' | { tries, retryAt } while it has no verdict yet
  const verdicts = new Map();
  const queue = [];
  // element -> { url, value, priority }: the inline background it had before.
  const masked = new Map();
  const active = () => !!prefs && prefs.available !== false && (prefs.inspectVisual || prefs.personBlur !== 'off');

  function addressOf(element) {
    let image;
    try { image = getComputedStyle(element).backgroundImage; } catch { return null; }
    if (!image || image === 'none') return null;
    const match = /url\(\s*(["']?)(https?:\/\/[^"')\s]+)\1\s*\)/i.exec(image);
    return match && match[2].length <= 4096 ? match[2] : null;
  }
  function mask(element, url, state) {
    if (!masked.has(element)) {
      masked.set(element, { url, value: element.style.getPropertyValue('background-image'),
        priority: element.style.getPropertyPriority('background-image') });
      element.style.setProperty('background-image', 'none', 'important');
    }
    if (element.dataset) element.dataset.hisnBackground = state;
  }
  function unmask(element) {
    const record = masked.get(element);
    if (!record) return;
    masked.delete(element);
    if (element.style.getPropertyValue('background-image') === 'none') {
      if (record.value) element.style.setProperty('background-image', record.value, record.priority);
      else element.style.removeProperty('background-image');
    }
    if (element.dataset) delete element.dataset.hisnBackground;
  }
  function settle(url, verdict) {
    verdicts.set(url, verdict);
    for (const [element, record] of [...masked]) {
      if (record.url !== url) continue;
      if (verdict === 'clean') unmask(element);
      else if (element.dataset) element.dataset.hisnBackground = 'covered';
    }
  }
  async function judge(url) {
    inflight++;
    let result, timeout;
    try {
      const id = `b_${Date.now().toString(36)}_${++sequence}`;
      result = await Promise.race([
        api.runtime.sendMessage({ type: 'inspectVisualMedia', id, mediaKind: 'image', url }),
        new Promise(resolve => { timeout = setTimeout(() => {
          api.runtime.sendMessage({ type: 'cancelVisualMedia', id }).catch(() => {});
          resolve({ state: 'unknown', reason: 'timeout' });
        }, 20000); }),
      ]);
    } catch { result = null; }
    finally { clearTimeout(timeout); inflight--; }
    if (stopped) return;
    const adult = prefs?.inspectVisual && result?.adult?.block === true;
    const verified = result?.state === 'ready' && (!prefs?.inspectVisual || typeof result.adult?.block === 'boolean')
      && (adult || prefs?.personBlur === 'off' || typeof result.persons?.blur === 'boolean');
    if (verified && prefs?.inspectVisual) globalThis.HisnPageEvidence?.record(url, adult === true);
    if (verified) settle(url, adult || (prefs.personBlur !== 'off' && result.persons?.blur === true) ? 'cover' : 'clean');
    else if (result?.state === 'disabled') settle(url, 'clean');
    else {
      // No verdict: the background stays away, and the address is tried again a few times.
      const waiting = verdicts.get(url);
      const tries = (typeof waiting === 'object' && waiting ? waiting.tries : 0) + 1;
      verdicts.set(url, { tries, retryAt: Date.now() + RETRY_MS * tries });
      if (tries <= MAX_RETRIES) setTimeout(() => { if (!stopped && active()) { queue.push(url); pump(); } }, RETRY_MS * tries);
    }
    pump();
  }
  function pump() {
    while (!stopped && active() && inflight < MAX_INFLIGHT && queue.length) void judge(queue.shift());
  }
  function consider(element) {
    if (masked.has(element) || !(element.offsetWidth >= BACKGROUND_EDGE && element.offsetHeight >= BACKGROUND_EDGE)) return;
    const rect = element.getBoundingClientRect();
    if (rect.bottom < 0 || rect.top > innerHeight + AHEAD_PX || rect.right < 0 || rect.left > innerWidth) return;
    const url = addressOf(element);
    if (!url) return;
    const verdict = verdicts.get(url);
    if (verdict === 'clean') return;
    if (verdict === 'cover') { mask(element, url, 'covered'); return; }
    mask(element, url, 'pending');
    if (verdict === undefined) { verdicts.set(url, { tries: 0, retryAt: 0 }); queue.push(url); }
  }
  // One pass looks at as many elements as fit in a few milliseconds and picks
  // up where it stopped, so a page with ten thousand nodes never stalls.
  function scan() {
    scanTimer = undefined;
    if (stopped || !active() || document.hidden) return;
    const all = cursor?.all ?? document.querySelectorAll('body *');
    let index = cursor?.index ?? 0;
    const started = now();
    for (; index < all.length; index++) {
      const element = all[index];
      if (element.isConnected === false || element.tagName === 'IMG' || element.tagName === 'VIDEO') continue;
      try { consider(element); } catch { /* A node that changed under us is seen on the next pass. */ }
      if ((index & 31) === 31 && now() - started > PASS_BUDGET_MS) { index++; break; }
    }
    cursor = index < all.length ? { all, index } : null;
    pump();
    if (cursor) schedule(16);
  }
  function schedule(delay = 300) {
    if (stopped || scanTimer !== undefined) return;
    scanTimer = setTimeout(scan, delay);
  }
  function restoreAll() {
    queue.length = 0; verdicts.clear(); cursor = null;
    for (const element of [...masked.keys()]) unmask(element);
  }
  function update(next) {
    if (typeof next?.inspectVisual !== 'boolean') return;
    const available = typeof next.available === 'boolean' ? next.available : prefs?.available;
    const changed = !prefs || prefs.inspectVisual !== next.inspectVisual || prefs.personBlur !== (next.personBlur ?? 'off');
    prefs = { inspectVisual: next.inspectVisual, personBlur: ['all', 'female', 'male'].includes(next.personBlur) ? next.personBlur : 'off', available };
    // A verdict belongs to the settings it was made under.
    if (changed) restoreAll();
    if (active()) schedule(0);
  }
  async function askSettings() {
    if (stopped || prefs) return;
    try { update(await api.runtime.sendMessage({ type: 'getVisualSettings' })); } catch { /* asked again below */ }
    if (!prefs && !stopped) settingsTimer = setTimeout(askSettings, 3000);
  }
  api.storage?.onChanged?.addListener((changes, area) => {
    if (area === 'local' && changes.state?.newValue) update(changes.state.newValue);
  });
  const observer = new MutationObserver(() => { cursor = null; schedule(); });
  const observe = () => { if (document.documentElement) observer.observe(document.documentElement, { childList: true, subtree: true, attributes: true, attributeFilter: ['style', 'class'] }); };
  observe();
  if (typeof addEventListener === 'function') {
    addEventListener('scroll', () => schedule(150), { capture: true, passive: true });
    addEventListener('resize', () => schedule(150));
    addEventListener('load', () => schedule(0));
  }
  document.addEventListener?.('visibilitychange', () => { if (!document.hidden) schedule(0); });
  void askSettings();
  globalThis.__hisnBackgroundScanner = { scan, update, stop() {
    stopped = true; clearTimeout(scanTimer); clearTimeout(settingsTimer); observer.disconnect(); restoreAll();
  } };
})();
