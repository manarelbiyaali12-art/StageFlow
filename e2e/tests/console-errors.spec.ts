import { expect, test } from '@playwright/test';
import { login } from './helpers';

/**
 * No JavaScript error and no Content-Security-Policy violation on the main pages.
 * Against the Docker stack (E2E_BASE_URL=http://localhost:8081) this also proves the Nginx CSP does not break the app.
 */
test('main pages load without console errors or CSP violations', async ({ page }) => {
  test.setTimeout(60_000);
  const errors: string[] = [];
  page.on('console', (m) => m.type() === 'error' && errors.push(m.text()));
  page.on('pageerror', (e) => errors.push(e.message));

  for (const url of ['/', '/internships', '/login', '/register']) {
    await page.goto(url, { waitUntil: 'networkidle' });
  }
  await login(page, 'amina.student@demo.stageflow.dev');
  for (const url of ['/student', '/student/applications', '/student/insights', '/settings']) {
    await page.goto(url, { waitUntil: 'networkidle' });
  }
  // A logged-out visitor probing /api/v1/auth/me gets a 204, never an error: nothing expected here.
  expect(errors.filter((e) => !/favicon/.test(e))).toEqual([]);
});
