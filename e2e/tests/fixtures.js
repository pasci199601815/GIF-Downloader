import { execFileSync } from 'node:child_process';
import { readFileSync } from 'node:fs';
import { createServer } from 'node:http';
import { _android as android, test as base, expect } from '@playwright/test';

export const APP = 'com.twittergifconverter.android.e2e';
const ACTIVITY = 'com.twittergifconverter.android.MainActivity';
const APK = '../app/build/outputs/apk/e2e/app-e2e.apk';
const CLIP = readFileSync('../app/src/androidTest/assets/clip.mp4');
const PORT = 8099;

const adb = (...args) => execFileSync('adb', args);

/** Stands in for fxtwitter: post 20 has a GIF, post 30 has only a photo, all others are missing. */
function lookupServer() {
  const post = (type, url) => ({ tweet: { author: { screen_name: 'jack' }, media: { all: [{ type, url }] } } });
  const posts = {
    '/fx/status/20': post('gif', `http://127.0.0.1:${PORT}/clip.mp4`),
    '/fx/status/30': post('photo', `http://127.0.0.1:${PORT}/photo.jpg`),
  };
  return createServer((request, response) => {
    if (request.url === '/clip.mp4') {
      response.setHeader('Content-Length', CLIP.length);
      response.end(CLIP);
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

  fill(tag, text) {
    return this.device.fill({ res: tag, clazz: 'android.widget.EditText' }, text);
  }

  info(tag) {
    return this.device.info({ res: tag });
  }

  async see(selector, timeout = 30_000) {
    await this.device.wait(selector, { timeout });
  }

  async shell(command) {
    return (await this.device.shell(command)).toString();
  }

  async open() {
    await this.shell(`am start -W -n ${APP}/${ACTIVITY}`);
  }

  async share(text) {
    await this.shell(
      `am start -W -n ${APP}/${ACTIVITY} -a android.intent.action.SEND -t text/plain ` +
        `--es android.intent.extra.TEXT '${text}'`,
    );
  }

  async savedGifs(folder = 'Pictures/Twitter GIFs') {
    const list = await this.shell(`ls '/sdcard/${folder}/' 2>/dev/null`);
    return list.split('\n').filter((name) => name.startsWith('jack_20'));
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
      await use(device);
      await device.close();
      server.close();
    },
    { scope: 'worker' },
  ],

  app: async ({ phone }, use, testInfo) => {
    const app = new App(phone);
    await app.shell(`pm clear ${APP}`);
    await app.shell(`pm grant ${APP} android.permission.POST_NOTIFICATIONS`);
    await app.shell("rm -f '/sdcard/Pictures/Twitter GIFs/'jack_20* /sdcard/Documents/jack_20*");
    await use(app);
    if (testInfo.status !== testInfo.expectedStatus) {
      await testInfo.attach('screen', { body: await phone.screenshot(), contentType: 'image/png' });
    }
  },
});

export { expect };
