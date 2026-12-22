import { test, expect } from '@playwright/test';

for (const width of [320, 375, 768, 1440]) {
  test(`landing fits ${width}px with reduced motion`, async ({ page }) => {
    await page.setViewportSize({ width, height: 900 });
    await page.emulateMedia({ reducedMotion: 'reduce' });
    await page.goto('/');
    await expect(page.locator('sf-landing h1')).toBeVisible();
    await expect(page.locator('sf-landing form[role="search"] input').first()).toBeVisible();
    const overflow = await page.evaluate(() => document.documentElement.scrollWidth > innerWidth + 1);
    expect(overflow, 'document horizontal overflow').toBe(false);
    const search = page.locator('sf-landing form[role="search"] input').first();
    await search.focus();
    await expect(search).toBeFocused();
  });
}
