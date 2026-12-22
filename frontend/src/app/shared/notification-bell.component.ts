import { TranslatePipe } from '../i18n/i18n';
import { Component, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { CdkConnectedOverlay, CdkOverlayOrigin } from '@angular/cdk/overlay';
import { LucideDynamicIcon } from '@lucide/angular';
import { NotificationsStore } from '../core/api/notifications.store';
import { NotificationDto } from '../core/api/models';
import { TimeAgoPipe } from './time-ago.pipe';
import { SkeletonComponent } from './skeleton.component';

@Component({
  selector: 'sf-notification-bell',
  imports: [TranslatePipe, CdkConnectedOverlay, CdkOverlayOrigin, LucideDynamicIcon, TimeAgoPipe, SkeletonComponent],
  templateUrl: './notification-bell.component.html',
  styleUrl: './notification-bell.component.scss',
})
export class NotificationBellComponent {
  protected readonly store = inject(NotificationsStore);
  private readonly router = inject(Router);
  protected readonly open = signal(false);

  toggle(): void {
    this.open.update((o) => !o);
    if (this.open()) this.store.loadList();
  }

  openItem(n: NotificationDto): void {
    this.store.markRead(n);
    this.open.set(false);
    if (n.link) this.router.navigateByUrl(n.link);
  }

  icon(type: string): string {
    if (type.startsWith('INTERVIEW')) return 'calendar-clock';
    if (type === 'NEW_MESSAGE') return 'message-circle';
    if (type === 'FAVORITE_EXPIRING') return 'hourglass';
    if (type.startsWith('APPLICATION')) return 'file-text';
    if (type === 'COMPANY_VERIFIED') return 'badge-check';
    if (type === 'OFFER_MODERATED') return 'shield-exclamation-point';
    return 'bell';
  }
}
