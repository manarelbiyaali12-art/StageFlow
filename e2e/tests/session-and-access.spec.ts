import { expect, test } from '@playwright/test';
import { login } from './helpers';

test.describe('Session & access control', () => {
  test('expired session on a protected page → login → back to the requested page', async ({ page }) => {
    test.setTimeout(60_000);
    await login(page, 'youssef.student@demo.stageflow.dev');
    await page.goto('/student/saved');
    await page.context().clearCookies(); // simulates both tokens expiring
    // Next API call (a click, or the background SSE reconnect / notification poll — whichever comes first)
    // finds the session dead: refresh fails and the app redirects to /login, remembering where we were.
    await page.evaluate(() => (document.querySelector('a[href="/student/applications"]') as HTMLAnchorElement | null)?.click());
    await expect(page).toHaveURL(/\/login\?expired=1&returnUrl=%2Fstudent%2F(saved|applications)/);
    await page.fill('#email', 'youssef.student@demo.stageflow.dev');
    await page.fill('#password', 'StageFlow2026');
    await page.click('button[type=submit]');
    await expect(page).toHaveURL(/\/student\/(saved|applications)/);
  });

  test("a student cannot read another student's application (API returns 404)", async ({ page }) => {
    await login(page, 'adam.student@demo.stageflow.dev');
    const res = await page.request.get('/api/v1/me/applications/1'); // belongs to Amina
    expect(res.status()).toBe(404);
  });

  test('a recruiter cannot open another company pipeline', async ({ page }) => {
    await login(page, 'omar.recruiter@demo.stageflow.dev'); // Medina Digital Studio
    const res = await page.request.get('/api/v1/recruiter/offers/4/pipeline'); // Atlas Fintech offer
    expect(res.status()).toBe(404);
  });
});
