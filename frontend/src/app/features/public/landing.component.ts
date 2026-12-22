import { Component, inject, signal, DestroyRef } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { LucideDynamicIcon } from '@lucide/angular';
import { InternshipsApi } from '../../core/api/internships.api';
import { CatalogStore } from '../../core/api/catalog.store';
import { CompanyCard, OfferCard, PublicStats } from '../../core/api/models';
import { OfferCardComponent } from '../../shared/offer-card.component';
import { CompanyLogoComponent } from '../../shared/company-logo.component';
import { SkeletonComponent } from '../../shared/skeleton.component';
import { TranslatePipe, translate } from '../../i18n/i18n';

@Component({
  selector: 'sf-landing',
  imports: [FormsModule, RouterLink, LucideDynamicIcon, DecimalPipe, OfferCardComponent, CompanyLogoComponent, SkeletonComponent, TranslatePipe],
  templateUrl: './landing.component.html',
  styleUrl: './landing.component.scss',
})
export class LandingComponent {
  private readonly api = inject(InternshipsApi);
  private readonly router = inject(Router);
  protected readonly catalog = inject(CatalogStore);
  protected q = '';
  protected city = '';
  private readonly destroyRef = inject(DestroyRef);
  protected readonly stats = signal<PublicStats | null>(null);
  protected readonly statsError = signal(false);
  protected readonly offersState = signal<'loading' | 'ready' | 'error'>('loading');
  protected readonly offers = signal<OfferCard[]>([]);
  protected readonly companies = signal<CompanyCard[]>([]);
  protected readonly popular = ['Angular', 'Data', 'Remote', 'PFE', 'Design'];
  protected readonly steps = [
    { label: translate('landing.step.applied'), icon: 'send' }, { label: translate('landing.step.reviewed'), icon: 'eye' }, { label: translate('landing.step.shortlisted'), icon: 'star' },
    { label: translate('landing.step.interview'), icon: 'calendar-clock' }, { label: translate('landing.step.hired'), icon: 'party-popper' },
  ];
  protected readonly how = [
    { icon: 'user-round-check', title: translate('landing.how.profile.title'), text: translate('landing.how.profile.text') },
    { icon: 'radar', title: translate('landing.how.match.title'), text: translate('landing.how.match.text') },
    { icon: 'route', title: translate('landing.how.apply.title'), text: translate('landing.how.apply.text') },
  ];
  protected readonly demoCriteria = [
    { label: translate('landing.criterion.skills'), earned: 44, weight: 55 }, { label: translate('landing.criterion.field'), earned: 10, weight: 10 }, { label: translate('landing.criterion.level'), earned: 10, weight: 10 },
    { label: translate('landing.criterion.location'), earned: 7, weight: 10 }, { label: translate('landing.criterion.type'), earned: 10, weight: 10 }, { label: translate('landing.criterion.availability'), earned: 5, weight: 5 },
  ];
  protected readonly faq = [
    { q: translate('landing.faq.free.q'), a: translate('landing.faq.free.a') },
    { q: translate('landing.faq.score.q'), a: translate('landing.faq.score.a') },
    { q: translate('landing.faq.cv.q'), a: translate('landing.faq.cv.a') },
    { q: translate('landing.faq.team.q'), a: translate('landing.faq.team.a') },
    { q: translate('landing.faq.type.q'), a: translate('landing.faq.type.a') },
  ];

  constructor() {
    this.catalog.load();
    this.loadStats();
    this.loadOffers();
    this.api.companies().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({ next: (p) => this.companies.set(p.content.filter(c => c.openOffers > 0).slice(0, 4)), error: () => this.companies.set([]) });
  }

  loadStats(): void {
    this.statsError.set(false);
    this.api.stats().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({ next: (s) => this.stats.set(s), error: () => this.statsError.set(true) });
  }
  loadOffers(): void {
    this.offersState.set('loading');
    this.api.search({ size: 6, sort: 'recent' }).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({ next: (p) => { this.offers.set(p.content); this.offersState.set('ready'); }, error: () => { this.offers.set([]); this.offersState.set('error'); } });
  }

  search(): void {
    this.router.navigate(['/internships'], { queryParams: { q: this.q.trim() || null, city: this.city.trim() || null } });
  }

  catIcon(slug: string): string {
    const m: Record<string, string> = {
      'software-engineering': 'code-xml', 'web-development': 'globe', 'data-science-ai': 'brain-circuit', cybersecurity: 'shield-check',
      'cloud-devops': 'cloud', 'mobile-development': 'smartphone', 'ui-ux-design': 'pen-tool', 'business-marketing': 'megaphone',
      'embedded-systems': 'cpu', 'finance-consulting': 'landmark',
    };
    return m[slug] ?? 'folder';
  }
}
