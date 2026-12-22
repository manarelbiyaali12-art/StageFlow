import { expect, test } from '@playwright/test';
import { login, mailLink, uniqueEmail } from './helpers';

test.describe('Real time & recruiting team', () => {
  test('a status change reaches the student instantly over SSE (no reload)', async ({ browser }) => {
    test.setTimeout(60_000);
    const student = await (await browser.newContext()).newPage();
    await login(student, 'salma.student@demo.stageflow.dev');
    await expect(student.locator('.live')).toHaveAttribute('data-status', 'live');
    const badge = student.locator('.bell .count');
    // The badge is only rendered when count > 0: read it without waiting for it to appear.
    const before = (await badge.count()) > 0 ? Number(await badge.textContent()) : 0;

    const recruiter = await (await browser.newContext({ viewport: { width: 1600, height: 900 } })).newPage();
    await login(recruiter, 'sofia.recruiter@demo.stageflow.dev');
    await recruiter.goto('/recruiter/offers/4/pipeline', { waitUntil: 'networkidle' });
    const card = recruiter.locator('article.kcard', { hasText: 'Salma Ouazzani' });
    await card.locator('.move-btn').click(); // keyboard/menu alternative to drag & drop
    await recruiter.locator('.move-menu button', { hasText: /Shortlisted/ }).click();
    await expect(recruiter.locator('#col-SHORTLISTED article.kcard', { hasText: 'Salma Ouazzani' })).toBeVisible();

    await expect(badge).toHaveText(String(before + 1), { timeout: 10_000 });
  });

  test('owner invites a colleague who registers through the e-mail link', async ({ page, browser }) => {
    test.setTimeout(60_000);
    await login(page, 'sofia.recruiter@demo.stageflow.dev');
    await page.goto('/recruiter/team');
    const email = uniqueEmail('colleague');
    await page.fill('#inv-email', email);
    await page.click('form button[type=submit]');
    await expect(page.getByText(email, { exact: true })).toBeVisible();

    const link = await mailLink(email, 'invitations/accept');
    const invited = await (await browser.newContext()).newPage();
    await invited.goto(link);
    await invited.getByRole('link', { name: /recruiter account|compte recruteur|حساب/ }).click();
    await invited.fill('#fullName', 'New Colleague');
    await invited.fill('#password', 'Password12345');
    await invited.check('input[formcontrolname=terms]');
    await invited.click('button[type=submit]');
    await expect(invited).toHaveURL(/\/login/);
    await login(invited, email, 'Password12345');
    await invited.goto('/recruiter/offers');
    await expect(invited.getByText('Full Stack Engineer Intern').first()).toBeVisible();
  });
});
