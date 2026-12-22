import { expect, test } from '@playwright/test';
import { login, mailLink, uniqueEmail } from './helpers';

test.describe('Account e-mails (real SMTP through Mailpit)', () => {
  test('sign-up, e-mail confirmation and automatic login', async ({ page }) => {
    const email = uniqueEmail('signup');
    await page.goto('/register');
    await page.fill('#fullName', 'E2E Student');
    await page.fill('#email', email);
    await page.fill('#password', 'Password12345');
    await page.check('input[formcontrolname=terms]');
    await page.click('button[type=submit]');
    await expect(page).toHaveURL(/check-email/);

    // cannot log in before confirming
    await page.goto('/login');
    await page.fill('#email', email);
    await page.fill('#password', 'Password12345');
    await page.click('button[type=submit]');
    await expect(page.getByRole('alert')).toContainText(/not confirmed/i);

    await page.goto(await mailLink(email, 'verify-email'));
    await expect(page).toHaveURL(/\/student\/onboarding/);
  });

  test('forgot password → reset → login with the new password; old link is single-use', async ({ page }) => {
    const email = uniqueEmail('reset');
    await page.goto('/register');
    await page.fill('#fullName', 'E2E Reset');
    await page.fill('#email', email);
    await page.fill('#password', 'Password12345');
    await page.check('input[formcontrolname=terms]');
    await page.click('button[type=submit]');
    await page.goto(await mailLink(email, 'verify-email'));
    await expect(page).toHaveURL(/\/student/);
    await page.context().clearCookies();
    await page.evaluate(() => localStorage.removeItem('sf-session'));

    await page.goto('/forgot-password');
    await page.fill('#f-email', email);
    await page.click('button[type=submit]');
    await expect(page.getByText(/on its way/i)).toBeVisible();
    const link = await mailLink(email, 'reset-password');
    await page.goto(link);
    await page.fill('#r-new', 'NewPassword987');
    await page.fill('#r-confirm', 'NewPassword987');
    await page.click('button[type=submit]');
    await expect(page).toHaveURL(/login\?reset=1/);
    await login(page, email, 'NewPassword987');

    await page.goto(link);
    await page.fill('#r-new', 'Another12345');
    await page.fill('#r-confirm', 'Another12345');
    await page.click('button[type=submit]');
    await expect(page.getByRole('alert')).toBeVisible();
  });
});
