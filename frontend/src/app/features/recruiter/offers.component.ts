import { I18nService, TranslatePipe } from '../../i18n/i18n';
import { Component, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { LucideDynamicIcon } from '@lucide/angular';
import { RecruiterApi } from '../../core/api/recruiter.api';
import { OfferStatus, RecruiterOffer } from '../../core/api/models';
import { OFFER_ACTION, OFFER_STATUS } from '../../core/api/labels';
import { ToastService } from '../../core/ui/toast.service';
import { DialogService } from '../../shared/dialog.service';
import { StatusBadgeComponent } from '../../shared/status-badge.component';
import { EmptyStateComponent } from '../../shared/empty-state.component';
import { SkeletonComponent } from '../../shared/skeleton.component';
import { TimeAgoPipe } from '../../shared/time-ago.pipe';

@Component({
  selector: 'sf-recruiter-offers',
  imports: [TranslatePipe, DatePipe, RouterLink, LucideDynamicIcon, StatusBadgeComponent, EmptyStateComponent, SkeletonComponent, TimeAgoPipe],
  templateUrl: './offers.component.html',
  styleUrl: './offers.component.scss',
})
export class RecruiterOffersComponent {
  protected readonly locale = inject(I18nService);
  private readonly api = inject(RecruiterApi);
  private readonly toast = inject(ToastService);
  private readonly dialogs = inject(DialogService);
  private readonly router = inject(Router);
  protected readonly meta = OFFER_STATUS;
  protected readonly action = OFFER_ACTION;
  protected readonly statuses = Object.keys(OFFER_STATUS) as OfferStatus[];
  protected readonly offers = signal<RecruiterOffer[]>([]);
  protected readonly loading = signal(true);
  protected readonly filter = signal<OfferStatus | null>(null);
  protected readonly filtered = computed(() => this.offers().filter((o) => !this.filter() || o.offer.status === this.filter()));

  constructor() { this.load(); }

  count(s: OfferStatus): number { return this.offers().filter((o) => o.offer.status === s).length; }

  async transition(r: RecruiterOffer, t: OfferStatus): Promise<void> {
    if (t === 'CLOSED' || t === 'ARCHIVED') {
      const ok = await this.dialogs.confirm({ title: `${this.action[t]} “${r.offer.title}”?`,
        message: t === 'CLOSED' ? 'The offer stops accepting applications. Existing candidates stay in your pipeline.' : 'Archived offers are read-only and hidden. This is final.',
        confirmLabel: this.action[t], danger: t === 'ARCHIVED' });
      if (!ok) return;
    }
    this.api.transition(r.offer.id, t).subscribe({
      next: (u) => { this.offers.update((l) => l.map((x) => (x.offer.id === u.offer.id ? { ...u, applicationsCount: x.applicationsCount, newApplicationsCount: x.newApplicationsCount } : x))); this.toast.success(`Offer ${OFFER_STATUS[u.offer.status].label.toLowerCase()}`); },
      error: (e) => this.toast.fromHttp(e),
    });
  }

  duplicate(r: RecruiterOffer): void {
    this.api.duplicate(r.offer.id).subscribe({ next: (c) => { this.toast.success('Offer duplicated as draft'); this.router.navigate(['/recruiter/offers', c.offer.id, 'edit']); }, error: (e) => this.toast.fromHttp(e) });
  }

  private load(): void {
    this.api.offers().subscribe({ next: (o) => { this.offers.set(o); this.loading.set(false); }, error: (e) => { this.loading.set(false); this.toast.fromHttp(e); } });
  }
}
