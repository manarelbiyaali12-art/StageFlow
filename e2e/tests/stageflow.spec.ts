import { expect, test } from '@playwright/test';
import { login } from './helpers';

test.describe('Public site', () => {
  test('landing shows live stats and recent offers', async ({ page }) => {
    await page.goto('/');
    await expect(page.getByRole('heading', { level: 1 })).toContainText('Your talent.');
    await expect(page.getByText('open internships')).toBeVisible();
    await expect(page.locator('sf-offer-card').first()).toBeVisible();
  });

  test('search filters are reflected in the URL and results', async ({ page }) => {
    await page.goto('/internships');
    await page.locator('.filters .chip', { hasText: 'Remote' }).click();
    await expect(page).toHaveURL(/workMode=REMOTE/);
    await expect(page.locator('sf-offer-card').first()).toContainText('Remote');
  });

  test('command palette searches internships', async ({ page }) => {
    await page.goto('/');
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible(); // app bootstrapped
    await page.keyboard.press('Control+k');
    await page.getByRole('combobox', { name: 'Command' }).fill('angular');
    await expect(page.locator('#cmd-list [role=option]').first()).toBeVisible();
  });

  test('protected pages redirect anonymous visitors to login', async ({ page }) => {
    await page.goto('/student/applications');
    await expect(page).toHaveURL(/\/login\?returnUrl=/);
  });
});

test.describe('Student', () => {
  test('applies to an internship and sees the timeline', async ({ page }) => {
    await login(page, 'adam.student@demo.stageflow.dev');
    await page.goto('/internships/7');
    await page.getByRole('button', { name: 'Apply now' }).click();
    for (let i = 0; i < 2; i++) await page.getByRole('button', { name: 'Continue' }).click();
    await page.fill('#cover', 'Motivated to learn Angular with your team.');
    await page.getByRole('button', { name: 'Continue' }).click();
    await page.getByRole('button', { name: 'Submit application' }).click();
    await expect(page).toHaveURL(/\/student\/applications\/\d+/);
    await expect(page.getByText('Application submitted')).toBeVisible();
  });

  test('cannot open the recruiter studio (guard)', async ({ page }) => {
    await login(page, 'adam.student@demo.stageflow.dev');
    await page.goto('/recruiter');
    await expect(page).toHaveURL(/\/forbidden/);
  });
});

test.describe('Recruiter', () => {
  test('moves a candidate on the pipeline with drag & drop (persisted)', async ({ page }) => {
    await login(page, 'sofia.recruiter@demo.stageflow.dev');
    await page.goto('/recruiter/offers/4/pipeline', { waitUntil: 'networkidle' });
    await page.evaluate(() => document.fonts.ready); // stable layout before reading coordinates
    const card = page.locator('article.kcard', { hasText: 'Mehdi Fassi' });
    await card.waitFor();
    const target = page.locator('#col-UNDER_REVIEW');
    const cb = (await card.boundingBox())!;
    const tb = (await target.boundingBox())!;
    await page.mouse.move(cb.x + cb.width / 2, cb.y + 20);
    await page.mouse.down();
    await page.mouse.move(cb.x + cb.width / 2 + 20, cb.y + 30, { steps: 5 });
    await page.mouse.move(tb.x + tb.width / 2, tb.y + 140, { steps: 20 });
    await page.mouse.up();
    await expect(page.locator('#col-UNDER_REVIEW article.kcard', { hasText: 'Mehdi Fassi' })).toBeVisible();
    await page.reload();
    await expect(page.locator('#col-UNDER_REVIEW article.kcard', { hasText: 'Mehdi Fassi' })).toBeVisible();
  });

  test('candidate drawer explains the match score', async ({ page }) => {
    await login(page, 'sofia.recruiter@demo.stageflow.dev');
    await page.goto('/recruiter/offers/4/pipeline');
    await page.locator('article.kcard', { hasText: 'Amina Berrada' }).click();
    await page.getByRole('tab', { name: 'Match' }).click();
    await expect(page.getByText('never used to auto-reject')).toBeVisible();
  });
});

test.describe('Admin', () => {
  test('sees the platform overview and audit log', async ({ page }) => {
    await login(page, 'admin@demo.stageflow.dev');
    await expect(page.getByRole('heading', { name: 'Platform overview' })).toBeVisible();
    await page.goto('/admin/audit');
    await expect(page.getByText('DEMO_SEEDED')).toBeVisible();
  });
});
