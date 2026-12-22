import { inject } from '@angular/core';
import { toObservable } from '@angular/core/rxjs-interop';
import { CanActivateFn, Router, UrlTree } from '@angular/router';
import { filter, map, take } from 'rxjs';
import { Role } from '../api/models';
import { AuthStore } from './auth.store';

/**
 * Route guard = UX only (hides pages the user can't use).
 * Real security is enforced by Spring Security on every API call.
 */
/** /login?returnUrl=… plus expired=1 when a session was lost (so the login page explains why). */
function loginRedirect(router: Router, auth: AuthStore, returnUrl: string): UrlTree {
  return router.createUrlTree(['/login'], { queryParams: { ...(auth.sessionExpired() ? { expired: 1 } : {}), returnUrl } });
}

export function roleGuard(role: Role): CanActivateFn {
  return (_route, state) => {
    const auth = inject(AuthStore);
    const router = inject(Router);
    return toObservable(auth.ready).pipe(
      filter(Boolean),
      take(1),
      map(() => {
        const user = auth.user();
        if (!user) {
          return loginRedirect(router, auth, state.url);
        }
        if (user.role !== role) return router.createUrlTree(['/forbidden']);
        return true;
      }),
    );
  };
}

/** Any authenticated user (used by /settings). */
export const authGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthStore);
  const router = inject(Router);
  return toObservable(auth.ready).pipe(
    filter(Boolean),
    take(1),
    map(() => (auth.user() ? true : loginRedirect(router, auth, state.url))),
  );
};

/** Logged-in users visiting /login or /register are sent to their workspace. */
export const guestGuard: CanActivateFn = () => {
  const auth = inject(AuthStore);
  const router = inject(Router);
  return toObservable(auth.ready).pipe(
    filter(Boolean),
    take(1),
    map(() => (auth.user() ? router.createUrlTree([auth.homeUrl()]) : true)),
  );
};
