import { execFileSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import { readFileSync } from 'node:fs';
import { createServer } from 'node:http';
import { _android as android, test as base, expect } from '@playwright/test';

export const APP = 'io.github.pasci199601815.gifdownloader.e2e';
const ACTIVITY = 'io.github.pasci199601815.gifdownloader.MainActivity';
const SHARE_ACTIVITY = 'io.github.pasci199601815.gifdownloader.ShareActivity';
const APK = '../app/build/outputs/apk/e2e/app-e2e.apk';
const CLIP = readFileSync('../app/src/androidTest/assets/clip.mp4');
const PORT = 8099;

const adb = (...args) => execFileSync('adb', args);

const UPDATE = {
  version: '99.1.0',
  commit: 'abcdef1234567890abcdef1234567890abcdef12',
  released: '2026-12-24T12:51:00Z',
  changelog: '- Faster conversion\n- Smaller files',
  apk: 'app.apk',
  sha256: createHash('sha256').update(readFileSync(APK)).digest('hex'),
};
const UPDATE_PATHS = {
  manifest: '/repo/releases/latest/download/update.json',
  apk: '/repo/releases/download/v99.1.0/app.apk',
};

/**
 * The stand-in for GitHub: `update` and `apk` switch the manifest and the download on, `slow` makes the download take a few
 * seconds and `requests` lists the paths asked for.
 */
export const github = { update: false, apk: false, slow: false, requests: [] };
export const apkRequests = () => github.requests.filter((path) => path === UPDATE_PATHS.apk).length;

/** Stands in for GitHub, and for fxtwitter: post 20 has a GIF, post 30 only a photo and post 40 three GIFs; all others are missing. */
function lookupServer() {
  const post = (type, url, count = 1) => ({
    tweet: { author: { screen_name: 'jack' }, created_timestamp: 1798103374, media: { all: Array(count).fill({ type, url }) } },
  });
  const posts = {
    '/fx/status/20': post('gif', `http://127.0.0.1:${PORT}/clip.mp4`),
    '/fx/status/30': post('photo', `http://127.0.0.1:${PORT}/photo.jpg`),
    '/fx/status/40': post('gif', `http://127.0.0.1:${PORT}/clip.mp4`, 3),
  };
  return createServer((request, response) => {
    github.requests.push(request.url);
    if (request.url === '/clip.mp4') {
      response.setHeader('Content-Length', CLIP.length);
      response.end(CLIP);
    } else if (request.url === UPDATE_PATHS.manifest && github.update) {
      response.end(JSON.stringify(UPDATE));
    } else if (request.url === UPDATE_PATHS.apk && github.apk) {
      const apk = readFileSync(APK);
      response.setHeader('Content-Length', apk.length);
      if (github.slow) {
        response.write(apk.subarray(0, apk.length / 2));
        setTimeout(() => response.end(apk.subarray(apk.length / 2)), 8_000);
      } else {
        response.end(apk);
      }
    } else if (posts[request.url]) {
      response.end(JSON.stringify(posts[request.url]));
    } else {
      response.writeHead(404).end();
    }
  });
}

class App {
  constructor(device) {
    this.device = device;
  }

  tap(tag) {
    return this.device.tap({ res: tag });
  }

  /** Playwright's own long tap is too short. */
  async hold(tag) {
    const { x, y, width, height } = (await this.info(tag)).bounds;
    const point = `${Math.round(x + width / 2)} ${Math.round(y + height / 2)}`;
    await this.shell(`input swipe ${point} ${point} 1000`);
  }

  fill(tag, text) {
    return this.device.fill({ res: tag, clazz: 'android.widget.EditText' }, text);
  }

  /** Saves a post through the link field and waits for its GIFs. */
  async save(post) {
    const before = (await this.savedGifs()).length;
    await this.fill('link', `https://x.com/jack/status/${post}`);
    await this.tap('convert');
    const count = post === 40 ? 3 : 1;
    await expect.poll(async () => (await this.savedGifs()).length, { timeout: 60_000 }).toBe(before + count);
  }

  info(tag) {
    return this.device.info({ res: tag });
  }

  /** Waits for the text of an element. `see` can keep getting the old text when it asks right after a change. */
  async reads(tag, text) {
    await expect(async () => expect((await this.info(tag)).text).toBe(text)).toPass({ timeout: 30_000 });
  }

  /** Asks again every few seconds, because a single long wait can miss a change that happens while it runs. */
  async see(selector, timeout = 30_000) {
    await expect(() => this.device.wait(selector, { timeout: 3_000 })).toPass({ timeout, intervals: [0] });
  }

  /** Playwright's own wait for a missing element never ends. */
  async gone(selector) {
    await expect(() => expect(this.device.wait(selector, { timeout: 1_000 })).rejects.toThrow()).toPass({ timeout: 30_000 });
  }

  async shell(command) {
    return (await this.device.shell(command)).toString();
  }

  async open() {
    await this.shell(`am start -W -n ${APP}/${ACTIVITY}`);
  }

  /** Starts the app the way the home screen does. */
  async launch() {
    await this.shell(`am start -W -n ${APP}/${ACTIVITY} -a android.intent.action.MAIN -c android.intent.category.LAUNCHER`);
  }

  /** Goes to the home screen and waits until Android has stopped the app. */
  async leave() {
    await this.shell('input keyevent HOME');
    await expect.poll(() => this.shell(`dumpsys activity ${APP}/${ACTIVITY} | grep mStopped`)).toContain('mStopped=true');
  }

  async share(text) {
    await this.shell(
      `am start -W -n ${APP}/${SHARE_ACTIVITY} -a android.intent.action.SEND -t text/plain ` +
        `--es android.intent.extra.TEXT '${text}'`,
    );
  }

  /** Turns "Ask before saving" off, so shares are saved right away. */
  async stopAsking() {
    await this.open();
    await this.tap('settings');
    await this.see({ res: 'settingsPane' });
    await this.shell('input swipe 540 1600 540 900 300');
    await this.tap('askBeforeSaving');
    await this.see({ res: 'askBeforeSaving', checked: false });
    await this.tap('back');
    await this.shell('input keyevent HOME');
  }

  /** The titles of the notifications that the app shows right now. */
  async notifications() {
    // The full dump is large enough to disconnect a busy emulator.
    const dump = await this.shell("dumpsys notification --noredact | grep -E 'NotificationRecord\\(|android.title='");
    return dump
      .split('NotificationRecord(')
      .filter((record) => record.includes(`pkg=${APP} `))
      .map((record) => /android\.title=\w+ \((.*)\)/.exec(record)?.[1]);
  }

  /** The address of the GIF in the app's notification, from Android 12 on. */
  async notificationPicture() {
    const dump = await this.shell("dumpsys notification --noredact | grep -E 'NotificationRecord\\(|android.pictureIcon='");
    const record = dump.split('NotificationRecord(').find((text) => text.includes(`pkg=${APP} `));
    return /android\.pictureIcon=.*uri=(content:[^)\s]+)/.exec(record)?.[1];
  }

  async topActivity() {
    return this.shell('dumpsys activity activities | grep topResumedActivity');
  }

  async openAbout() {
    await this.open();
    await this.tap('about');
    await this.see({ res: 'aboutPane' });
  }

  /** Whether Android lets the app install updates. A cleared app would keep the answer of an earlier test. */
  async allowInstalls(mode) {
    await this.shell(`appops set ${APP} REQUEST_INSTALL_PACKAGES ${mode}`);
  }

  /** Ends the process behind another app; Android restores the screen from its saved state afterwards. */
  async closeInBackground() {
    await expect
      .poll(async () => {
        await this.shell(`am kill ${APP}`);
        return this.shell(`pidof ${APP}`);
      })
      .toBe('');
  }

  /** Android asks about an update that follows too soon after the last one. */
  async askBeforeInstalls(ask) {
    await this.shell(`pm set-silent-updates-policy --throttle-time ${ask ? 3600 : 0}`);
  }

  /** Changes each time the app is installed. */
  async installTime() {
    return this.shell(`dumpsys package ${APP} | grep lastUpdateTime`);
  }

  /**
   * Installs the update that the app remembers. All tests share one APK, so the remembered version becomes the one in
   * that APK first.
   */
  async finishUpdate(version) {
    const file = `/data/data/${APP}/cache/updates/wanted.json`;
    const wanted = JSON.parse(await this.shell(`su 0 cat ${file}`));
    const [major, minor, bugfix] = version.split('.').map(Number);
    const text = Buffer.from(JSON.stringify({ ...wanted, version: { major, minor, bugfix } })).toString('base64');
    // Only root may write there. Unlike a new file, the existing one stays readable for the app.
    await this.shell(`echo ${text} | base64 -d | su 0 tee ${file}`);
    adb('install', '-r', APK);
  }

  async scrollDown() {
    for (let i = 0; i < 2; i++) await this.shell('input swipe 540 1800 540 400 150');
  }

  /** The edges of an element on the screen. */
  async area(tag) {
    const { x, y, width, height } = (await this.info(tag)).bounds;
    return { left: x, top: y, right: x + width, bottom: y + height };
  }

  /** Chrome's welcome screen would cover the first link that is opened. */
  skipBrowserWelcome() {
    return this.shell("echo '_ --disable-fre' > /data/local/tmp/chrome-command-line && am force-stop com.android.chrome");
  }

  async savedGifs(folder = 'Pictures/GIFs') {
    const list = await this.shell(`ls -1 '/sdcard/${folder}/' 2>/dev/null`);
    return list.split('\n').filter((name) => name.startsWith('jack_'));
  }
}

export const test = base.extend({
  phone: [
    async ({}, use) => {
      const server = lookupServer();
      await new Promise((resolve) => server.listen(PORT, '127.0.0.1', resolve));
      const [device] = await android.devices();
      if (!device) throw new Error('No Android device is connected');
      device.setDefaultTimeout(30_000);
      adb('reverse', `tcp:${PORT}`, `tcp:${PORT}`);
      adb('install', '-r', APK);
      // Taps miss buttons that are still moving.
      adb('shell', 'settings put global animator_duration_scale 0');
      await use(device);
      adb('shell', 'settings put global animator_duration_scale 1');
      adb('shell', 'pm set-silent-updates-policy --reset || true'); // Fails although it resets them.
      await device.close();
      server.close();
    },
    { scope: 'worker' },
  ],

  app: async ({ phone }, use, testInfo) => {
    const app = new App(phone);
    Object.assign(github, { update: false, apk: false, slow: false, requests: [] });
    // A failed test may have left something open that covers the app.
    await app.shell('cmd statusbar collapse; input keyevent HOME');
    await app.shell(`pm clear ${APP}`);
    await app.allowInstalls('default');
    await app.askBeforeInstalls(false);
    await app.shell(`pm grant ${APP} android.permission.POST_NOTIFICATIONS`);
    await app.shell("rm -f '/sdcard/Pictures/GIFs/'jack_* /sdcard/Documents/jack_*");
    await use(app);
    if (testInfo.status !== testInfo.expectedStatus) {
      await testInfo.attach('screen', { body: await phone.screenshot(), contentType: 'image/png' });
    }
  },
});

export { expect };
