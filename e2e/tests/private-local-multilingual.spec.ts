import { test, expect } from '@playwright/test';
// Only on the isolated private stack. No real account or password is needed or stored.
test.skip(process.env['SF_PRIVATE_E2E'] !== '1', 'Private stack opt-in');
const locales = { en: 'Log in to StageFlow', fr: 'Se connecter à StageFlow', ar: 'تسجيل الدخول إلى StageFlow', es: 'Iniciar sesión en StageFlow' } as const;
for (const lang of ['en','fr','ar','es'] as const) {
  test(`private public pages and login ${lang}`, async ({page}, info) => {
    test.setTimeout(180000);
    const meta = await page.request.get('/api/v1/meta');
    expect(meta.ok()).toBeTruthy();
    expect((await meta.json()).demoMode).toBe(false);
    await page.addInitScript(l => localStorage.setItem('sf-lang', l), lang);
    for (const viewport of [{width:1440,height:900},{width:390,height:844}]) {
      await page.setViewportSize(viewport);
      for (const path of ['/', '/internships', '/companies', '/how-it-works', '/privacy', '/terms', '/login', '/register', '/forgot-password']) {
        await page.goto(path);
        await expect(page.locator('html')).toHaveAttribute('lang', lang);
        await expect(page.locator('html')).toHaveAttribute('dir', lang === 'ar' ? 'rtl' : 'ltr');
        await expect(page.locator('main')).toBeVisible();
        await expect(page.locator('.demo-banner')).toHaveCount(0);
        await expect(page.locator('body')).not.toContainText('StageFlow2026');
        if (path === '/login' && locales[lang]) await expect(page.getByRole('heading',{name:locales[lang]})).toBeVisible();
        await page.screenshot({path: info.outputPath(`${lang}-${viewport.width}-${path.replaceAll('/','_') || 'home'}.png`),fullPage:true});
      }
    }
  });
}
test('anonymous cannot access privileged data', async ({request}) => {
  for (const path of ['/api/v1/admin/dashboard','/api/v1/recruiter/dashboard','/api/v1/me/dashboard']) {
    const r = await request.get(path);
    expect([401,403]).toContain(r.status());
  }
});
