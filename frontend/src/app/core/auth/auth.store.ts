import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, catchError, defer, finalize, firstValueFrom, map, of, shareReplay, switchMap, tap } from 'rxjs';
import { Me, Role } from '../api/models';
import { NotificationsStore } from '../api/notifications.store';
import { RealtimeService } from '../realtime/realtime.service';
import { isProtectedUrl } from './session-policy';

export interface RegisterBody {
  email: string; password: string; fullName: string; accountType: 'STUDENT' | 'RECRUITER';
  companyName?: string; jobTitle?: string; invitationToken?: string;
}
/** localStorage key shared by all tabs: when the last successful refresh happened (ms since epoch). Not a secret. */
export const LAST_REFRESH_KEY = 'sf-last-refresh';
const REFRESH_LOCK = 'sf-refresh';

export interface RegisterResult { email: string; verificationRequired: boolean; }

/**
 * Session state as signals. The JWT itself is NEVER visible here: it lives in an HttpOnly cookie
 * set by the backend. The SPA only knows "who am I" (GET /auth/me). localStorage only holds a
 * non-sensitive hint ("sf-session" = "1") so anonymous visitors don't trigger useless refresh calls.
 */
@Injectable({ providedIn: 'root' })
export class AuthStore {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly notifications = inject(NotificationsStore);
  private readonly realtime = inject(RealtimeService);

  readonly user = signal<Me | null>(null);
  readonly ready = signal(false);
  /** True after a session was lost (not after a voluntary logout): guards show the "session expired" notice. */
  readonly sessionExpired = signal(false);
  readonly isAuthenticated = computed(() => this.user() !== null);
  readonly role = computed(() => this.user()?.role ?? null);
  readonly homeUrl = computed(() => homeFor(this.user()?.role));

  private refreshInFlight: Observable<Me> | null = null;
  /** Timestamp of the last successful refresh: requests sent before it can simply be replayed. */
  lastRefreshAt = 0;

  /** Called once by provideAppInitializer: primes the CSRF cookie, then restores the session if any. */
  init(): Promise<void> {
    return firstValueFrom(
      this.http.get<void>('/api/v1/auth/csrf').pipe(
        catchError(() => of(null)),
        switchMap(() => this.http.get<Me | null>('/api/v1/auth/me')),
        // null (204) = anonymous; a silent refresh is only attempted if this browser had a session before.
        switchMap((me) => (me || !this.hadSession() ? of(me) : this.silentRefresh())),
        catchError(() => (this.hadSession() ? this.silentRefresh() : of(null))),
        tap((me) => this.setUser(me)),
        catchError(() => of(null)),
        finalize(() => this.ready.set(true)),
        map(() => undefined),
      ),
    );
  }

  /** Startup refresh: if it fails, the session this browser had has expired (the guard then shows the notice). */
  private silentRefresh(): Observable<Me | null> {
    return this.refresh().pipe(
      catchError(() => {
        this.sessionExpired.set(true);
        return of(null);
      }),
    );
  }

  login(email: string, password: string, otp?: string): Observable<Me> {
    return this.http.post<Me>('/api/v1/auth/login', { email, password, otp: otp || undefined }).pipe(tap((me) => this.setUser(me)));
  }

  register(body: RegisterBody): Observable<RegisterResult> {
    return this.http.post<RegisterResult>('/api/v1/auth/register', body);
  }

  verifyEmail(token: string): Observable<Me> {
    return this.http.post<Me>('/api/v1/auth/verify-email', { token }).pipe(tap((me) => this.setUser(me)));
  }

  resendVerification(email: string): Observable<{ message: string }> {
    return this.http.post<{ message: string }>('/api/v1/auth/resend-verification', { email });
  }

  forgotPassword(email: string): Observable<{ message: string }> {
    return this.http.post<{ message: string }>('/api/v1/auth/forgot-password', { email });
  }

  resetPassword(token: string, newPassword: string): Observable<void> {
    return this.http.post<void>('/api/v1/auth/reset-password', { token, newPassword }).pipe(tap(() => this.setUser(null)));
  }

  /**
   * One shared refresh call even if many requests fail with 401 at the same time (shareReplay).
   * v1.1 fix: refresh() no longer clears the user on failure. Clearing it here made the later
   * sessionExpired() check `if (!this.user()) return` skip the redirect, so an expired user stayed on a dead page.
   * The caller decides what a failure means through handleSessionLost().
   */
  refresh(): Observable<Me> {
    if (!this.refreshInFlight) {
      this.refreshInFlight = this.refreshAcrossTabs().pipe(
        tap((me) => {
          this.lastRefreshAt = Date.now();
          this.setUser(me);
        }),
        finalize(() => (this.refreshInFlight = null)),
        shareReplay({ bufferSize: 1, refCount: false }),
      );
    }
    return this.refreshInFlight;
  }

  /**
   * Cross-tab serialisation (ADR-029): the refresh cookie is shared by every tab, so two tabs refreshing together make the
   * server rotate the same token twice. A Web Lock lets only one tab call the server at a time; a tab that waited for the lock
   * and sees that another tab refreshed in the meantime does NOT rotate again, it just reads the session the winner established.
   * Without the Web Locks API (old browsers) we fall back to a plain call: the server-side grace window still covers that case.
   */
  private refreshAcrossTabs(): Observable<Me> {
    const locks = typeof navigator !== 'undefined' ? navigator.locks : undefined;
    if (!locks) return this.callRefresh();
    const requestedAt = Date.now();
    return new Observable<Me>((subscriber) => {
      let closed = false;
      let release: (() => void) | null = null;
      let inner: { unsubscribe(): void } | null = null;
      void locks.request(REFRESH_LOCK, () => new Promise<void>((resolve) => {
        release = resolve;
        if (closed) { resolve(); return; }
        inner = this.refreshOrReuse(requestedAt).pipe(finalize(() => resolve())).subscribe(subscriber);
      }));
      return () => { closed = true; inner?.unsubscribe(); release?.(); };
    });
  }

  private refreshOrReuse(requestedAt: number): Observable<Me> {
    if (this.lastRefreshOfAnyTab() > requestedAt) {
      return this.http.get<Me | null>('/api/v1/auth/me').pipe(
        catchError(() => of(null)), // /me failed: treat like "no session seen", then really refresh (and let THAT error surface)
        switchMap((me) => (me ? of(me) : this.callRefresh())),
      );
    }
    return this.callRefresh();
  }

  private callRefresh(): Observable<Me> {
    return defer(() => this.http.post<Me>('/api/v1/auth/refresh', {})).pipe(
      tap(() => { try { localStorage.setItem(LAST_REFRESH_KEY, String(Date.now())); } catch { /* storage blocked: harmless */ } }),
    );
  }

  private lastRefreshOfAnyTab(): number {
    try { return Number(localStorage.getItem(LAST_REFRESH_KEY) ?? 0) || 0; } catch { return 0; }
  }

  reloadMe(): void {
    this.http.get<Me | null>('/api/v1/auth/me').subscribe({ next: (me) => this.user.set(me), error: () => {} });
  }

  logout(): void {
    this.http.post<void>('/api/v1/auth/logout', {}).pipe(catchError(() => of(null))).subscribe(() => {
      this.setUser(null);
      this.router.navigateByUrl('/');
    });
  }

  /**
   * The session is definitively gone (refresh failed). Always clears local state.
   * Redirects to /login (with the page to come back to) only if the user is on a protected page:
   * an anonymous visitor reading public offers is never redirected.
   * Returns true when a redirect happened.
   */
  handleSessionLost(): boolean {
    const hadUser = this.user() !== null || this.hadSession();
    if (hadUser) this.sessionExpired.set(true);
    this.setUser(null);
    const current = this.router.url;
    if (hadUser && isProtectedUrl(current)) {
      this.router.navigate(['/login'], { queryParams: { expired: 1, returnUrl: current } });
      return true;
    }
    return false;
  }

  hasRole(role: Role): boolean {
    return this.user()?.role === role;
  }

  private hadSession(): boolean {
    try { return localStorage.getItem('sf-session') === '1'; } catch { return false; }
  }

  private setUser(me: Me | null): void {
    this.user.set(me);
    if (me) this.sessionExpired.set(false);
    try { me ? localStorage.setItem('sf-session', '1') : localStorage.removeItem('sf-session'); } catch { /* private mode */ }
    if (me) {
      this.notifications.start();
      this.realtime.connect();
    } else {
      this.notifications.stop();
      this.realtime.disconnect();
    }
  }
}

export function homeFor(role?: Role | null): string {
  switch (role) {
    case 'STUDENT': return '/student';
    case 'RECRUITER': return '/recruiter';
    case 'ADMIN': return '/admin';
    default: return '/';
  }
}
