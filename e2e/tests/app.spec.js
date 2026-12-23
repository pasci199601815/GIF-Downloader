import { APP, expect, test } from './fixtures.js';

test('a link shared from a mirror site is saved as a GIF', async ({ app }) => {
  await app.share('Look at this https://goyimx.com/jack/status/20?s=46');
  await app.see({ res: 'status', text: 'GIF saved' }, 60_000);
  expect(await app.savedGifs()).toHaveLength(1);
});

test('a typed link is saved as a GIF', async ({ app }) => {
  await app.open();
  await app.fill('link', 'https://fxtwitter.com/jack/status/20');
  await app.tap('convert');
  await app.see({ res: 'status', text: 'GIF saved' }, 60_000);
  expect(await app.savedGifs()).toHaveLength(1);
});

test('a link that is not a post is rejected', async ({ app }) => {
  await app.open();
  await app.fill('link', 'https://example.com/');
  await app.tap('convert');
  await app.see({ res: 'linkError' });
});

test('a post without a GIF shows why it failed', async ({ app }) => {
  await app.share('https://x.com/jack/status/30');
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
  await app.tap('back');
  await app.see({ res: 'status', text: 'GIF saved' }, 60_000);
  expect(await app.savedGifs('Documents')).toHaveLength(1);
  expect(await app.savedGifs()).toHaveLength(0);
});

test('an unfolded screen shows links and settings side by side', async ({ app }) => {
  await app.shell('wm size 2160x1856');
  await app.shell('wm density 380');
  try {
    await app.open();
    await app.see({ res: 'link' });
    await app.see({ res: 'settingsPane' });
  } finally {
    await app.shell('wm size reset');
    await app.shell('wm density reset');
  }
});
