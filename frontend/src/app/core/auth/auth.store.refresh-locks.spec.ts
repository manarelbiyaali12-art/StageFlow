import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { Me } from '../api/models';
import { NotificationsStore } from '../api/notifications.store';
import { AuthStore, LAST_REFRESH_KEY } from './auth.store';

const ME: Me = { id: 1, email: 'a@b.c', fullName: 'A B', role: 'STUDENT', onboardingComplete: true, emailVerified: true };

/** Fake Web Locks: runs the callback immediately (a tab that finally got the lock) and records the lock name. */
function installLocks(): { names: string[]; restore: () => void } {
  const names: string[] = [];
  const original = Object.getOwnPropertyDescriptor(navigator, 'locks');
  Object.defineProperty(navigator, 'locks', {
    configurable: true,
    value: { request: (name: string, cb: () => Promise<void>) => { names.push(name); return cb(); } },
  });
  return { names, restore: () => original ? Object.defineProperty(navigator, 'locks', original) : delete (navigator as unknown as Record<string, unknown>)['locks'] };
}

describe('AuthStore.refresh across tabs (Web Locks)', () => {
  let ctrl: HttpTestingController;
  let auth: AuthStore;
  let locks: ReturnType<typeof installLocks>;

  beforeEach(() => {
    localStorage.clear();
    locks = installLocks();
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
    ctrl = TestBed.inject(HttpTestingController);
    auth = TestBed.inject(AuthStore);
  });

  afterEach(() => {
    ctrl.match((r) => r.url.includes('/notifications/')).forEach((r) => r.flush({ count: 0 }));
    TestBed.inject(NotificationsStore).stop();
    ctrl.verify();
    locks.restore();
  });

  it('takes the "sf-refresh" lock and rotates once when no other tab refreshed meanwhile', () => {
    auth.refresh().subscribe();
    expect(locks.names).toEqual(['sf-refresh']);
    ctrl.expectOne('/api/v1/auth/refresh').flush(ME);
    expect(Number(localStorage.getItem(LAST_REFRESH_KEY))).toBeGreaterThan(0);
  });

  it('does NOT rotate again when another tab refreshed while we waited: it reads the session instead', () => {
    localStorage.setItem(LAST_REFRESH_KEY, String(Date.now() + 60_000)); // "another tab refreshed after we asked"
    let got: Me | undefined;
    auth.refresh().subscribe((me) => (got = me));
    ctrl.expectNone('/api/v1/auth/refresh');
    ctrl.expectOne('/api/v1/auth/me').flush(ME);
    expect(got).toEqual(ME);
  });

  it('falls back to a real refresh if that other tab turns out to have lost the session (/me = 204)', () => {
    localStorage.setItem(LAST_REFRESH_KEY, String(Date.now() + 60_000));
    auth.refresh().subscribe({ error: () => undefined });
    ctrl.expectOne('/api/v1/auth/me').flush(null, { status: 204, statusText: 'No Content' });
    ctrl.expectOne('/api/v1/auth/refresh').flush(null, { status: 401, statusText: 'Unauthorized' });
  });

  it('still shares ONE refresh between concurrent callers of the same tab', () => {
    auth.refresh().subscribe();
    auth.refresh().subscribe();
    const calls = ctrl.match('/api/v1/auth/refresh');
    expect(calls.length).toBe(1);
    calls[0].flush(ME);
  });
});
