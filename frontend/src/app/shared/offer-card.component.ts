import { publicTranslation } from '../core/api/public-translation';
import { SfTextPipe, I18nService, TranslatePipe } from '../i18n/i18n';
import { Component, computed, input, output, signal, inject, ElementRef, DestroyRef, afterNextRender } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { LucideDynamicIcon } from '@lucide/angular';
import { OfferCard } from '../core/api/models';
import { LEVEL, TYPE_SHORT, WORK_MODE } from '../core/api/labels';
import { CompanyLogoComponent } from './company-logo.component';
import { ScoreRingComponent } from './score-ring.component';
import { TimeAgoPipe } from './time-ago.pipe';

@Component({
  selector: 'sf-offer-card',
  imports: [SfTextPipe, TranslatePipe, RouterLink, LucideDynamicIcon, CompanyLogoComponent, ScoreRingComponent, DatePipe, DecimalPipe, TimeAgoPipe],
  templateUrl: './offer-card.component.html',
  styleUrl: './offer-card.component.scss',
})
export class OfferCardComponent {
  protected readonly dateLocale = inject(I18nService);
  readonly offer = input.required<OfferCard>();
  private readonly visible = signal(false);
  protected readonly translation = publicTranslation(() => this.visible() ? `/api/v1/internships/${this.offer().id}/translation?scope=card` : null);
  constructor() {
    const host = inject(ElementRef<HTMLElement>);
    const destroy = inject(DestroyRef);
    afterNextRender(() => {
      if (typeof IntersectionObserver === 'undefined') { this.visible.set(true); return; }
      const observer = new IntersectionObserver(entries => {
        if (entries.some(e => e.isIntersecting)) { this.visible.set(true); observer.disconnect(); }
      }, {rootMargin:'120px'});
      observer.observe(host.nativeElement);
      destroy.onDestroy(() => observer.disconnect());
    });
  }
  readonly score = input<number | undefined>();
  readonly favoritable = input(false);
  readonly favorite = input(false);
  readonly toggleFavorite = output<void>();
  protected readonly mode = computed(() => WORK_MODE[this.offer().workMode]);
  protected readonly level = computed(() => LEVEL[this.offer().level]);
  protected readonly type = computed(() => TYPE_SHORT[this.offer().type]);
}
