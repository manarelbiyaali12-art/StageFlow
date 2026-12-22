import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { csrfInterceptor } from './csrf.interceptor';

describe('csrfInterceptor (regression: lost XSRF cookie)', () => {
  let http: HttpClient;
  let ctrl: HttpTestingController;

  beforeEach(() => {
    document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/';
    TestBed.configureTestingModule({ providers: [provideHttpClient(withInterceptors([csrfInterceptor])), provideHttpClientTesting()] });
    http = TestBed.inject(HttpClient);
    ctrl = TestBed.inject(HttpTestingController);
  });

  afterEach(() => ctrl.verify());

  it('fetches a CSRF token before a mutating call when the cookie is missing, then sends the header', () => {
    http.post('/api/v1/auth/login', {}).subscribe();
    const prime = ctrl.expectOne('/api/v1/auth/csrf');
    document.cookie = 'XSRF-TOKEN=abc123; path=/'; // what the server's Set-Cookie does
    prime.flush(null);
    const login = ctrl.expectOne('/api/v1/auth/login');
    expect(login.request.headers.get('X-XSRF-TOKEN')).toBe('abc123');
    login.flush({});
  });

  it('does nothing for GET requests or when the cookie exists', () => {
    http.get('/api/v1/internships').subscribe();
    ctrl.expectOne('/api/v1/internships').flush({});
    document.cookie = 'XSRF-TOKEN=present; path=/';
    http.post('/api/v1/auth/login', {}).subscribe();
    ctrl.expectNone('/api/v1/auth/csrf');
    ctrl.expectOne('/api/v1/auth/login').flush({});
  });
});
