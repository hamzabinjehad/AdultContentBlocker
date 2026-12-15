// Safari's GPU copy of the picture engine (visual/hybrid.js). Runs the same
// engine on the GPU backend only, so its slow first compile never holds up the
// page's WebAssembly copy. Answers each request by its id.
import { createVisualEngine } from './engine.bundle.js';

const engine = createVisualEngine({ baseURL: new URL('./', self.location.href).href, backend: 'webgl' });
self.onmessage = async ({ data }) => {
  const { id, op } = data ?? {};
  if (!Number.isSafeInteger(id)) return;
  try {
    let result;
    if (op === 'prepare') { await engine.prepare(data.preferences); result = engine.status(data.preferences); }
    else if (op === 'inspect') result = await engine.inspect(data.key, data.capture, data.preferences);
    else if (op === 'status') result = engine.status(data.preferences);
    else if (op === 'cancel') engine.cancel(data.key);
    else if (op === 'cancelPrefix') engine.cancelPrefix(data.prefix);
    else if (op === 'disable') engine.disable();
    self.postMessage({ id, result });
  } catch (error) {
    self.postMessage({ id, error: String(error?.message ?? error).slice(0, 200) });
  }
};
