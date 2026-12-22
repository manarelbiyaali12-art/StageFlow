import { displayLanguage } from '../../../i18n/i18n';
import { TranslatePipe } from '../../../i18n/i18n';
import { Component, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AdminApi } from '../../../core/api/admin.api';
import { AdminOffer } from '../../../core/api/models';
import { ToastService } from '../../../core/ui/toast.service';
import { DialogService } from '../../../shared/dialog.service';
import { StatusBadgeComponent } from '../../../shared/status-badge.component';
import { SkeletonComponent } from '../../../shared/skeleton.component';

@Component({
  selector: 'sf-admin-offers',
  imports: [TranslatePipe, DatePipe, RouterLink, FormsModule, StatusBadgeComponent, SkeletonComponent],
  styles: [`
    .table-wrap { overflow-x: auto; }
    .table :is(th,td) { padding: 12px 10px; vertical-align: middle; }
    td:first-child { min-width: 14rem; overflow-wrap: anywhere; }
    .moderation-actions { display: flex; flex-wrap: wrap; justify-content: flex-end; gap: 6px; }
    .moderation-actions button { min-width: 7rem; }
  `],
  templateUrl: './admin-offers.component.html',
})
export class AdminOffersComponent {
  protected readonly displayLanguage = displayLanguage;
  private readonly api = inject(AdminApi);
  private readonly toast = inject(ToastService);
  private readonly dialogs = inject(DialogService);
  protected readonly items = signal<AdminOffer[] | null>(null);
  protected readonly reportedOnly = signal(false);
  protected readonly shown = computed(() => (this.items() ?? []).filter((o) => !this.reportedOnly() || o.openReports > 0));
  constructor() { this.load(); }
  async moderate(o: AdminOffer, action: 'PAUSE' | 'ARCHIVE'): Promise<void> {
    const reason = await this.dialogs.prompt({ title: `${action === 'PAUSE' ? 'Pause' : 'Archive'} “${o.title}”?`, message: 'The company is notified with your reason.', inputLabel: 'Reason', inputRequired: true, confirmLabel: action === 'PAUSE' ? 'Pause' : 'Archive', danger: action === 'ARCHIVE' });
    if (!reason) return;
    this.api.moderate(o.id, action, reason).subscribe({ next: () => { this.toast.success('Offer moderated'); this.load(); }, error: (e) => this.toast.fromHttp(e) });
  }
  private load(): void { this.api.offers().subscribe((o) => this.items.set(o)); }
}
