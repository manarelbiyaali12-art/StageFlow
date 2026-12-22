import { HttpClient, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { switchMap } from 'rxjs';

const SAFE = ['GET', 'HEAD', 'OPTIONS'];

export function readCookie(name: string): string | null {
  const m = document.cookie.match(new RegExp('(?:^|; )' + name + '=([^;]*)'));
  return m ? decodeURIComponent(m[1]) : null;
}

/**
 * v1.1 fix: if the XSRF-TOKEN cookie disappeared (cookies cleared, browser restart with session cookies dropped…),
 * every POST/PUT/PATCH/DELETE — including /auth/refresh and /auth/login — was rejected with 403 until a full reload.
 * Before a mutating API call without the cookie, we fetch a fresh one (GET /auth/csrf) and set the header explicitly.
 */
export const csrfInterceptor: HttpInterceptorFn = (req, next) => {
  if (SAFE.includes(req.method) || !req.url.startsWith('/api/') || readCookie('XSRF-TOKEN')) {
    return next(req);
  }
  const http = inject(HttpClient);
  return http.get<void>('/api/v1/auth/csrf').pipe(
    switchMap(() => {
      const token = readCookie('XSRF-TOKEN');
      return next(token ? req.clone({ setHeaders: { 'X-XSRF-TOKEN': token } }) : req);
    }),
  );
};
