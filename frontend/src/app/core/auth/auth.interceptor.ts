import { HttpContextToken, HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, switchMap, tap, throwError } from 'rxjs';
import { AuthStore } from './auth.store';

/** Marks a request already replayed once: a second 401 is final (no refresh loop is possible). */
export const RETRIED = new HttpContextToken<boolean>(() => false);

/**
 * Functional interceptor. Every HttpClient request flows through here.
 * On a 401 from a non-auth endpoint:
 *  1. if a refresh already succeeded AFTER this request was sent -> just replay it (no extra refresh);
 *  2. otherwise refresh ONCE (shared by all concurrent 401s) and replay the request once;
 *  3. if the refresh fails -> handleSessionLost(): redirect to /login only on protected pages;
 *     on public pages the request is replayed anonymously (the server already cleared the dead cookies).
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthStore);
  const isAuthCall = req.url.includes('/api/v1/auth/');
  const sentAt = Date.now();

  return next(req).pipe(
    catchError((err: unknown) => {
      if (!(err instanceof HttpErrorResponse) || err.status !== 401 || isAuthCall || req.context.get(RETRIED)) {
        return throwError(() => err);
      }
      const retry = req.clone({ context: req.context.set(RETRIED, true) });
      if (auth.lastRefreshAt > sentAt) {
        return next(retry);
      }
      let refreshed = false;
      return auth.refresh().pipe(
        tap(() => (refreshed = true)),
        switchMap(() => next(retry)),
        catchError((e: unknown) => {
          if (refreshed) return throwError(() => e); // the replay itself failed: that error is final
          const redirected = auth.handleSessionLost();
          return redirected ? throwError(() => e) : next(retry);
        }),
      );
    }),
  );
};
