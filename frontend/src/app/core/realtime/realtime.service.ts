import { HttpClient } from '@angular/common/http';
import { Injectable, NgZone, inject, signal } from '@angular/core';
import { Subject } from 'rxjs';
import { NotificationDto } from '../api/models';

export interface RealtimeMessage {
  conversationId: number; messageId: number; senderId: number; senderName: string; body: string; sentAt: string;
}
export type RealtimeStatus = 'off' | 'connecting' | 'live' | 'retrying';

/**
 * Server-Sent Events client (GET /api/v1/stream). EventSource sends the HttpOnly session cookie
 * automatically (same origin), so no token ever appears in a URL.
 *
 * Reconnection: the browser retries by itself after network drops. If the server answers an error
 * status (e.g. 401 after the access token expired), EventSource stops; we then make one normal
 * HttpClient call (which lets the interceptor refresh the session) and reconnect with exponential backoff.
 * Fallback: NotificationsStore keeps a slow poll, so nothing is lost if SSE is blocked by a proxy.
 */
@Injectable({ providedIn: 'root' })
export class RealtimeService {
  private readonly http = inject(HttpClient);
  private readonly zone = inject(NgZone);
  private source: EventSource | null = null;
  private retryDelay = 2000;
  private retryTimer: ReturnType<typeof setTimeout> | null = null;
  private wanted = false;

  readonly status = signal<RealtimeStatus>('off');
  readonly notifications$ = new Subject<NotificationDto>();
  readonly unreadCount$ = new Subject<number>();
  readonly messages$ = new Subject<RealtimeMessage>();

  connect(): void {
    this.wanted = true;
    if (this.source || typeof EventSource === 'undefined') return;
    this.status.set('connecting');
    const es = new EventSource('/api/v1/stream');
    this.source = es;
    es.addEventListener('ready', () => { this.status.set('live'); this.retryDelay = 2000; });
    es.addEventListener('notification', (e) => this.emit(() => this.notifications$.next(parse<NotificationDto>(e))));
    es.addEventListener('unread-count', (e) => this.emit(() => this.unreadCount$.next(parse<{ count: number }>(e).count)));
    es.addEventListener('message', (e) => this.emit(() => this.messages$.next(parse<RealtimeMessage>(e))));
    es.onerror = () => {
      if (es.readyState === EventSource.CLOSED) this.scheduleReconnect();
      else this.status.set('retrying'); // the browser is already reconnecting
    };
  }

  disconnect(): void {
    this.wanted = false;
    if (this.retryTimer) clearTimeout(this.retryTimer);
    this.retryTimer = null;
    this.source?.close();
    this.source = null;
    this.status.set('off');
  }

  private scheduleReconnect(): void {
    this.source?.close();
    this.source = null;
    if (!this.wanted) return;
    this.status.set('retrying');
    const delay = this.retryDelay;
    this.retryDelay = Math.min(this.retryDelay * 2, 60_000);
    this.retryTimer = setTimeout(() => {
      // A regular authenticated call: if the access cookie expired, the interceptor refreshes it first.
      this.http.get<{ count: number }>('/api/v1/notifications/unread-count').subscribe({
        next: (r) => { this.unreadCount$.next(r.count); if (this.wanted) this.connect(); },
        error: () => { if (this.wanted) this.scheduleReconnect(); },
      });
    }, delay);
  }

  private emit(fn: () => void): void {
    this.zone.run(fn);
  }
}

function parse<T>(e: Event): T {
  return JSON.parse((e as MessageEvent<string>).data) as T;
}
