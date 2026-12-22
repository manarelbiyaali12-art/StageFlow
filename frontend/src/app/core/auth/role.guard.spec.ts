import { TestBed } from '@angular/core/testing';
import { Router, UrlTree, provideRouter, ActivatedRouteSnapshot, RouterStateSnapshot } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { firstValueFrom, isObservable, Observable } from 'rxjs';
import { authGuard, guestGuard, roleGuard } from './role.guard';
import { AuthStore } from './auth.store';
import { Me } from '../api/models';

const ME: Me = { id: 1, email: 'a@b.c', fullName: 'A B', role: 'STUDENT', onboardingComplete: true, emailVerified: true };

async function run(guard: ReturnType<typeof roleGuard>, url = '/student'): Promise<boolean | UrlTree> {
  const result = TestBed.runInInjectionContext(() => guard({} as ActivatedRouteSnapshot, { url } as RouterStateSnapshot));
  return isObservable(result) ? firstValueFrom(result as Observable<boolean | UrlTree>) : (result as boolean | UrlTree);
}

describe('route guards (UX only — the API enforces security)', () => {
  let auth: AuthStore;
  let router: Router;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
    auth = TestBed.inject(AuthStore);
    router = TestBed.inject(Router);
    auth.ready.set(true);
  });

  it('sends anonymous users to /login with the return URL', async () => {
    const r = await run(roleGuard('STUDENT'), '/student/saved');
    expect(router.serializeUrl(r as UrlTree)).toBe('/login?returnUrl=%2Fstudent%2Fsaved');
  });

  it('adds expired=1 when the session was lost (REGRESSION: expiry during app start-up)', async () => {
    auth.sessionExpired.set(true);
    const r = await run(roleGuard('STUDENT'), '/student/saved');
    expect(router.serializeUrl(r as UrlTree)).toBe('/login?expired=1&returnUrl=%2Fstudent%2Fsaved');
    expect(router.serializeUrl((await run(authGuard, '/settings')) as UrlTree)).toBe('/login?expired=1&returnUrl=%2Fsettings');
  });

  it('sends users with the wrong role to /forbidden', async () => {
    auth.user.set(ME);
    const r = await run(roleGuard('ADMIN'));
    expect(router.serializeUrl(r as UrlTree)).toBe('/forbidden');
  });

  it('lets the right role in', async () => {
    auth.user.set(ME);
    expect(await run(roleGuard('STUDENT'))).toBe(true);
    expect(await run(authGuard)).toBe(true);
  });

  it('waits for the session to be restored before deciding', async () => {
    auth.ready.set(false);
    const pending = run(roleGuard('STUDENT'));
    auth.user.set(ME);
    auth.ready.set(true);
    TestBed.tick();
    expect(await pending).toBe(true);
  });

  it('guestGuard redirects logged-in users to their workspace', async () => {
    auth.user.set(ME);
    const r = await run(guestGuard as ReturnType<typeof roleGuard>);
    expect(router.serializeUrl(r as UrlTree)).toBe('/student');
  });
});
