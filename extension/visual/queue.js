// One inference at a time. With `inferMany`, the pictures that are already
// waiting when it starts go to the model together (up to `batch`): on a
// graphics backend one call for several pictures costs little more than a
// call for one. Waiting work and cancelled bytes are released immediately.
// No browsing URLs or model results are persisted.
export class LocalInferenceQueue {
  constructor(infer, { limit = 12, maxAgeMs = 12000, now = () => Date.now(), inferMany = null, batch = 1, gatherMs = 0 } = {}) {
    this.infer = infer;
    this.inferMany = typeof inferMany === 'function' && batch > 1 ? inferMany : null;
    this.batch = batch;
    // A short wait before a group starts, so pictures sent in the same moment
    // (they arrive as separate messages) are judged together.
    this.gatherMs = this.inferMany && gatherMs > 0 && typeof setTimeout === 'function' ? gatherMs : 0;
    this.gathering = false;
    this.limit = limit;
    this.maxAgeMs = maxAgeMs;
    this.now = now;
    this.pending = [];
    this.active = null;
  }

  submit(key, payload) {
    if (this.pending.length + (this.active?.length ?? 0) >= this.limit) {
      return Promise.resolve({ state: 'unknown', reason: 'queue-full' });
    }
    return new Promise(resolve => {
      this.pending.push({ key, payload, resolve, created: this.now(), cancelled: false });
      this.drain();
    });
  }

  cancel(key) {
    this.pending = this.pending.filter(job => {
      if (job.key !== key) return true;
      job.payload = null;
      job.resolve({ state: 'unknown', reason: 'cancelled' });
      return false;
    });
    for (const job of this.active ?? []) if (job.key === key) job.cancelled = true;
  }

  cancelPrefix(prefix) {
    for (const job of this.pending.slice()) if (job.key.startsWith(prefix)) this.cancel(job.key);
    for (const job of this.active ?? []) if (job.key.startsWith(prefix)) job.cancelled = true;
  }

  cancelAll() {
    for (const job of this.pending) {
      job.payload = null;
      job.resolve({ state: 'unknown', reason: 'cancelled' });
    }
    this.pending = [];
    for (const job of this.active ?? []) job.cancelled = true;
  }

  async drain() {
    if (this.active || this.gathering || !this.pending.length) return;
    if (this.gatherMs && this.pending.length < this.batch) {
      this.gathering = true;
      await new Promise(resolve => setTimeout(resolve, this.gatherMs));
      this.gathering = false;
      if (this.active) return;
    }
    const jobs = this.pending.splice(0, this.inferMany ? this.batch : 1);
    if (!jobs.length) return;
    this.active = jobs;
    const expired = { state: 'unknown', reason: 'expired' }, failed = { state: 'failed', reason: 'inference-failed' };
    const fresh = jobs.filter(job => this.now() - job.created <= this.maxAgeMs);
    let results = [];
    try {
      if (fresh.length > 1) {
        results = await this.inferMany(fresh.map(job => job.payload));
        if (!Array.isArray(results) || results.length !== fresh.length) results = fresh.map(() => failed);
      } else if (fresh.length) results = [await this.infer(fresh[0].payload)];
    } catch {
      results = fresh.map(() => failed);
    }
    for (const job of jobs) {
      const index = fresh.indexOf(job);
      job.resolve(job.cancelled ? { state: 'unknown', reason: 'cancelled' } : index < 0 ? expired : results[index]);
      job.payload = null;
    }
    this.active = null;
    this.drain();
  }
}
