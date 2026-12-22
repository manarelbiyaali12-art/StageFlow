import { test, expect } from '@playwright/test';
import { login } from './helpers';

test('career plan renders actual demand shares, horizon controls and mobile layout', async ({ page }) => {
  await login(page, 'amina.student@demo.stageflow.dev');
  await page.goto('/student/insights');
  const panel = page.locator('section.copilot');
  await expect(panel).toBeVisible();
  const horizons = panel.locator('.copilot-controls button');
  await expect(horizons).toHaveCount(4);
  for (const [i, max] of [2, 4, 8, 12].entries()) {
    await horizons.nth(i).click();
    await expect(horizons.nth(i)).toHaveAttribute('aria-pressed', 'true');
    const meters = panel.locator('progress');
    await expect(meters.first()).toBeVisible();
    expect(await meters.count()).toBeLessThanOrEqual(max);
    for (const meter of await meters.all()) {
      const values = await meter.evaluate((el: HTMLProgressElement) => ({value: el.value, max: el.max}));
      expect(values.value).toBeGreaterThan(0);
      expect(values.value).toBeLessThanOrEqual(values.max);
      await expect(meter).toHaveAttribute('aria-label', /%|٪/);
    }
  }
  await page.setViewportSize({ width: 390, height: 844 });
  await expect(panel).toBeVisible();
  expect(await panel.evaluate(el => el.scrollWidth <= el.clientWidth + 1)).toBeTruthy();
});
