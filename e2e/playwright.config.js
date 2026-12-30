import { defineConfig } from '@playwright/test';

export default defineConfig({
  testDir: 'tests',
  timeout: 120_000,
  // Lets CI split the tests of one file between two emulators.
  fullyParallel: true,
  // All tests share one device.
  workers: 1,
  retries: process.env.CI ? 1 : 0,
  // When the emulator breaks, all tests fail slowly; the job would then run into its time limit and lose the report.
  maxFailures: process.env.CI ? 3 : 0,
  reporter: process.env.CI ? [['list'], ['html', { open: 'never' }]] : 'list',
});
