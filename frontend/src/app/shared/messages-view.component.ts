import { I18nService, TranslatePipe } from '../i18n/i18n';
import { Component, ElementRef, Injector, afterNextRender, effect, inject, input, signal, viewChild } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { RealtimeService } from '../core/realtime/realtime.service';
import { AuthStore } from '../core/auth/auth.store';
import { map } from 'rxjs';
import { LucideDynamicIcon } from '@lucide/angular';
import { MessagingApi } from '../core/api/messaging.api';
import { ConversationSummary, ThreadDto } from '../core/api/models';
import { ToastService } from '../core/ui/toast.service';
import { AvatarComponent } from './avatar.component';
import { EmptyStateComponent } from './empty-state.component';
import { SkeletonComponent } from './skeleton.component';
import { TimeAgoPipe } from './time-ago.pipe';

/**
 * Messaging Center shared by students and recruiters.
 * Conversations are scoped to an application, so only the candidate and the
 * offer's recruiters can ever read them (checked by the backend).
 */
@Component({
  selector: 'sf-messages-view',
  imports: [TranslatePipe, FormsModule, RouterLink, DatePipe, LucideDynamicIcon, AvatarComponent, EmptyStateComponent, SkeletonComponent, TimeAgoPipe],
  templateUrl: './messages-view.component.html',
  styleUrl: './messages-view.component.scss',
})
export class MessagesViewComponent {
  protected readonly locale = inject(I18nService);
  private readonly injector = inject(Injector);
  private readonly api = inject(MessagingApi);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);
  private readonly realtime = inject(RealtimeService);
  private readonly auth = inject(AuthStore);
  readonly base = input.required<string>();

  protected readonly conversations = signal<ConversationSummary[]>([]);
  protected readonly loadingList = signal(true);
  protected readonly thread = signal<ThreadDto | null>(null);
  protected readonly draft = signal('');
  protected readonly sending = signal(false);
  protected readonly activeId = toSignal(this.route.paramMap.pipe(map((p) => (p.get('id') ? Number(p.get('id')) : null))), { initialValue: null });
  private readonly scroller = viewChild<ElementRef<HTMLElement>>('scroller');

  constructor() {
    this.loadList();
    // Real time (SSE): append incoming messages to the open thread, refresh the list for the others.
    this.realtime.messages$.pipe(takeUntilDestroyed()).subscribe((m) => {
      const t = this.thread();
      if (t && t.conversation.id === m.conversationId) {
        if (!t.messages.some((x) => x.id === m.messageId)) {
          const mine = m.senderId === this.auth.user()?.id;
          this.thread.set({ ...t, messages: [...t.messages, { id: m.messageId, senderId: m.senderId, senderName: m.senderName, mine, body: m.body, sentAt: m.sentAt }] });
          this.scrollDown();
          if (!mine) this.api.thread(t.conversation.id).subscribe(); // marks it read server-side
        }
      }
      this.loadList();
    });
    effect(() => {
      const id = this.activeId();
      if (id) this.api.thread(id).subscribe({
        next: (t) => { this.thread.set(t); this.markRead(id); this.scrollDown(); },
        error: (e) => { this.toast.fromHttp(e); this.router.navigate([this.base()]); },
      });
      else this.thread.set(null);
    });
  }

  send(): void {
    const t = this.thread();
    const body = this.draft().trim();
    if (!t || !body || this.sending()) return;
    this.sending.set(true);
    this.api.send(t.conversation.id, body).subscribe({
      next: (m) => {
        if (!t.messages.some((x) => x.id === m.id)) this.thread.set({ ...t, messages: [...t.messages, m] });
        this.draft.set('');
        this.sending.set(false);
        this.scrollDown();
        this.loadList();
      },
      error: (e) => { this.sending.set(false); this.toast.fromHttp(e); },
    });
  }

  private loadList(): void {
    this.api.list().subscribe({ next: (c) => { this.conversations.set(c); this.loadingList.set(false); }, error: () => this.loadingList.set(false) });
  }

  private markRead(id: number): void {
    this.conversations.update((list) => list.map((c) => (c.id === id ? { ...c, unread: false } : c)));
  }

  private scrollDown(): void {
    afterNextRender(() => {
      const el = this.scroller()?.nativeElement;
      if (el) el.scrollTop = el.scrollHeight;
    }, { injector: this.injector });
  }
}
