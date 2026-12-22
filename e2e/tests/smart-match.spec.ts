import { expect, test } from '@playwright/test';
import { login } from './helpers';

test.describe('Smart Match 2.0', () => {
  test('student sees the hybrid breakdown, CV text status and explanations', async ({ page }) => {
    await login(page, 'amina.student@demo.stageflow.dev');
    await page.goto('/internships/12');
    const panel = page.locator('sf-match-panel');
    await expect(panel).toContainText('Rules (80 %) + text similarity (20 %)');
    await expect(panel).toContainText('Profile & CV text similarity');
    await expect(panel.locator('.criteria li')).toHaveCount(7);
    await expect(panel).toContainText('In common with this offer');

    await page.goto('/student/profile');
    await expect(page.locator('.text-status').first()).toHaveText('Text read for Smart Match');
  });

  test('recruiters keep the transparent rules-only score', async ({ page }) => {
    await login(page, 'sofia.recruiter@demo.stageflow.dev');
    const res = await page.request.get('/api/v1/recruiter/applications/1');
    expect(res.status()).toBe(200);
    const body = await res.json();
    expect(body.liveMatch.engine).toBe('rules-v1');
    expect(body.liveMatch.criteria).toHaveLength(6);
  });

  test('admin evaluation shows real counts and refuses to show an unreliable AUC', async ({ page }) => {
    await login(page, 'admin@demo.stageflow.dev');
    await page.goto('/admin');
    const card = page.locator('sf-matching-evaluation');
    await expect(card).toContainText('Decided applications');
    await expect(card).toContainText('Not enough decisions yet');
    await expect(card.locator('dl')).not.toContainText('ROC AUC'); // the figures list shows no AUC (the method note may name it)
  });
});
