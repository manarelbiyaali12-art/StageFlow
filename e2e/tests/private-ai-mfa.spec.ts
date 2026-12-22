import { test, expect } from '@playwright/test';
import { createHmac } from 'node:crypto';
import { login } from './helpers';
const enabled = process.env['E2E_PRIVATE_AI_MFA'] === '1';
// RFC test key: isolated ephemeral CI fixture only. Never use in production.
const key = Buffer.from('12345678901234567890');
function otp() {
  const counter = Buffer.alloc(8); counter.writeBigUInt64BE(BigInt(Math.floor(Date.now()/30000)));
  const h = createHmac('sha1',key).update(counter).digest();
  return ((h.readUInt32BE(h[h.length-1]&15)&0x7fffffff)%1000000).toString().padStart(6,'0');
}
test.describe('Private NLP and operator MFA', () => {
  test.skip(!enabled, 'Requires isolated AI and MFA compose overlays');
  test('password alone cannot create an admin session; TOTP works and cannot be replayed', async ({page, browser}) => {
    await page.goto('/login');
    await page.fill('#email','admin@demo.stageflow.dev'); await page.fill('#password','StageFlow2026');
    await page.click('button[type=submit]'); await expect(page.locator('#otp')).toBeVisible();
    const before = await page.request.get('/api/v1/admin/matching'); expect([401,403]).toContain(before.status());
    const code=otp(); await page.fill('#otp',code); await page.click('button[type=submit]'); await expect(page).toHaveURL(/\/admin/);
    const me=await page.request.get('/api/v1/auth/me'); expect((await me.json()).role).toBe('ADMIN');
    const second=await browser.newContext();
    try {
      const other=await second.newPage();await other.goto('/login');await other.fill('#email','admin@demo.stageflow.dev');await other.fill('#password','StageFlow2026');await other.click('button[type=submit]');await expect(other.locator('#otp')).toBeVisible();await other.fill('#otp',code);
      const response=other.waitForResponse(r=>r.url().endsWith('/api/v1/auth/login') && r.request().method()==='POST');await other.click('button[type=submit]');expect((await response).status()).toBe(401);
      await expect(other).toHaveURL(/\/login/);
    } finally {await second.close();}
  });
  test('student sees the Python engine through Spring API and UI',async({page})=>{
    await login(page,'amina.student@demo.stageflow.dev');
    const r=await page.request.get('/api/v1/me/matches/12');expect(r.status()).toBe(200);const body=await r.json();expect(body.engine).toBe('python-concepts-v1');
    await page.goto('/internships/12');await expect(page.locator('sf-match-panel')).toContainText('Python multilingual concept similarity');
  });
});
