// A small ADB client for the "make it stay" page: enough of the protocol to run a handful of
// shell commands on a phone plugged into this computer, over WebUSB. No library, no server:
// the page talks to the phone through the cable and to nothing else.
//
// The transport is separate from the protocol so the protocol can be tested without a cable.
// A transport has send(Uint8Array) and receive() -> Promise<Uint8Array> (any chunking), and close().

const CNXN = 0x4e584e43;
const AUTH = 0x48545541;
const OPEN = 0x4e45504f;
const OKAY = 0x59414b4f;
const CLSE = 0x45534c43;
const WRTE = 0x45545257;

const VERSION = 0x01000001;
const MAX_PAYLOAD = 256 * 1024;
const AUTH_TOKEN = 1;
const AUTH_PUBLIC_KEY = 3;

const encoder = new TextEncoder();
const decoder = new TextDecoder();

export class AdbError extends Error {
  constructor(code, message) {
    super(message || code);
    this.code = code;
  }
}

/** One ADB message: a 24-byte little-endian header and its payload. */
export function packet(command, arg0, arg1, payload = new Uint8Array(0)) {
  const data = typeof payload === 'string' ? encoder.encode(payload) : payload;
  const out = new Uint8Array(24 + data.length);
  const view = new DataView(out.buffer);
  let sum = 0;
  for (const byte of data) sum = (sum + byte) >>> 0;
  view.setUint32(0, command, true);
  view.setUint32(4, arg0 >>> 0, true);
  view.setUint32(8, arg1 >>> 0, true);
  view.setUint32(12, data.length, true);
  view.setUint32(16, sum, true);
  view.setUint32(20, (command ^ 0xffffffff) >>> 0, true);
  out.set(data, 24);
  return out;
}

/** Reads the header fields; throws when the magic does not match the command. */
export function header(bytes) {
  const view = new DataView(bytes.buffer, bytes.byteOffset, 24);
  const command = view.getUint32(0, true);
  if (((command ^ 0xffffffff) >>> 0) !== view.getUint32(20, true)) throw new AdbError('protocol', 'bad packet magic');
  return { command, arg0: view.getUint32(4, true), arg1: view.getUint32(8, true), length: view.getUint32(12, true) };
}

function base64(bytes) {
  let text = '';
  for (const byte of bytes) text += String.fromCharCode(byte);
  return btoa(text);
}

function fromBase64Url(text) {
  const padded = text.replace(/-/g, '+').replace(/_/g, '/').padEnd(Math.ceil(text.length / 4) * 4, '=');
  return Uint8Array.from(atob(padded), (c) => c.charCodeAt(0));
}

function bigFromBytes(bytes) {
  let value = 0n;
  for (const byte of bytes) value = (value << 8n) | BigInt(byte);
  return value;
}

/**
 * Android's own public-key form (the "mincrypt" RSAPublicKey struct), base64, as adbd expects
 * it after an AUTH token: word count, -1/n mod 2^32, n, R^2 mod n, exponent; little-endian words.
 */
export function androidPublicKey(modulus, exponent = 65537) {
  const n = typeof modulus === 'bigint' ? modulus : bigFromBytes(modulus);
  const words = 64;
  const out = new Uint8Array(4 + 4 + words * 4 + words * 4 + 4);
  const view = new DataView(out.buffer);
  const r32 = 1n << 32n;
  // n0inv = -(n^-1) mod 2^32, by Newton's iteration on the low word (n is odd).
  const low = n % r32;
  let inverse = 1n;
  for (let i = 0; i < 6; i += 1) inverse = (inverse * (2n - low * inverse)) % r32;
  inverse = ((inverse % r32) + r32) % r32;
  const n0inv = (r32 - inverse) % r32;
  const rr = (1n << BigInt(words * 32 * 2)) % n;
  view.setUint32(0, words, true);
  view.setUint32(4, Number(n0inv), true);
  let rest = n;
  for (let i = 0; i < words; i += 1) { view.setUint32(8 + i * 4, Number(rest % r32), true); rest >>= 32n; }
  rest = rr;
  for (let i = 0; i < words; i += 1) { view.setUint32(8 + words * 4 + i * 4, Number(rest % r32), true); rest >>= 32n; }
  view.setUint32(8 + words * 8, exponent, true);
  return base64(out);
}

/** A fresh key for this visit. It is never stored: the phone asks "Allow?" each time, by design. */
export async function freshPublicKey(label = 'stay') {
  const pair = await crypto.subtle.generateKey(
    { name: 'RSASSA-PKCS1-v1_5', modulusLength: 2048, publicExponent: new Uint8Array([1, 0, 1]), hash: 'SHA-1' },
    true, ['sign', 'verify']);
  const jwk = await crypto.subtle.exportKey('jwk', pair.publicKey);
  return `${androidPublicKey(fromBase64Url(jwk.n))} ${label}\0`;
}

/** The protocol over any transport. One command runs at a time. */
export class AdbClient {
  constructor(transport) {
    this.transport = transport;
    this.pending = new Uint8Array(0);
    this.nextLocal = 1;
    this.banner = '';
    this.queue = Promise.resolve();
  }

  async read(count) {
    while (this.pending.length < count) {
      const chunk = await this.transport.receive();
      if (!chunk) throw new AdbError('closed', 'the phone was unplugged');
      if (chunk.length === 0) continue;
      const joined = new Uint8Array(this.pending.length + chunk.length);
      joined.set(this.pending);
      joined.set(chunk, this.pending.length);
      this.pending = joined;
    }
    const out = this.pending.slice(0, count);
    this.pending = this.pending.slice(count);
    return out;
  }

  async message() {
    const head = header(await this.read(24));
    if (head.length > MAX_PAYLOAD * 4) throw new AdbError('protocol', 'payload too large');
    head.payload = head.length ? await this.read(head.length) : new Uint8Array(0);
    return head;
  }

  /**
   * Says hello and, when the phone asks who this is, offers a public key. The phone then shows
   * "Allow USB debugging?"; onPrompt runs so the page can say "tap Allow on your phone".
   */
  async connect(publicKey, onPrompt = () => {}) {
    await this.transport.send(packet(CNXN, VERSION, MAX_PAYLOAD, 'host::\0'));
    let offered = false;
    for (;;) {
      const message = await this.message();
      if (message.command === CNXN) {
        this.banner = decoder.decode(message.payload).replace(/\0+$/, '');
        return this.banner;
      }
      if (message.command === AUTH && message.arg0 === AUTH_TOKEN) {
        if (offered) continue;
        offered = true;
        await this.transport.send(packet(AUTH, AUTH_PUBLIC_KEY, 0, publicKey));
        onPrompt();
      }
    }
  }

  /** Runs one shell command and returns what it printed, stdout and stderr together. */
  shell(command, timeoutMs = 20000) {
    const run = this.queue.then(() => this.shellNow(command, timeoutMs));
    this.queue = run.catch(() => {});
    return run;
  }

  async shellNow(command, timeoutMs) {
    const local = this.nextLocal;
    this.nextLocal += 1;
    let remote = 0;
    const parts = [];
    let timer;
    const expired = new Promise((_, reject) => {
      timer = setTimeout(() => reject(new AdbError('timeout', 'the phone did not answer in time')), timeoutMs);
    });
    const exchange = (async () => {
      await this.transport.send(packet(OPEN, local, 0, `shell:${command} 2>&1\0`));
      for (;;) {
        const message = await this.message();
        if (message.arg1 !== local && message.command !== CLSE) continue;
        if (message.command === OKAY) {
          remote = message.arg0;
        } else if (message.command === WRTE) {
          remote = message.arg0;
          parts.push(message.payload);
          await this.transport.send(packet(OKAY, local, remote));
        } else if (message.command === CLSE) {
          if (message.arg1 !== local && message.arg1 !== 0) continue;
          if (remote || message.arg0) await this.transport.send(packet(CLSE, local, remote || message.arg0));
          if (!remote && parts.length === 0) throw new AdbError('refused', 'the phone refused the command');
          break;
        }
      }
      let total = 0;
      for (const part of parts) total += part.length;
      const all = new Uint8Array(total);
      let at = 0;
      for (const part of parts) { all.set(part, at); at += part.length; }
      return decoder.decode(all);
    })();
    try {
      return await Promise.race([exchange, expired]);
    } finally {
      clearTimeout(timer);
    }
  }

  async close() {
    try { await this.transport.close(); } catch { /* already gone */ }
  }
}

/** True when this browser can talk to a phone over a cable at all (Chrome, Edge, Opera, Brave). */
export function usbSupported() {
  return typeof navigator !== 'undefined' && 'usb' in navigator;
}

const ADB_INTERFACE = { classCode: 0xff, subclassCode: 0x42, protocolCode: 0x01 };

/** Asks the browser to show its "choose a device" box, limited to phones with USB debugging on. */
export async function requestPhone() {
  return navigator.usb.requestDevice({ filters: [ADB_INTERFACE] });
}

/** WebUSB transport: claims the phone's ADB interface and moves bytes over its two bulk endpoints. */
export async function usbTransport(device) {
  await device.open();
  let found = null;
  for (const configuration of device.configurations) {
    for (const usbInterface of configuration.interfaces) {
      for (const alternate of usbInterface.alternates) {
        if (alternate.interfaceClass === ADB_INTERFACE.classCode && alternate.interfaceSubclass === ADB_INTERFACE.subclassCode
            && alternate.interfaceProtocol === ADB_INTERFACE.protocolCode) {
          found = found || { configuration, usbInterface, alternate };
        }
      }
    }
  }
  if (!found) throw new AdbError('no-adb', 'USB debugging is not on');
  if (!device.configuration || device.configuration.configurationValue !== found.configuration.configurationValue) {
    await device.selectConfiguration(found.configuration.configurationValue);
  }
  try {
    await device.claimInterface(found.usbInterface.interfaceNumber);
  } catch (busy) {
    // Another program on this computer (Android Studio, an adb server) already holds the phone.
    throw new AdbError('busy', String(busy && busy.message));
  }
  if (found.alternate.alternateSetting !== 0) {
    await device.selectAlternateInterface(found.usbInterface.interfaceNumber, found.alternate.alternateSetting);
  }
  const input = found.alternate.endpoints.find((e) => e.direction === 'in' && e.type === 'bulk');
  const output = found.alternate.endpoints.find((e) => e.direction === 'out' && e.type === 'bulk');
  if (!input || !output) throw new AdbError('no-adb', 'no ADB endpoints');
  return {
    async send(bytes) {
      // ADB over USB sends the header and the payload as separate transfers.
      await device.transferOut(output.endpointNumber, bytes.slice(0, 24));
      if (bytes.length > 24) await device.transferOut(output.endpointNumber, bytes.slice(24));
    },
    async receive() {
      const result = await device.transferIn(input.endpointNumber, 16384);
      if (result.status === 'stall') { await device.clearHalt('in', input.endpointNumber); return new Uint8Array(0); }
      if (!result.data) return new Uint8Array(0);
      return new Uint8Array(result.data.buffer, result.data.byteOffset, result.data.byteLength);
    },
    async close() {
      try { await device.releaseInterface(found.usbInterface.interfaceNumber); } catch { /* unplugged */ }
      try { await device.close(); } catch { /* unplugged */ }
    },
  };
}

// What the phone's answers mean. These mirror android/core/.../StaySetup.java, which is the
// tested source of truth for the app's own on-phone setup.

/** Accounts of user 0 from `dumpsys account`, or null when the text is not an account dump. */
export function accounts(dump) {
  if (!dump || !dump.includes('Accounts:')) return null;
  let section = dump;
  const headers = [...dump.matchAll(/^\s*User UserInfo\{(\d+):/gm)];
  const first = headers.findIndex((m) => m[1] === '0');
  if (first >= 0) section = dump.slice(headers[first].index, first + 1 < headers.length ? headers[first + 1].index : dump.length);
  const found = [];
  for (const match of section.matchAll(/Account \{name=([^,}]+), type=([^}]+)\}/g)) {
    const account = { name: match[1].trim(), type: match[2].trim() };
    if (!found.some((a) => a.name === account.name && a.type === account.type)) found.push(account);
  }
  return found;
}

/** User ids other than 0 from `pm list users`, or null when none could be read. */
export function extraUsers(listing) {
  if (!listing) return null;
  const ids = [...listing.matchAll(/UserInfo\{(\d+):([^:}]*):/g)].map((m) => Number(m[1]));
  if (ids.length === 0) return null;
  return [...new Set(ids.filter((id) => id !== 0))];
}

/** A name people recognise for an account type, or the type itself. */
export function familiarName(type) {
  const t = String(type || '').toLowerCase();
  if (t === 'com.google' || t.startsWith('com.google.')) return 'Google';
  if (t.includes('whatsapp')) return t.includes('w4b') ? 'WhatsApp Business' : 'WhatsApp';
  if (t === 'com.osp.app.signin' || t.startsWith('com.samsung')) return 'Samsung account';
  if (t.includes('xiaomi')) return 'Xiaomi account';
  if (t.includes('huawei') || t.includes('hwid')) return 'Huawei ID';
  if (t.includes('telegram')) return 'Telegram';
  if (t.includes('facebook.messenger') || t.includes('facebook.orca')) return 'Messenger';
  if (t.includes('facebook')) return 'Facebook';
  if (t.includes('instagram')) return 'Instagram';
  if (t.includes('twitter')) return 'X';
  if (t.includes('tiktok') || t.includes('musically')) return 'TikTok';
  if (t.includes('snapchat')) return 'Snapchat';
  if (t.includes('microsoft') || t.includes('office.outlook')) return 'Microsoft';
  if (t.includes('viber')) return 'Viber';
  if (t.includes('signal')) return 'Signal';
  if (t.includes('oppo') || t.includes('heytap') || t.includes('oplus')) return 'OPPO account';
  if (t.includes('vivo') || t.includes('bbk')) return 'vivo account';
  return String(type || '');
}

/** An address shortened for a screen someone may be watching: "ali.h@gmail.com" reads "al…@gmail.com". */
export function shortName(name, service) {
  const trimmed = String(name || '').trim();
  if (service && trimmed.toLowerCase() === String(service).toLowerCase()) return '';
  const at = trimmed.indexOf('@');
  if (at > 0) {
    const local = trimmed.slice(0, at);
    return (local.length <= 2 ? local : `${local.slice(0, 2)}…`) + trimmed.slice(at);
  }
  if (trimmed.length > 4 && /^\+?[0-9 ()-]+$/.test(trimmed)) return `…${trimmed.slice(-3)}`;
  return trimmed;
}

/** What Android answered to `dpm set-device-owner`. */
export function handover(output, adminComponent) {
  if (output == null) return 'failed';
  const text = String(output).toLowerCase();
  const ours = String(adminComponent || '').toLowerCase().split('/')[0];
  if (text.includes('success') && text.includes('device owner')) return 'done';
  if (text.includes('already some accounts')) return 'accounts';
  if (text.includes('already several users') || text.includes('already some users')) return 'users';
  if (text.includes('already set') || text.includes('already has a device owner') || text.includes('already owned')) {
    return ours && text.includes(ours) ? 'already' : 'other-owner';
  }
  if (text.includes('manage_device_admins') || (text.includes('neither user') && text.includes('securityexception'))) return 'maker-switch';
  return 'failed';
}

/** The one line of an error worth showing, without a stack trace. */
export function lastLine(output) {
  const lines = String(output || '').split('\n').map((l) => l.trim()).filter((l) => l && !l.startsWith('at '));
  for (let i = lines.length - 1; i >= 0; i -= 1) {
    if (lines[i].includes('Exception') || lines[i].startsWith('Error')) {
      const colon = lines[i].indexOf(': ');
      return colon >= 0 ? lines[i].slice(colon + 2).trim() : lines[i];
    }
  }
  return lines.length ? lines[lines.length - 1] : '';
}

/** The device owner's package from `dpm list-owners`, '' for none, null when unreadable. */
export function owner(listing) {
  if (!listing) return null;
  if (/no owners/i.test(listing)) return '';
  const match = listing.match(/admin=([^/\s,]+)\/[^,\s]*,\s*DeviceOwner/i);
  if (match) return match[1];
  return /owner/i.test(listing) ? '' : null;
}

/** The apps this page can hand the key to, in the order it looks for them. */
export const APPS = [
  { id: 'app.hisn.android.general', name: 'Unrot', nameAr: 'Unrot' },
  { id: 'app.hisn.android', name: 'Hisn', nameAr: 'حصن' },
];
export const ADMIN_CLASS = 'app.hisn.android.CommitmentAdminReceiver';

/** Which of the apps is installed, from `pm list packages app.hisn.android`. */
export function installedApp(listing) {
  const names = new Set(String(listing || '').split('\n').map((l) => l.trim().replace(/^package:/, '')));
  return APPS.find((app) => names.has(app.id)) || null;
}
