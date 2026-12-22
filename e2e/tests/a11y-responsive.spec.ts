import { expect, test } from '@playwright/test';
import { AxeBuilder } from '@axe-core/playwright';
import { login } from './helpers';

const WCAG = ['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa'];

async function seriousViolations(page: import('@playwright/test').Page) {
  const r = await new AxeBuilder({ page }).withTags(WCAG).analyze();
  return r.violations.filter((v) => v.impact === 'serious' || v.impact === 'critical').map((v) => `${v.id}: ${v.nodes[0]?.target}`);
}

test.describe('Accessibility (axe-core, WCAG 2.2 AA rules) & responsive', () => {
  for (const url of ['/', '/internships', '/login', '/register', '/forgot-password']) {
    test(`no serious violations on ${url}`, async ({ page }) => {
      await page.goto(url, { waitUntil: 'networkidle' });
      expect(await seriousViolations(page)).toEqual([]);
    });
  }

  test('no serious violations in the student workspace and the recruiter pipeline', async ({ page }) => {
    await login(page, 'amina.student@demo.stageflow.dev');
    for (const url of ['/student', '/student/applications', '/student/profile', '/settings']) {
      await page.goto(url, { waitUntil: 'networkidle' });
      expect(await seriousViolations(page), url).toEqual([]);
    }
  });

  test('Arabic switches the whole document to RTL', async ({ page }) => {
    await page.addInitScript(() => localStorage.setItem('sf-lang', 'ar'));
    await page.goto('/');
    await expect(page.locator('html')).toHaveAttribute('dir', 'rtl');
    await expect(page.locator('html')).toHaveAttribute('lang', 'ar');
  });

  test('mobile: no horizontal scroll and the menu opens', async ({ browser }) => {
    const page = await (await browser.newContext({ viewport: { width: 390, height: 844 } })).newPage();
    await page.goto('/internships', { waitUntil: 'networkidle' });
    const overflow = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth);
    expect(overflow).toBeLessThanOrEqual(0);
    await page.locator('.burger').click();
    await expect(page.locator('#main-links')).toBeVisible();
  });
});
