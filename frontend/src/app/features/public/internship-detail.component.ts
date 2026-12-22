import { publicTranslation } from '../../core/api/public-translation';
import { SfTextPipe, I18nService, TranslatePipe } from '../../i18n/i18n';
import { Component, computed, inject, input, signal, effect } from '@angular/core';
import { Meta, Title } from '@angular/platform-browser';
import { DatePipe, DecimalPipe } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { Dialog } from '@angular/cdk/dialog';
import { LucideDynamicIcon } from '@lucide/angular';
import { InternshipsApi } from '../../core/api/internships.api';
import { StudentApi } from '../../core/api/student.api';
import { AuthStore } from '../../core/auth/auth.store';
import { MatchResult, OfferCard, OfferDetail, StudentApplication, StudentApplicationDetail } from '../../core/api/models';
import { INTERNSHIP_TYPE, LEVEL, WORK_MODE } from '../../core/api/labels';
import { ToastService } from '../../core/ui/toast.service';
import { DialogService } from '../../shared/dialog.service';
import { CompanyLogoComponent } from '../../shared/company-logo.component';
import { MatchPanelComponent } from '../../shared/match-panel.component';
import { OfferCardComponent } from '../../shared/offer-card.component';
import { SkeletonComponent } from '../../shared/skeleton.component';
import { StatusBadgeComponent } from '../../shared/status-badge.component';
import { EmptyStateComponent } from '../../shared/empty-state.component';
import { ApplyDialogComponent } from './apply-dialog.component';

@Component({
  selector: 'sf-internship-detail',
  imports: [SfTextPipe, TranslatePipe, RouterLink, DatePipe, DecimalPipe, LucideDynamicIcon, CompanyLogoComponent, MatchPanelComponent, OfferCardComponent, SkeletonComponent, StatusBadgeComponent, EmptyStateComponent],
  templateUrl: './internship-detail.component.html',
  styleUrl: './internship-detail.component.scss',
})
export class InternshipDetailComponent {
  protected readonly dateLocale = inject(I18nService);
  readonly id = input.required<string>();
  private readonly api = inject(InternshipsApi);
  private readonly meta = inject(Meta);
  private readonly title = inject(Title);
  private readonly studentApi = inject(StudentApi);
  private readonly dialog = inject(Dialog);
  private readonly dialogs = inject(DialogService);
  private readonly toast = inject(ToastService);
  private readonly router = inject(Router);
  protected readonly auth = inject(AuthStore);
  protected readonly workMode = WORK_MODE;
  protected readonly level = LEVEL;
  protected readonly type = INTERNSHIP_TYPE;

  protected readonly offer = signal<OfferDetail | null>(null);
  protected readonly translation = publicTranslation(() => this.offer() ? `/api/v1/internships/${this.offer()!.id}/translation` : null);
  protected readonly error = signal(false);
  protected readonly match = signal<MatchResult | null>(null);
  protected readonly similar = signal<OfferCard[]>([]);
  protected readonly existing = signal<StudentApplication | null>(null);
  protected readonly saved = signal(false);
  private readonly offerId = computed(() => Number(this.id()));

  constructor() {
    effect((onCleanup) => {
      const id = this.offerId();
      const student = this.auth.role() === 'STUDENT';
      this.offer.set(null); this.match.set(null); this.error.set(false); this.existing.set(null); this.saved.set(false); this.similar.set([]);
      if (!Number.isSafeInteger(id) || id <= 0) { this.error.set(true); return; }
      const subs = [this.api.detail(id).subscribe({ next: (o) => this.offer.set(o), error: () => this.error.set(true) }),
        this.api.similar(id).subscribe({ next: (s) => this.similar.set(s), error: () => {} })];
      if (student) {
        subs.push(this.studentApi.match(id).subscribe({ next: (m) => this.match.set(m), error: () => {} }),
          this.studentApi.applications().subscribe({ next: (apps) => this.existing.set(apps.find((a) => a.offerId === id) ?? null), error: () => {} }),
          this.studentApi.favoriteIds().subscribe({ next: (ids) => this.saved.set(ids.includes(id)), error: () => {} }));
      }
      onCleanup(() => subs.forEach(s => s.unsubscribe()));
    });
    effect((onCleanup) => {
      const o = this.offer();
      if (o) {
        this.title.setTitle(`${o.title} · ${o.company.name} · StageFlow`);
        this.meta.updateTag({name:'description', content:o.summary});
        this.meta.updateTag({property:'og:title', content:`${o.title} · ${o.company.name}`});
        this.meta.updateTag({property:'og:description', content:o.summary});
      }
      // Do not mark a valid public route noindex while its asynchronous data is loading.
      if (this.error() || (o && !o.openForApplications)) this.meta.updateTag({name:'robots',content:'noindex, follow'});
      else this.meta.removeTag("name='robots'");
      onCleanup(() => {
        this.meta.removeTag("name='robots'");
        this.meta.updateTag({name:'description',content:'Find internships and manage recruitment on StageFlow.'});
        this.meta.updateTag({property:'og:title',content:'StageFlow — Your talent. Your future. Your flow.'});
        this.meta.updateTag({property:'og:description',content:'Find internships and manage recruitment on StageFlow.'});
      });
    });
  }

  protected lines(text: string): string[] { return text.split('\n').map((l) => l.trim()).filter(Boolean); }

  apply(): void {
    const ref = this.dialog.open<StudentApplicationDetail>(ApplyDialogComponent, {
      data: { offer: this.offer(), match: this.match() }, panelClass: 'sf-dialog-panel', backdropClass: 'cdk-overlay-dark-backdrop',
    });
    ref.closed.subscribe((app) => {
      if (app) { this.existing.set(app.summary); this.router.navigate(['/student/applications', app.summary.id]); }
    });
  }

  toggleSave(): void {
    const id = this.offerId();
    const was = this.saved();
    this.saved.set(!was);
    (was ? this.studentApi.removeFavorite(id) : this.studentApi.addFavorite(id)).subscribe({
      next: () => this.toast.success(was ? 'Removed from saved' : 'Saved — we\'ll remind you before the deadline'),
      error: (e) => { this.saved.set(was); this.toast.fromHttp(e); },
    });
  }

  async share(): Promise<void> {
    const url = location.origin + '/internships/' + this.offerId();
    try {
      if (navigator.share) await navigator.share({ title: this.offer()?.title, url });
      else { await navigator.clipboard.writeText(url); this.toast.success('Link copied to clipboard'); }
    } catch { /* user cancelled */ }
  }

  async report(): Promise<void> {
    const details = await this.dialogs.prompt({ title: 'Report this offer', message: 'Tell the moderation team what looks wrong (scam, misleading, discriminatory…).',
      inputLabel: 'Details', inputRequired: true, confirmLabel: 'Send report', danger: true });
    if (!details) return;
    this.api.report(this.offerId(), 'OTHER', details).subscribe({
      next: () => this.toast.success('Report sent', 'Thank you — an administrator will review it.'),
      error: (e) => this.toast.fromHttp(e),
    });
  }
}
