import { test, expect } from '@playwright/test';

test('public landing distinguishes empty offers from loading', async ({page}) => {
  await page.route('**/api/v1/internships?**', route => route.fulfill({json: {content:[],page:0,size:6,totalElements:0,totalPages:0}}));
  await page.goto('/');
  await expect(page.getByText('No internships are available yet.', {exact:false})).toBeVisible();
});
test('search error has a working retry action', async ({page}) => {
  let failed = false;
  await page.route('**/api/v1/internships?**', route => {
    if (!failed) { failed = true; return route.fulfill({status:503,body:'unavailable'}); }
    return route.fulfill({json:{content:[],page:0,size:12,totalElements:0,totalPages:0}});
  });
  await page.goto('/internships');
  await expect(page.getByText('Search is temporarily unavailable.',{exact:false})).toBeVisible();
  await page.getByRole('button',{name:'Try again'}).click();
  await expect(page.getByText('No internship matches these filters')).toBeVisible();
});

test('landing search sends the keyword and city to the explorer URL', async ({page}) => {
  await page.addInitScript(() => localStorage.setItem('sf-lang', 'en'));
  await page.goto('/');
  await page.locator('input[name="q"]').fill('Angular');
  await page.locator('input[name="city"]').fill('Rabat');
  await page.locator('form.hero-search button[type="submit"]').click();
  await expect(page).toHaveURL(/\/internships\?/);
  const url = new URL(page.url());
  expect(url.searchParams.get('q')).toBe('Angular');
  expect(url.searchParams.get('city')).toBe('Rabat');
});

test('public Arabic landing localizes the matching explanation and city input', async ({page}) => {
  await page.addInitScript(() => localStorage.setItem('sf-lang', 'ar'));
  await page.goto('/');
  await expect(page.locator('html')).toHaveAttribute('dir', 'rtl');
  await expect(page.getByText('درجة توافق يمكنك فهمها')).toBeVisible();
  await expect(page.locator('input[name="city"]')).toHaveAttribute('aria-label', 'المدينة أو الموقع');
});
