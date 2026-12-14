import { AdbClient, freshPublicKey, usbSupported, requestPhone, usbTransport } from './phone-usb.js';

const button = document.querySelector('#connect');
const status = document.querySelector('#status');
const message = text => { status.textContent = text; };
const pkg = 'app.unlureAddiction.android';

if (/iPhone|iPad|iPod/.test(navigator.userAgent) ||
    (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1)) {
  const [apple, android] = document.querySelectorAll('.platform');
  apple.open = true;
  android.open = false;
}

if (/Android/.test(navigator.userAgent)) {
  const [apple, android] = document.querySelectorAll('.platform');
  apple.open = false;
  android.open = true;
}

if (usbSupported() && window.isSecureContext) {
  button.disabled = false;
  message('Ready to select a phone.');
  button.onclick = async () => {
    button.disabled = true;
    let device, client, timer;
    try {
      device = await requestPhone();
      message('Connecting…');
      client = new AdbClient(await usbTransport(device));
      const key = await freshPublicKey('unlure');
      await Promise.race([
        client.connect(key, () => message('Check your phone for the USB debugging prompt.')),
        new Promise((_, reject) => { timer = setTimeout(() => reject(new Error('timeout')), 60000); })
      ]);
      clearTimeout(timer);
      const release = (await client.shell('getprop ro.build.version.release')).trim();
      message('Android ' + release + ' connected. Checking for Unlure…');
      const path = await client.shell('pm path ' + pkg);
      if (!/^package:.*\.apk/m.test(path)) {
        message('Unlure was not found. Check the installation on your phone.');
        return;
      }
      const result = await client.shell('monkey -p ' + pkg + ' -c android.intent.category.LAUNCHER 1');
      message(result.includes('Events injected: 1')
        ? 'Open request sent. Check your phone and continue with step 2. No lock was started here.'
        : 'Unlure is installed. Open it manually and continue with step 2.');
    } catch (error) {
      message(error.name === 'NotFoundError' ? 'No phone selected.' :
        'Could not connect. Check the cable and phone prompt, or open Unlure manually.');
    } finally {
      clearTimeout(timer);
      if (client) await client.close();
      else if (device?.opened) await device.close().catch(() => {});
      if (device?.forget) await device.forget().catch(() => {});
      button.disabled = false;
    }
  };
}
