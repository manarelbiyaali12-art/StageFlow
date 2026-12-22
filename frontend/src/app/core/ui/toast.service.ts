import { translate } from '../../i18n/i18n';
import { Injectable, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { ProblemDetail } from '../api/models';

export type ToastKind = 'success' | 'error' | 'info';
export interface Toast { id: number; kind: ToastKind; title: string; message?: string; }

@Injectable({ providedIn: 'root' })
export class ToastService {
  readonly toasts = signal<Toast[]>([]);
  private seq = 0;

  success(title: string, message?: string): void { this.push('success', title, message); }
  info(title: string, message?: string): void { this.push('info', title, message); }
  error(title: string, message?: string): void { this.push('error', title, message, 6000); }

  /** Reads the backend's Problem Details to show a human message. */
  fromHttp(err: unknown, fallback = translate('common.error.title')): void {
    if (err instanceof HttpErrorResponse) {
      const p = err.error as ProblemDetail | null;
      if (err.status === 0) return this.error(translate('common.error.title'), translate('common.error.network'));
      const fieldErrors = p?.errors ? Object.entries(p.errors).map(([k, v]) => `${k}: ${v}`).join(' · ') : undefined;
      return this.error(p?.detail ?? fallback, fieldErrors);
    }
    this.error(fallback);
  }

  dismiss(id: number): void { this.toasts.update((list) => list.filter((t) => t.id !== id)); }

  private push(kind: ToastKind, title: string, message?: string, ttl = 4000): void {
    const id = ++this.seq;
    this.toasts.update((list) => [...list.slice(-3), { id, kind, title, message }]);
    setTimeout(() => this.dismiss(id), ttl);
  }
}
