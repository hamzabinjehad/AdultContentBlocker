// The "make it stay" page: plug in a phone, see what is in the way, hand the app the key.
// Everything here runs in this browser tab and talks to the phone over the cable only.
import {
  ADMIN_CLASS, AdbClient, AdbError, accounts, extraUsers, familiarName, freshPublicKey, handover,
  installedApp, lastLine, owner, requestPhone, shortName, usbSupported, usbTransport,
} from './stay-adb.js';

const COPY = {
  en: {
    brand: 'Make it stay',
    title: 'Make it stay',
    'title.app': 'Make {app} stay',
    lede: 'Plug your phone into this computer and press the button. The page checks the phone, tells you what is still in the way, and hands the app the key. Nothing is sent to us: the page talks to your phone over the cable only.',
    connect: 'Connect my phone',
    again: 'Try again',
    'c.phone': 'Phone connected', 'c.phone.sub': 'Plug it in with a cable',
    'c.app': 'App installed', 'c.app.sub': 'Unrot or Hisn, from our website',
    'c.accounts': 'Accounts signed out', 'c.accounts.sub': 'Android’s rule for handing over the key',
    'c.key': 'Hand over the key', 'c.key.sub': 'Starts by itself when the list is clear',
    'before.title': 'Before you start',
    'before.debug': 'Switch on USB debugging.',
    'before.debug.body': 'On the phone: Settings, About phone, tap “Build number” seven times. Then Settings, System, Developer options, “USB debugging”.',
    'before.pw': 'Know your passwords.',
    'before.pw.body': 'You sign out of your accounts for a few minutes and sign back in right after. Mail, photos and chats stay with each service.',
    'before.browser': 'Use Chrome or Edge on a computer.',
    'before.browser.body': 'Safari and Firefox cannot talk to a phone over a cable. If Android Studio or another phone tool is open, close it first.',
    'before.back': 'There is always a way back.',
    'before.back.body': 'Erasing the phone from recovery removes it. Nothing else does while a lock runs, and when the lock ends Android lets go by itself.',
    unsupported: 'This browser cannot talk to a phone over a cable. Open this page in Chrome or Edge on a computer.',
    choosing: 'Choose your phone in the box the browser shows.',
    allow: 'Look at your phone and tap “Allow” on “Allow USB debugging?”.',
    reading: 'Reading the phone…',
    android: 'Android {v}',
    'app.none': 'Not found. Install the app from our website first, then press the button again.',
    'app.found': '{app} is installed',
    'acc.left': '{n} still signed in. Remove them on the phone: Settings, Passwords and accounts.',
    'acc.one': '1 still signed in. Remove it on the phone: Settings, Passwords and accounts.',
    'acc.none': 'None signed in',
    'acc.users': 'A second user, work profile or Secure Folder is on this phone. Remove it first.',
    'acc.unread': 'Could not read the accounts. Unplug, plug in again and press the button.',
    'acc.in': 'Still in',
    waiting: 'Waiting. This list updates by itself as you sign out.',
    handing: 'Asking Android…',
    'key.done': 'Android holds the key',
    done: 'Done. Android now keeps {app} installed while a lock runs. Open {app}, start a lock, then sign back in to your accounts. USB debugging was switched off again.',
    'done.already': '{app} already holds the key on this phone. Nothing more to do here.',
    'fail.other-owner': 'Another app already manages this phone, so Android cannot give the key to {app}.',
    'fail.maker-switch': 'This phone needs one more switch: in Developer options turn on “USB debugging (Security settings)”, then try again.',
    'fail.users': 'Android still sees a second user or profile on the phone.',
    'fail.failed': 'Android refused: {detail}',
    'err.busy': 'Another program on this computer is using the phone. Close Android Studio or any phone tool, unplug, plug in again, and try again.',
    'err.no-adb': 'USB debugging is not on. Switch it on in Developer options, then try again.',
    'err.closed': 'The phone was unplugged. Plug it in and press the button again.',
    'err.timeout': 'The phone did not answer. Unlock it, check for an “Allow” question on its screen, and try again.',
    'err.none': 'No phone was chosen.',
    'err.other': 'Something went wrong: {detail}',
  },
  ar: {
    brand: 'اجعله يبقى',
    title: 'اجعله يبقى',
    'title.app': 'اجعل {app} يبقى',
    lede: 'صِل هاتفك بهذا الحاسوب واضغط الزر. الصفحة تفحص الهاتف، تخبرك بما بقي في الطريق، ثم تسلّم التطبيق المفتاح. لا شيء يُرسل إلينا: الصفحة تتحدث مع هاتفك عبر الكابل فقط.',
    connect: 'صِل هاتفي',
    again: 'حاول من جديد',
    'c.phone': 'الهاتف متصل', 'c.phone.sub': 'صِله بكابل',
    'c.app': 'التطبيق مثبّت', 'c.app.sub': 'Unrot أو حصن، من موقعنا',
    'c.accounts': 'الخروج من الحسابات', 'c.accounts.sub': 'شرط أندرويد لتسليم المفتاح',
    'c.key': 'تسليم المفتاح', 'c.key.sub': 'يبدأ وحده حين تفرغ القائمة',
    'before.title': 'قبل أن تبدأ',
    'before.debug': 'شغّل تصحيح أخطاء USB.',
    'before.debug.body': 'على الهاتف: الإعدادات، حول الهاتف، اضغط «رقم الإصدار» سبع مرات. ثم الإعدادات، النظام، خيارات المطوّرين، «تصحيح أخطاء USB».',
    'before.pw': 'تأكد من كلمات المرور.',
    'before.pw.body': 'تسجّل الخروج من حساباتك بضع دقائق وتعود بعدها مباشرة. البريد والصور والمحادثات تبقى عند كل خدمة.',
    'before.browser': 'استخدم Chrome أو Edge على حاسوب.',
    'before.browser.body': 'Safari و Firefox لا يستطيعان التحدث مع هاتف عبر كابل. إن كان Android Studio أو أي أداة هواتف مفتوحة فأغلقها أولًا.',
    'before.back': 'طريق العودة موجود دائمًا.',
    'before.back.body': 'مسح الهاتف من وضع الاسترداد يزيله. لا شيء غيره يزيله ما دام القفل يعمل، وحين ينتهي القفل يتركه أندرويد من تلقاء نفسه.',
    unsupported: 'هذا المتصفح لا يستطيع التحدث مع هاتف عبر كابل. افتح الصفحة في Chrome أو Edge على حاسوب.',
    choosing: 'اختر هاتفك من النافذة التي يعرضها المتصفح.',
    allow: 'انظر إلى هاتفك واضغط «سماح» على سؤال «السماح بتصحيح أخطاء USB؟».',
    reading: 'نقرأ الهاتف…',
    android: 'أندرويد {v}',
    'app.none': 'غير موجود. ثبّت التطبيق من موقعنا أولًا، ثم اضغط الزر من جديد.',
    'app.found': '{app} مثبّت',
    'acc.left': '{n} ما زالت مسجّلة. أزلها على الهاتف: الإعدادات، كلمات المرور والحسابات.',
    'acc.one': 'حساب 1 ما زال مسجّلًا. أزله على الهاتف: الإعدادات، كلمات المرور والحسابات.',
    'acc.none': 'لا حسابات مسجّلة',
    'acc.users': 'على هذا الهاتف مستخدم ثانٍ أو ملف عمل أو مجلد آمن. أزله أولًا.',
    'acc.unread': 'تعذّرت قراءة الحسابات. افصل الكابل، صِله من جديد واضغط الزر.',
    'acc.in': 'ما زال',
    waiting: 'ننتظر. القائمة تتحدّث وحدها كلما سجّلت الخروج.',
    handing: 'نسأل أندرويد…',
    'key.done': 'المفتاح عند أندرويد',
    done: 'تمّ. أندرويد يُبقي {app} مثبّتًا ما دام القفل يعمل. افتح {app}، ابدأ قفلًا، ثم عد وسجّل الدخول إلى حساباتك. أُوقف تصحيح أخطاء USB من جديد.',
    'done.already': '{app} يحمل المفتاح على هذا الهاتف من قبل. لا شيء آخر تفعله هنا.',
    'fail.other-owner': 'تطبيق آخر يدير هذا الهاتف، فلا يستطيع أندرويد تسليم المفتاح إلى {app}.',
    'fail.maker-switch': 'هذا الهاتف يحتاج مفتاحًا إضافيًا: في خيارات المطوّرين شغّل «تصحيح أخطاء USB (إعدادات الأمان)» ثم حاول من جديد.',
    'fail.users': 'أندرويد ما زال يرى مستخدمًا ثانيًا أو ملفًا على الهاتف.',
    'fail.failed': 'أندرويد رفض: {detail}',
    'err.busy': 'برنامج آخر على هذا الحاسوب يستخدم الهاتف. أغلق Android Studio أو أي أداة هواتف، افصل الكابل، صِله من جديد وحاول.',
    'err.no-adb': 'تصحيح أخطاء USB متوقف. شغّله من خيارات المطوّرين ثم حاول من جديد.',
    'err.closed': 'فُصل الهاتف. صِله واضغط الزر من جديد.',
    'err.timeout': 'الهاتف لم يُجب. افتح قفله، وابحث عن سؤال «سماح» على شاشته، ثم حاول من جديد.',
    'err.none': 'لم تختر هاتفًا.',
    'err.other': 'حدث خطأ: {detail}',
  },
};

let lang = 'en';
let appName = null;
// Lines set while the flow runs are remembered as keys, so a language switch redraws them.
const live = new Map();

const $ = (id) => document.getElementById(id);
const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

function t(key, values = {}) {
  let text = COPY[lang][key] ?? COPY.en[key] ?? key;
  const all = { app: appName ? (lang === 'ar' ? appName.nameAr : appName.name) : '', ...values };
  for (const [name, value] of Object.entries(all)) text = text.replaceAll(`{${name}}`, String(value));
  return text;
}

function say(id, key, values) {
  live.set(id, key ? [key, values] : null);
  const el = $(id);
  if (!el) return;
  if (id === 'warn') el.hidden = !key;
  el.textContent = key ? t(key, values) : '';
}

function state(id, value) { $(id).dataset.state = value; }

function redraw() {
  document.documentElement.lang = lang;
  document.documentElement.dir = lang === 'ar' ? 'rtl' : 'ltr';
  $('lang').textContent = lang === 'ar' ? 'English' : 'العربية';
  for (const el of document.querySelectorAll('[data-t]')) {
    if (!live.get(el.id)) el.textContent = t(el.dataset.t);
  }
  for (const [id, entry] of live) if (entry && $(id)) $(id).textContent = t(entry[0], entry[1]);
  if (appName) $('title').textContent = t('title.app');
  document.title = $('title').textContent;
  drawAccounts();
}

let shownAccounts = [];
function drawAccounts() {
  const list = $('accounts');
  list.replaceChildren();
  list.hidden = shownAccounts.length === 0;
  for (const account of shownAccounts) {
    const service = familiarName(account.type);
    const detail = shortName(account.name, service);
    const row = document.createElement('li');
    const name = document.createElement('span');
    name.textContent = detail ? `${service} · ${detail}` : service;
    const mark = document.createElement('em');
    mark.textContent = t('acc.in');
    row.append(name, mark);
    list.append(row);
  }
}

function reset() {
  for (const id of ['c-phone', 'c-app', 'c-accounts', 'c-key']) state(id, 'wait');
  for (const id of ['c-phone-sub', 'c-app-sub', 'c-accounts-sub', 'c-key-sub', 'note', 'warn']) say(id, null);
  shownAccounts = [];
  appName = null;
  redraw();
}

function fail(error) {
  const code = error instanceof AdbError ? error.code : (error && error.name === 'NotFoundError' ? 'none' : 'other');
  const key = COPY.en[`err.${code}`] ? `err.${code}` : 'err.other';
  say('note', null);
  say('warn', key, { detail: String((error && error.message) || error) });
  const button = $('connect');
  button.disabled = false;
  button.hidden = false;
  live.set('connect', ['again']);
  button.textContent = t('again');
}

/**
 * The whole flow over an open transport. Exported so it can be driven without a cable.
 * Returns 'done', 'already' or 'stopped'.
 */
export async function run(transport, { pollMs = 1000 } = {}) {
  const client = new AdbClient(transport);
  try {
    state('c-phone', 'now');
    const key = await freshPublicKey('stay@browser');
    await client.connect(key, () => say('note', 'allow'));
    say('note', 'reading');
    const version = (await client.shell('getprop ro.build.version.release')).trim();
    state('c-phone', 'done');
    say('c-phone-sub', 'android', { v: version || '?' });

    state('c-app', 'now');
    appName = installedApp(await client.shell('pm list packages app.hisn.android'));
    if (!appName) {
      state('c-app', 'stop');
      say('c-app-sub', 'app.none');
      say('note', null);
      return 'stopped';
    }
    state('c-app', 'done');
    say('c-app-sub', 'app.found');
    redraw();

    const admin = `${appName.id}/${ADMIN_CLASS}`;
    const current = owner(await client.shell('dpm list-owners'));
    if (current === appName.id) {
      state('c-accounts', 'done'); state('c-key', 'done');
      say('c-key-sub', 'key.done');
      say('note', 'done.already');
      return 'already';
    }
    if (current) {
      state('c-key', 'stop');
      say('c-key-sub', 'fail.other-owner');
      say('note', null);
      return 'stopped';
    }

    for (;;) {
      state('c-accounts', 'now');
      // Ask until nothing is in the way; the person is signing out on the phone meanwhile.
      for (;;) {
        const signedIn = accounts(await client.shell('dumpsys account'));
        const users = extraUsers(await client.shell('pm list users')) || [];
        if (signedIn === null) { state('c-accounts', 'stop'); say('c-accounts-sub', 'acc.unread'); say('note', null); return 'stopped'; }
        shownAccounts = signedIn;
        drawAccounts();
        if (signedIn.length === 0 && users.length === 0) break;
        if (signedIn.length > 0) say('c-accounts-sub', signedIn.length === 1 ? 'acc.one' : 'acc.left', { n: signedIn.length });
        else say('c-accounts-sub', 'acc.users');
        say('note', 'waiting');
        await sleep(pollMs);
      }
      state('c-accounts', 'done');
      say('c-accounts-sub', 'acc.none');

      state('c-key', 'now');
      say('c-key-sub', 'handing');
      say('note', 'handing');
      const answer = await client.shell(`dpm set-device-owner ${admin}`, 40000);
      let result = handover(answer, admin);
      // Android's own list decides; a "success" line without the role is still a failure.
      const after = owner(await client.shell('dpm list-owners'));
      if (after === appName.id) result = 'done';
      else if (result === 'done' || result === 'already') result = 'failed';
      if (result === 'done') break;
      if (result === 'accounts') { say('c-key-sub', 'c.key.sub'); state('c-key', 'wait'); continue; }
      state('c-key', 'stop');
      say('c-key-sub', COPY.en[`fail.${result}`] ? `fail.${result}` : 'fail.failed', { detail: lastLine(answer) });
      say('note', null);
      return 'stopped';
    }

    state('c-key', 'done');
    say('c-key-sub', 'key.done');
    // Open the app so it can switch its guards on, then close the door this page came through.
    await client.shell(`monkey -p ${appName.id} -c android.intent.category.LAUNCHER 1`).catch(() => {});
    client.shell('settings put global adb_enabled 0', 3000).catch(() => {});
    say('note', 'done');
    return 'done';
  } finally {
    setTimeout(() => client.close(), 1500);
  }
}

async function connect() {
  const button = $('connect');
  reset();
  button.disabled = true;
  say('note', 'choosing');
  try {
    const device = await requestPhone();
    const transport = await usbTransport(device);
    const result = await run(transport);
    button.hidden = result === 'done' || result === 'already';
    button.disabled = false;
    if (result === 'stopped') { live.set('connect', ['again']); button.textContent = t('again'); }
  } catch (error) {
    fail(error);
  }
}

function boot() {
  try { if ((navigator.language || '').toLowerCase().startsWith('ar')) lang = 'ar'; } catch { /* keep English */ }
  $('lang').addEventListener('click', () => { lang = lang === 'ar' ? 'en' : 'ar'; redraw(); });
  redraw();
  if (!usbSupported()) {
    $('connect').disabled = true;
    say('warn', 'unsupported');
    return;
  }
  $('connect').addEventListener('click', connect);
}

if (typeof document !== 'undefined' && document.getElementById('connect')) boot();
