import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { Component } from '@angular/core';
import { authInterceptor } from './auth.interceptor';
import { AuthStore } from './auth.store';
import { NotificationsStore } from '../api/notifications.store';
import { Me } from '../api/models';

@Component({ template: '' })
class Blank {}

const ME: Me = { id: 1, email: 'a@b.c', fullName: 'A B', role: 'STUDENT', onboardingComplete: true, emailVerified: true };

/**
 * Regression tests for the v1.0 session bug: refresh() cleared the user, so sessionExpired() (which checked the user)
 * never redirected. They also check: one refresh for concurrent 401s, no refresh loop, no redirect on public pages.
 */
describe('authInterceptor & session handling', () => {
  let http: HttpClient;
  let ctrl: HttpTestingController;
  let auth: AuthStore;
  let router: Router;

  beforeEach(async () => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([{ path: 'student/applications', component: Blank }, { path: 'internships', component: Blank }, { path: 'login', component: Blank }]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    ctrl = TestBed.inject(HttpTestingController);
    auth = TestBed.inject(AuthStore);
    router = TestBed.inject(Router);
  });

  afterEach(() => {
    ctrl.match((r) => r.url.includes('/notifications/')).forEach((r) => r.flush({ count: 0 }));
    TestBed.inject(NotificationsStore).stop();
    ctrl.verify();
  });

  it('refreshes the session once on 401 and replays the request', () => {
    let body: unknown;
    http.get('/api/v1/me/profile').subscribe((r) => (body = r));
    ctrl.expectOne('/api/v1/me/profile').flush(null, { status: 401, statusText: 'Unauthorized' });
    ctrl.expectOne('/api/v1/auth/refresh').flush(ME);
    ctrl.expectOne('/api/v1/me/profile').flush({ ok: true });
    expect(body).toEqual({ ok: true });
    expect(auth.user()?.email).toBe('a@b.c');
  });

  it('shares ONE refresh between concurrent 401s', () => {
    const results: unknown[] = [];
    http.get('/api/v1/me/a').subscribe((r) => results.push(r));
    http.get('/api/v1/me/b').subscribe((r) => results.push(r));
    ctrl.expectOne('/api/v1/me/a').flush(null, { status: 401, statusText: 'Unauthorized' });
    ctrl.expectOne('/api/v1/me/b').flush(null, { status: 401, statusText: 'Unauthorized' });
    const refreshes = ctrl.match('/api/v1/auth/refresh');
    expect(refreshes.length).toBe(1);
    refreshes[0].flush(ME);
    ctrl.expectOne('/api/v1/me/a').flush('A');
    ctrl.expectOne('/api/v1/me/b').flush('B');
    expect(results.sort()).toEqual(['A', 'B']);
  });

  it('never loops: a second 401 after the replay is final', () => {
    let status = 0;
    http.get('/api/v1/me/profile').subscribe({ error: (e) => (status = e.status) });
    ctrl.expectOne('/api/v1/me/profile').flush(null, { status: 401, statusText: 'Unauthorized' });
    ctrl.expectOne('/api/v1/auth/refresh').flush(ME);
    ctrl.expectOne('/api/v1/me/profile').flush(null, { status: 401, statusText: 'Unauthorized' });
    ctrl.expectNone('/api/v1/auth/refresh');
    expect(status).toBe(401);
  });

  it('does not try to refresh when an auth endpoint itself fails', () => {
    let status = 0;
    http.post('/api/v1/auth/login', {}).subscribe({ error: (e) => (status = e.status) });
    ctrl.expectOne('/api/v1/auth/login').flush(null, { status: 401, statusText: 'Unauthorized' });
    ctrl.expectNone('/api/v1/auth/refresh');
    expect(status).toBe(401);
  });

  it('REGRESSION: an expired session on a protected page redirects to /login with the return URL', async () => {
    auth.user.set(ME);
    await router.navigateByUrl('/student/applications');
    http.get('/api/v1/me/applications').subscribe({ error: () => {} });
    ctrl.expectOne('/api/v1/me/applications').flush(null, { status: 401, statusText: 'Unauthorized' });
    ctrl.expectOne('/api/v1/auth/refresh').flush(null, { status: 401, statusText: 'Unauthorized' });
    await new Promise((r) => setTimeout(r));
    expect(auth.user()).toBeNull();
    expect(router.url).toBe('/login?expired=1&returnUrl=%2Fstudent%2Fapplications');
  });

  it('an anonymous visitor on a public page is never redirected; the request is replayed anonymously', async () => {
    await router.navigateByUrl('/internships');
    let body: unknown;
    http.get('/api/v1/internships').subscribe((r) => (body = r));
    ctrl.expectOne('/api/v1/internships').flush(null, { status: 401, statusText: 'Unauthorized' }); // stale cookie
    ctrl.expectOne('/api/v1/auth/refresh').flush(null, { status: 401, statusText: 'Unauthorized' });
    ctrl.expectOne('/api/v1/internships').flush({ content: [] });
    await new Promise((r) => setTimeout(r));
    expect(body).toEqual({ content: [] });
    expect(router.url).toBe('/internships');
  });

  it('never stores tokens in localStorage (only a non-sensitive session hint)', () => {
    http.post('/api/v1/auth/login', {}).subscribe();
    auth.login('a@b.c', 'x').subscribe();
    ctrl.match('/api/v1/auth/login').forEach((r) => r.flush(ME));
    const stored = Object.keys(localStorage).map((k) => `${k}=${localStorage.getItem(k)}`).join(';');
    expect(stored).toBe('sf-session=1');
  });
});
