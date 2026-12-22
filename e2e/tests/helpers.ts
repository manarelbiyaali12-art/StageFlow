import { Page, expect } from '@playwright/test';

export const PASSWORD = 'StageFlow2026';
export const MAILPIT = process.env['MAILPIT_URL'] ?? 'http://localhost:8025';

export async function login(page: Page, email: string, password = PASSWORD): Promise<void> {
  await page.goto('/login');
  await page.fill('#email', email);
  await page.fill('#password', password);
  await page.click('button[type=submit]');
  await expect(page).not.toHaveURL(/\/login/);
}

/** Reads the latest e-mail sent to `to` from Mailpit's REST API and returns the link containing `path`. */
export async function mailLink(to: string, path: string): Promise<string> {
  for (let i = 0; i < 30; i++) {
    const res = await fetch(`${MAILPIT}/api/v1/search?query=${encodeURIComponent('to:' + to)}`);
    const json = (await res.json()) as { messages?: { ID: string }[] };
    if (json.messages?.length) {
      const msg = (await (await fetch(`${MAILPIT}/api/v1/message/${json.messages[0].ID}`)).json()) as { Text: string };
      const m = msg.Text.match(new RegExp(`https?://[^\\s]*(/${path}\\?token=[A-Za-z0-9_-]+)`));
      if (m) return m[1];
    }
    await new Promise((r) => setTimeout(r, 1000));
  }
  throw new Error(`No ${path} e-mail for ${to}`);
}

export function uniqueEmail(prefix: string): string {
  return `${prefix}.${Date.now()}.${Math.floor(Math.random() * 1e4)}@e2e.stageflow.dev`;
}
