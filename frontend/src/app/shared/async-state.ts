import { DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { HttpErrorResponse } from '@angular/common/http';
import { Observable } from 'rxjs';
import { translate } from '../i18n/i18n';

/**
 * Small, explicit loading/error/data state for a page (a lightweight alternative to a global store).
 *   protected readonly dashboard = loadState(() => this.api.dashboard());
 *   template: @if (dashboard.loading()) … @else if (dashboard.error()) <sf-error-state (retry)="dashboard.reload()"/> …
 * Must be created in an injection context (field initializer): the request is cancelled if the component is destroyed.
 */
export interface LoadState<T> {
  readonly data: () => T | null;
  readonly loading: () => boolean;
  readonly error: () => string | null;
  reload(): void;
  set(value: T): void;
}

export function loadState<T>(request: () => Observable<T>, opts: { immediate?: boolean } = {}): LoadState<T> {
  const destroyRef = inject(DestroyRef);
  const data = signal<T | null>(null);
  const loading = signal(false);
  const error = signal<string | null>(null);
  const reload = () => {
    loading.set(true);
    error.set(null);
    request().pipe(takeUntilDestroyed(destroyRef)).subscribe({
      next: (v) => { data.set(v); loading.set(false); },
      error: (e: unknown) => { loading.set(false); error.set(messageOf(e)); },
    });
  };
  if (opts.immediate !== false) reload();
  return { data: data.asReadonly(), loading: loading.asReadonly(), error: error.asReadonly(), reload, set: (v) => data.set(v) };
}

export function messageOf(e: unknown): string {
  if (e instanceof HttpErrorResponse) {
    if (e.status === 0) return translate('common.error.network');
    const detail = (e.error as { detail?: string } | null)?.detail;
    if (detail) return detail;
  }
  return translate('common.error.title');
}
