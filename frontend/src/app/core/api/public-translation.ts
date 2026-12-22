import { HttpClient } from '@angular/common/http';
import { effect, inject, signal } from '@angular/core';
import { Observable, Subscription, finalize } from 'rxjs';
import { I18nService } from '../../i18n/i18n';

// Two requests at a time per browser, to avoid saturating the local model.
const queue: (() => void)[] = [];
let active = 0;
function pump(): void {
  while (active < 2 && queue.length) queue.shift()!();
}
function scheduled<T>(request: () => Observable<T>): Observable<T> {
  return new Observable<T>(subscriber => {
    let inner: Subscription | undefined;
    const run = () => {
      if (subscriber.closed) return;
      active++;
      inner = request().pipe(finalize(() => { active--; pump(); })).subscribe({
        next: value => subscriber.next(value),
        error: error => subscriber.error(error),
        complete: () => subscriber.complete(),
      });
    };
    queue.push(run); pump();
    return () => {
      const index = queue.indexOf(run);
      if (index >= 0) queue.splice(index, 1);
      inner?.unsubscribe();
    };
  });
}
interface TranslationResponse { status: 'translated' | 'disabled' | 'original' | 'unavailable' | 'unsupported'; fields: Record<string, string>; }
/** Component-scoped request. Original content is never changed and can be displayed at any time. */
export function publicTranslation(path: () => string | null) {
  const http = inject(HttpClient); const locale = inject(I18nService);
  const result = signal<TranslationResponse | null>(null);
  const original = signal(false);
  const pending = signal(false);
  effect(onCleanup => {
    const url = path(); const lang = locale.lang;
    result.set(null); original.set(false); pending.set(false);
    if (!url) return;
    pending.set(true);
    const subscription = scheduled(() => http.get<TranslationResponse>(url, { params: { lang } })).subscribe({
      next: r => { result.set(r); pending.set(false); },
      error: () => { result.set({status: 'unavailable', fields: {}}); pending.set(false); },
    });
    onCleanup(() => subscription.unsubscribe());
  });
  return {
    pending, result, original,
    toggle: () => original.update(v => !v),
    text: (key: string, source: string | null | undefined): string => {
      const r = result();
      return (!original() && r?.status === 'translated' ? r.fields[key] : undefined) ?? source ?? '';
    },
  };
}
