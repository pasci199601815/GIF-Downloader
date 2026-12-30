import { readFileSync } from 'node:fs';
import { APP, apkRequests, expect, github, test } from './fixtures.js';

const VERSION = /^appVersion=(.*)$/m.exec(readFileSync('../gradle.properties', 'utf8'))[1];

test('a shared link is saved with the options chosen in the sheet', async ({ app }) => {
  await app.share('https://x.com/jack/status/20');
  await app.see({ res: 'sharedLink', text: 'https://x.com/jack/status/20' });
  await app.tap('SMALL');
  await app.tap('FPS_10');
  expect(await app.savedGifs()).toHaveLength(0);

  await app.tap('saveShared');
  await expect.poll(() => app.notifications(), { timeout: 60_000 }).toContain('GIF saved');
  expect(await app.savedGifs()).toHaveLength(1);
  expect(await app.topActivity()).not.toContain(APP);

  await app.share('https://x.com/jack/status/20');
  await app.see({ res: 'saveShared' });
  expect((await app.info('SMALL')).checked || (await app.info('SMALL')).selected).toBe(true);
});

test('closing the sheet saves nothing', async ({ app }) => {
  await app.share('https://x.com/jack/status/20');
  await app.see({ res: 'saveShared' });
  await app.shell('input keyevent BACK');
  await expect.poll(() => app.topActivity()).not.toContain(APP);
  await app.open();
  await app.see({ text: 'No GIFs yet' });
});

test('"Don\'t ask again" saves the next share right away', async ({ app }) => {
  await app.share('https://x.com/jack/status/30');
  await app.tap('stopAsking');
  await app.tap('saveShared');
  await expect.poll(() => app.notifications(), { timeout: 30_000 }).toContain('This post has no GIF');

  await app.share('https://x.com/jack/status/20');
  await expect.poll(async () => (await app.savedGifs()).length, { timeout: 60_000 }).toBe(1);
  expect(await app.topActivity()).not.toContain(APP);
});

test('"Don\'t ask again" also counts when the sheet is closed without saving', async ({ app }) => {
  await app.share('https://x.com/jack/status/20');
  await app.tap('stopAsking');
  await app.see({ res: 'stopAsking', checked: true });
  await app.shell('input keyevent BACK');
  await expect.poll(() => app.topActivity()).not.toContain(APP);
  expect(await app.savedGifs()).toHaveLength(0);

  await app.share('https://x.com/jack/status/20');
  await expect.poll(async () => (await app.savedGifs()).length, { timeout: 60_000 }).toBe(1);
  expect(await app.topActivity()).not.toContain(APP);
});

test('the notification shows the first GIF of the post', async ({ app }) => {
  await app.stopAsking();
  await app.share('https://x.com/jack/status/40');
  await expect.poll(() => app.notifications(), { timeout: 60_000 }).toContain('3 GIFs saved');
  const picture = await app.notificationPicture();
  expect(await app.shell(`content query --uri ${picture} --projection _display_name`)).toContain('jack_40_1.gif');
});

test('a GIF can be shared and opened from its notification', async ({ app }) => {
  await app.stopAsking();
  // Android only expands a single notification by itself, and the buttons are hidden until then.
  await app.share('https://x.com/jack/status/20');
  await expect.poll(() => app.notifications(), { timeout: 60_000 }).toContain('GIF saved');
  for (const [button, intent] of [['Share', 'CHOOSER'], ['Open', 'VIEW']]) {
    await app.shell('cmd statusbar expand-notifications');
    await app.device.tap({ text: button });
    await expect
      .poll(() => app.shell('dumpsys activity activities | grep topResumed -A40 | grep act='), { timeout: 30_000 })
      .toContain(`act=android.intent.action.${intent}`);
    await app.shell('input keyevent HOME');
  }
});

test('a link shared from a mirror site is saved as a GIF', async ({ app }) => {
  await app.stopAsking();
  await app.share('Look at this https://goyimx.com/jack/status/20?s=46');
  await expect.poll(() => app.notifications(), { timeout: 60_000 }).toContain('GIF saved');
  expect(await app.savedGifs()).toHaveLength(1);
  expect(await app.topActivity()).not.toContain(APP);

  await app.open();
  await app.see({ res: 'status', text: 'GIF saved' });
});

test('the first start asks for notifications, and a refusal is not asked again', async ({ app }) => {
  await app.shell(`pm revoke ${APP} android.permission.POST_NOTIFICATIONS`);
  await app.shell(`pm clear-permission-flags ${APP} android.permission.POST_NOTIFICATIONS user-set user-fixed`);
  await app.launch();
  await expect.poll(() => app.topActivity()).toContain('permissioncontroller');
  await app.device.tap({ res: 'com.android.permissioncontroller:id/permission_deny_button' });
  await expect.poll(() => app.topActivity()).toContain('MainActivity');

  await app.shell(`am force-stop ${APP}`);
  await app.launch();
  await app.see({ res: 'link' });
  expect(await app.topActivity()).toContain('MainActivity');
});

test('sharing opens the app when notifications are off', async ({ app }) => {
  await app.stopAsking();
  await app.shell(`pm revoke ${APP} android.permission.POST_NOTIFICATIONS`);
  await app.share('https://x.com/jack/status/20');
  await expect.poll(() => app.topActivity(), { timeout: 30_000 }).toMatch(/permissioncontroller|MainActivity/);
  await expect.poll(async () => (await app.savedGifs()).length, { timeout: 60_000 }).toBe(1);
  await app.shell(`pm grant ${APP} android.permission.POST_NOTIFICATIONS`);
});

test('another app cannot start a conversion through the main screen', async ({ app }) => {
  await app.shell(
    `am start -W -n ${APP}/io.github.pasci199601815.gifdownloader.MainActivity -a android.intent.action.SEND -t text/plain ` +
      `--es android.intent.extra.TEXT 'https://x.com/jack/status/20'`,
  );
  await app.see({ text: 'No GIFs yet' });
  expect(await app.savedGifs()).toHaveLength(0);
});

test('a flood of shares cannot block the user, who confirms with a tap', async ({ app }) => {
  await app.stopAsking();
  for (let i = 0; i < 10; i++) await app.share('https://x.com/jack/status/30');
  await app.share('https://x.com/jack/status/20');
  await app.see({ res: 'link', text: 'https://x.com/jack/status/20' });
  expect(await app.savedGifs()).toHaveLength(0);

  await app.tap('convert');
  await expect.poll(async () => (await app.savedGifs()).length, { timeout: 60_000 }).toBe(1);
});

test('sharing something else opens the app with an error, even from the settings', async ({ app }) => {
  await app.open();
  await app.tap('settings');
  await app.see({ res: 'settingsPane' });
  await app.share('https://example.com/');
  await app.see({ res: 'linkError' });
});

test('a typed link is saved as a GIF', async ({ app }) => {
  await app.open();
  await app.fill('link', 'https://fxtwitter.com/jack/status/20');
  await app.tap('convert');
  await app.see({ res: 'status', text: 'GIF saved' }, 60_000);
  expect(await app.savedGifs()).toHaveLength(1);
});

test('a post with several GIFs shows each of them, and a tap opens the right one', async ({ app }) => {
  await app.open();
  await app.fill('link', 'https://x.com/jack/status/40');
  await app.tap('convert');
  await app.see({ res: 'status', text: '3 GIFs saved' }, 60_000);
  expect(await app.savedGifs()).toHaveLength(3);

  await app.see({ res: 'preview2' });
  const [first, second, third, status] = await Promise.all(['preview0', 'preview1', 'preview2', 'status'].map((tag) => app.area(tag)));
  expect(second.left).toBeGreaterThanOrEqual(first.right);
  expect(third.top).toBeGreaterThanOrEqual(first.bottom);
  expect(status.top).toBeGreaterThanOrEqual(third.bottom);

  const ids = await app.shell('content query --uri content://media/external/images/media --projection _id:_display_name');
  const [, id] = /_id=(\d+), _display_name=jack_40_3\.gif/.exec(ids);
  await app.tap('preview2');
  await expect
    .poll(() => app.shell('dumpsys activity activities | grep act=android.intent.action.VIEW'))
    .toContain(`/images/media/${id} typ=image/gif`);
});

test('a tap on the top bar leads back to the top', async ({ app }) => {
  await app.open();
  for (let count = 1; count <= 3; count++) await app.save(20);
  await app.shell('input swipe 540 1800 540 600 150');
  await app.gone({ res: 'link' });
  await app.device.tap({ text: 'GIF Downloader' });
  await app.see({ res: 'link' });
});

test('holding a GIF selects it, and removing it from the history keeps the file', async ({ app }) => {
  await app.open();
  await app.save(20);
  await app.hold('preview0');
  await app.reads('selectionCount', '1 selected');
  expect(await app.topActivity()).toContain(APP);
  await app.tap('conversion');
  await app.reads('selectionCount', 'Nothing selected');
  await app.shell('input keyevent BACK');
  await app.gone({ res: 'selectionBar' });

  await app.hold('preview0');
  await app.tap('remove');
  await app.see({ res: 'deleteGifs', checked: false });
  await app.tap('confirmRemove');
  await app.see({ text: 'Removed. The GIF is still saved.' });
  await app.see({ text: 'No GIFs yet' });
  await app.device.tap({ text: 'Undo' });
  await app.see({ res: 'preview0' });

  await app.hold('preview0');
  await app.tap('remove');
  await app.tap('confirmRemove');
  await app.see({ text: 'No GIFs yet' });
  await app.shell(`am force-stop ${APP}`);
  await app.open();
  await app.see({ text: 'No GIFs yet' });
  expect(await app.savedGifs()).toHaveLength(1);
});

test('removing everything can delete the files too, once Undo is gone', async ({ app }) => {
  await app.open();
  await app.save(40);
  await app.save(20);
  await app.fill('link', 'https://x.com/jack/status/30');
  await app.tap('convert');
  await app.see({ res: 'status', text: 'This post has no GIF' });

  const removeAll = async () => {
    await app.tap('select');
    await app.tap('selectAll');
    await app.reads('selectionCount', '3 selected');
    await app.tap('remove');
    await app.see({ text: 'Also delete the 4 GIFs from this phone' });
    await app.tap('deleteGifs');
    await app.see({ res: 'deleteGifs', checked: true });
    await app.tap('confirmRemove');
    await app.see({ text: 'No GIFs yet' });
  };
  await removeAll();
  await app.shell('cmd window user-rotation lock 1');
  await app.see({ res: 'settingsPane' }); // Only beside the history on a wide screen.
  await app.device.tap({ text: 'Undo' });
  await app.shell('cmd window user-rotation lock 0');
  await app.reads('status', 'This post has no GIF');
  expect(await app.savedGifs()).toHaveLength(4);

  await removeAll();
  expect(await app.savedGifs()).toHaveLength(4);
  await app.shell('input keyevent HOME');
  await expect.poll(() => app.savedGifs()).toHaveLength(0);
  await app.open();
  await app.see({ text: 'No GIFs yet' });
});

test('the selection can be shared', async ({ app }) => {
  await app.open();
  await app.save(20);
  await app.save(40);
  await app.tap('select');
  await app.tap('selectAll');
  await app.tap('shareSelected');
  await expect
    .poll(() => app.shell('dumpsys activity activities | grep -A3 act=android.intent.action.CHOOSER'))
    .toContain('4 items');
});

test('a saved GIF names the author and date, leads to the post, and says when it was deleted', async ({ app }) => {
  await app.open();
  await app.fill('link', 'https://x.com/jack/status/20');
  await app.tap('convert');
  await app.see({ res: 'previewHint', text: 'Tap the GIF to open it' }, 60_000);
  await app.see({ text: '@jack · Dec 24, 2026' });
  await app.skipBrowserWelcome();
  await app.tap('source');
  await expect
    .poll(() => app.shell('dumpsys activity activities | grep act=android.intent.action.VIEW'), { timeout: 30_000 })
    .toContain('dat=https://x.com/');

  await app.leave();
  await app.shell('rm /sdcard/Pictures/GIFs/jack_20.gif');
  await app.open();
  await app.reads('previewHint', 'This GIF was moved or deleted');
  await app.gone({ res: 'share' });
});

test('sharing leaves out GIFs that were deleted outside the app', async ({ app }) => {
  const shared = () => app.shell('dumpsys activity activities | grep -A3 act=android.intent.action.CHOOSER');
  await app.open();
  await app.save(40);
  await app.leave();
  await app.shell('rm /sdcard/Pictures/GIFs/jack_40_2.gif');
  await app.open();
  await app.tap('share');
  await expect.poll(shared).toContain('2 items');

  await app.shell('input keyevent BACK');
  await expect.poll(shared).not.toContain('CHOOSER');
  await app.tap('select');
  await app.tap('selectAll');
  await app.tap('shareSelected');
  await expect.poll(shared).toContain('2 items');
});

test('an empty link field offers Paste, and a filled one a button to clear it', async ({ app }) => {
  const link = 'https://x.com/jack/status/20';
  await app.open();
  await app.fill('link', link);
  await app.see({ res: 'clearLink' });
  await app.tap('link');
  await app.see({ res: 'link', focused: true });
  // Android sometimes drops keys that are sent while the keyboard opens.
  await expect(async () => {
    await app.shell('input keycombination KEYCODE_CTRL_LEFT KEYCODE_A && input keyevent KEYCODE_CUT');
    await app.see({ res: 'paste' }, 3_000);
  }).toPass({ timeout: 30_000 });

  await app.tap('paste');
  await app.see({ res: 'link', text: link });
  await app.tap('clearLink');
  await app.see({ res: 'paste' });
  expect((await app.info('link')).text).not.toContain(link);
  expect((await app.info('convert')).enabled).toBe(false);
});

test('a link that is not a post is rejected', async ({ app }) => {
  await app.open();
  await app.fill('link', 'https://example.com/');
  await app.tap('convert');
  await app.see({ res: 'linkError' });
});

test('a post without a GIF shows why it failed', async ({ app }) => {
  await app.share('https://x.com/jack/status/30');
  await app.tap('saveShared');
  await expect.poll(() => app.notifications(), { timeout: 30_000 }).toContain('This post has no GIF');
  await app.open();
  await app.see({ res: 'status', text: 'This post has no GIF' });
  await app.see({ res: 'retry' });
});

test('settings are kept after a restart', async ({ app }) => {
  await app.open();
  await app.tap('settings');
  for (const choice of ['SMALL', 'FPS_10', 'DARK']) await app.tap(choice);

  await app.shell(`am force-stop ${APP}`);
  await app.open();
  await app.tap('settings');
  for (const choice of ['SMALL', 'FPS_10', 'DARK']) {
    const { checked, selected } = await app.info(choice);
    expect(checked || selected, `${choice} is selected`).toBe(true);
  }
});

test('GIFs go to the folder chosen in the system picker', async ({ app }) => {
  await app.open();
  await app.tap('settings');
  await app.tap('chooseFolder');
  await app.device.tap({ text: 'Documents' });
  await app.device.tap({ text: 'USE THIS FOLDER' });
  await app.device.tap({ text: 'ALLOW' });
  await app.see({ res: 'folder', text: 'Documents' });

  await app.share('https://vxtwitter.com/jack/status/20');
  await app.see({ res: 'folder', text: 'Documents' });
  await app.tap('saveShared');
  await app.tap('back');
  await app.see({ res: 'status', text: 'GIF saved' }, 60_000);
  expect(await app.savedGifs('Documents')).toHaveLength(1);
  expect(await app.savedGifs()).toHaveLength(0);

  await app.hold('preview0');
  await app.tap('remove');
  await app.tap('deleteGifs');
  await app.tap('confirmRemove');
  await expect.poll(() => app.savedGifs('Documents'), { timeout: 30_000 }).toHaveLength(0);
  await app.see({ text: 'No GIFs yet' });
});

test('the app still opens when a GIF was deleted from the chosen folder', async ({ app }) => {
  await app.open();
  await app.tap('settings');
  await app.tap('chooseFolder');
  await app.device.tap({ text: 'Documents' });
  await app.device.tap({ text: 'USE THIS FOLDER' });
  await app.device.tap({ text: 'ALLOW' });
  await app.see({ res: 'folder', text: 'Documents' });
  await app.tap('back');
  await app.fill('link', 'https://x.com/jack/status/20');
  await app.tap('convert');
  await app.see({ res: 'preview0' }, 60_000);

  await app.shell('rm /sdcard/Documents/jack_20.gif');
  await app.shell(`am force-stop ${APP}`);
  await app.open();
  await app.see({ res: 'previewHint', text: 'This GIF was moved or deleted' });
});

test('the how-to explains the steps, and back returns to the main screen', async ({ app }) => {
  await app.open();
  await app.tap('help');
  await app.see({ res: 'helpPane' });
  await app.see({ text: 'Share from X' });
  await app.scrollDown();
  await app.see({ text: 'Good to know' });
  await app.shell('input keyevent BACK');
  await app.see({ res: 'link' });
  expect(await app.topActivity()).toContain('MainActivity');
});

test('an unfolded screen shows links and settings side by side', async ({ app }) => {
  await app.shell('wm size 2160x1856');
  await app.shell('wm density 380');
  try {
    await app.open();
    await app.see({ res: 'link' });
    await app.see({ res: 'settingsPane' });

    await app.tap('help');
    await app.see({ res: 'helpPane' });
    await app.see({ res: 'link' });
    await app.tap('about');
    await app.see({ res: 'aboutPane' });
    await app.shell('input keyevent BACK');
    await app.see({ res: 'settingsPane' });

    await app.tap('about');
    await app.see({ res: 'aboutPane' });
    await app.fill('link', 'https://example.com/');
    await app.tap('convert');
    await app.see({ res: 'linkError' });
    await app.see({ res: 'aboutPane' });
  } finally {
    await app.shell('wm size reset');
    await app.shell('wm density reset');
  }
});

test('the newest version finds no update', async ({ app }) => {
  await app.openAbout();
  await app.tap('checkUpdate');
  await app.see({ res: 'updateStatus', text: 'You have the newest version' });

  await app.tap('back');
  await app.tap('about');
  await app.see({ res: 'updateStatus', text: 'Check for updates' });

  await app.tap('checkUpdate');
  await app.see({ res: 'updateStatus', text: 'You have the newest version' });
  await app.leave();
  await app.open();
  await app.see({ res: 'updateStatus', text: 'Check for updates' });
});

test('an update shows its versions, commit, release time and changelog', async ({ app }) => {
  github.update = true;
  await app.openAbout();
  await app.tap('checkUpdate');
  await app.see({ res: 'oldVersion', text: VERSION });
  await app.see({ res: 'newVersion', text: '99.1.0' });
  await app.see({ res: 'commit', text: 'abcdef1' });
  await app.see({ res: 'released', text: /Released Dec 24, 2026.*:51.*/ });
  await app.see({ text: 'Smaller files' });

  await app.tap('later');
  await app.tap('checkUpdate');
  await app.see({ res: 'install' });
});

test('the commit of an update opens its release page', async ({ app }) => {
  github.update = true;
  await app.openAbout();
  await app.tap('checkUpdate');
  await app.skipBrowserWelcome();
  await app.tap('commit');
  await expect.poll(() => github.requests, { timeout: 30_000 }).toContain('/repo/releases/tag/v99.1.0');
});

test('a link does not crash the app when there is no browser', async ({ app }) => {
  github.update = true;
  await app.shell('pm disable-user --user 0 com.android.chrome');
  try {
    await app.openAbout();
    await app.tap('checkUpdate');
    await app.tap('commit');
    await app.see({ res: 'install' });
    expect(await app.topActivity()).toContain('MainActivity');
  } finally {
    await app.shell('pm enable com.android.chrome');
  }
});

/** Android 11 closes the app when the user allows installs; newer versions keep it open. */
for (const closed of [false, true]) {
  test(`an update waits for the permission to install and then continues by itself${closed ? ', even if Android closed the app' : ''}`, async ({ app }) => {
    Object.assign(github, { update: true, apk: true });
    const before = await app.installTime();
    await app.openAbout();
    await app.tap('checkUpdate');
    await app.tap('install');
    await expect.poll(() => app.topActivity()).toContain('com.android.settings');
    expect(apkRequests()).toBe(0);

    await app.allowInstalls('allow');
    if (closed) await app.closeInBackground();
    await app.shell('input keyevent BACK');
    await expect.poll(() => app.installTime(), { timeout: 60_000 }).not.toBe(before);
    expect(apkRequests()).toBe(1);
  });
}

test('a cancelled install can be repeated without another download', async ({ app }) => {
  Object.assign(github, { update: true, apk: true });
  await app.allowInstalls('allow');
  const before = await app.installTime();
  await app.openAbout();
  await app.tap('checkUpdate');
  await app.tap('install');
  await expect.poll(() => app.installTime(), { timeout: 60_000 }).not.toBe(before);

  // The mock update has the installed version, so the app still offers it.
  await app.askBeforeInstalls(true);
  await app.open();
  await app.see({ res: 'updateNotice', text: 'The update is ready to install' });
  for (let i = 0; i < 2; i++) {
    await app.tap('install');
    await expect.poll(() => app.topActivity(), { timeout: 30_000 }).toContain('packageinstaller');
    await app.device.tap({ text: 'Cancel' });
    await app.see({ res: 'updateNotice', text: 'Not installed. The update is still saved' });
  }
  expect(apkRequests()).toBe(1);
});

test('an update keeps downloading and installs after leaving the app', async ({ app }) => {
  Object.assign(github, { update: true, apk: true, slow: true });
  await app.allowInstalls('allow');
  const before = await app.installTime();
  await app.openAbout();
  await app.tap('checkUpdate');
  await app.tap('install');
  await app.leave();
  expect(await app.installTime()).toBe(before);
  await expect.poll(() => app.installTime(), { timeout: 60_000 }).not.toBe(before);
  expect(apkRequests()).toBe(1);
});

test('a failed update download can be tried again', async ({ app }) => {
  github.update = true;
  await app.allowInstalls('allow');
  await app.openAbout();
  await app.tap('checkUpdate');
  await app.tap('install');
  await app.see({ res: 'updateNotice', text: 'The update could not be downloaded' });
  await app.see({ res: 'install' });
});

test('the app tells once that an update is installed', async ({ app }) => {
  github.update = true;
  await app.allowInstalls('allow');
  await app.openAbout();
  await app.tap('checkUpdate');
  await app.tap('install');
  await app.see({ res: 'updateNotice' });
  await app.leave();
  await app.finishUpdate(VERSION);
  await expect.poll(() => app.notifications()).toContain(`Updated to version ${VERSION}`);

  await app.open();
  await app.see({ text: `Updated to version ${VERSION}` });
  expect(await app.notifications()).toEqual([]);
  await app.device.tap({ desc: 'Dismiss' });
  await app.gone({ text: `Updated to version ${VERSION}` });

  await app.leave();
  await app.closeInBackground();
  await app.open();
  await app.see({ res: 'link' });
  await app.gone({ text: `Updated to version ${VERSION}` });
});

test('the changes of all versions are listed without internet', async ({ app }) => {
  await app.openAbout();
  await app.shell('cmd connectivity airplane-mode enable');
  try {
    await app.tap('whatsNew');
    await app.see({ res: 'sheetTitle', text: "What's new" });
    await app.see({ text: `Version ${VERSION}` });

    for (let i = 0; i < 12; i++) await app.shell('input swipe 540 1800 540 600 100');
    await app.see({ text: 'Version 1.0.0' });
    await app.see({ res: 'sheetTitle', text: "What's new" });
    await app.tap('closeSheet');
    await app.gone({ res: 'sheetText' });
  } finally {
    await app.shell('cmd connectivity airplane-mode disable');
  }
});

test('the changes link to all releases', async ({ app }) => {
  await app.openAbout();
  await app.tap('whatsNew');
  await app.skipBrowserWelcome();
  await app.device.tap({ text: 'All releases on GitHub' });
  await expect.poll(() => github.requests, { timeout: 30_000 }).toContain('/repo/releases');
});

test('the libraries and their licenses are listed', async ({ app }) => {
  await app.openAbout();
  await app.scrollDown();
  await app.device.tap({ text: 'OkHttp' });
  await app.see({ res: 'sheetText' });
  await app.see({ text: 'Project page' });

  // The first swipe already scrolls the text, because the sheet opens at full height.
  await app.shell('input swipe 540 1800 540 600 150');
  await app.gone({ text: 'Project page' });
  await app.see({ res: 'sheetTitle', text: 'OkHttp' });
  await app.tap('closeSheet');
  await app.gone({ res: 'sheetText' });
  await app.see({ res: 'aboutPane' });

  await app.device.tap({ text: 'OkHttp' });
  await app.see({ res: 'sheetText' });
  await app.shell('input keyevent BACK');
  await app.gone({ res: 'sheetText' });
  await app.see({ res: 'aboutPane' });
});
