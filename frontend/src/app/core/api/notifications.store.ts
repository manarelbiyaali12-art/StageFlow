import { HttpClient } from '@angular/common/http';
import { DestroyRef, Injectable, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NotificationDto, Page } from './models';
import { RealtimeService } from '../realtime/realtime.service';

/**
 * Notifications are persisted in MySQL (source of truth). Since v1.1 new ones arrive in real time over SSE;
 * a slow poll (every 60 s) remains as a safety net if the stream is blocked by a proxy or the network.
 */
@Injectable({ providedIn: 'root' })
export class NotificationsStore {
  private readonly http = inject(HttpClient);
  private readonly realtime = inject(RealtimeService);
  readonly unread = signal(0);
  readonly items = signal<NotificationDto[]>([]);
  readonly loading = signal(false);
  private timer: ReturnType<typeof setInterval> | null = null;

  constructor() {
    // Root singleton: these subscriptions live as long as the app (destroyRef of the root injector).
    const destroyRef = inject(DestroyRef);
    this.realtime.unreadCount$.pipe(takeUntilDestroyed(destroyRef)).subscribe((c) => this.unread.set(c));
    this.realtime.notifications$.pipe(takeUntilDestroyed(destroyRef)).subscribe((n) => {
      this.items.update((list) => (list.length ? [n, ...list].slice(0, 20) : list));
    });
  }

  start(): void {
    this.refreshCount();
    if (!this.timer) this.timer = setInterval(() => this.refreshCount(), 60_000);
  }

  stop(): void {
    if (this.timer) clearInterval(this.timer);
    this.timer = null;
    this.unread.set(0);
    this.items.set([]);
  }

  refreshCount(): void {
    this.http.get<{ count: number }>('/api/v1/notifications/unread-count').subscribe({ next: (r) => this.unread.set(r.count), error: () => {} });
  }

  loadList(): void {
    this.loading.set(true);
    this.http.get<Page<NotificationDto>>('/api/v1/notifications', { params: { size: 20 } }).subscribe({
      next: (p) => { this.items.set(p.content); this.loading.set(false); },
      error: () => this.loading.set(false),
    });
  }

  markRead(n: NotificationDto): void {
    if (n.readAt) return;
    this.http.post<void>(`/api/v1/notifications/${n.id}/read`, {}).subscribe(() => {
      this.items.update((list) => list.map((x) => (x.id === n.id ? { ...x, readAt: new Date().toISOString() } : x)));
      this.unread.update((c) => Math.max(0, c - 1));
    });
  }

  markAllRead(): void {
    this.http.post<void>('/api/v1/notifications/read-all', {}).subscribe(() => {
      const now = new Date().toISOString();
      this.items.update((list) => list.map((x) => ({ ...x, readAt: x.readAt ?? now })));
      this.unread.set(0);
    });
  }
}
