import { defineConfig, devices } from '@playwright/test';

/**
 * End-to-end tests run against a running stack (frontend on :4200 with the API proxy,
 * backend with DEMO_MODE=true on a FRESH database). See e2e/README.md.
 */
export default defineConfig({
  testDir: './tests',
  fullyParallel: false,
  workers: 1,
  retries: process.env['CI'] ? 1 : 0,
  // CI: HTML report + JUnit XML (uploaded as artifacts by .github/workflows/ci.yml).
  reporter: process.env['CI']
    ? [['list'], ['html', { open: 'never', outputFolder: 'playwright-report' }], ['junit', { outputFile: 'test-results/junit.xml' }]]
    : [['list']],
  use: {
    baseURL: process.env['E2E_BASE_URL'] ?? 'http://localhost:4200',
    trace: 'off',
    screenshot: 'only-on-failure',
    launchOptions: process.env['PW_CHROMIUM_PATH'] ? { executablePath: process.env['PW_CHROMIUM_PATH'] } : {},
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'], viewport: { width: 1440, height: 900 } } }],
});
