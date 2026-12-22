import { expect, test } from '@playwright/test';
import { login } from './helpers';

test('career insights exposes advisory status, selectable planning horizon and a mobile layout', async ({ page }) => {
  await login(page, 'amina.student@demo.stageflow.dev');
  await page.goto('/student/insights');
  const copilot = page.locator('section.copilot');
  await expect(copilot).toBeVisible();
  await expect(copilot).toContainText('not a hiring prediction');
  const horizon = copilot.getByRole('button', { name: '8 weeks', exact: true });
  await horizon.click();
  await expect(horizon).toHaveAttribute('aria-pressed', 'true');
  await page.setViewportSize({ width: 390, height: 844 });
  await page.emulateMedia({ reducedMotion: 'reduce' });
  await expect(copilot).toBeVisible();
  console.log('OVERFLOW DEBUG', await page.evaluate(() =>
  [...document.querySelectorAll('body *')]
    .map(el => ({
      tag: el.tagName,
      class: el.className?.toString(),
      right: Math.round(el.getBoundingClientRect().right),
      width: Math.round(el.getBoundingClientRect().width)
    }))
    .filter(el => el.right > window.innerWidth + 1)
    .slice(0, 20)
));
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth + 1)).toBeTruthy();
});
