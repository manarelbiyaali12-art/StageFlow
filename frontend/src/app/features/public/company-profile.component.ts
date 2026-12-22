import { publicTranslation } from '../../core/api/public-translation';
import { TranslatePipe } from '../../i18n/i18n';
import { Component, effect, inject, input, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { LucideDynamicIcon } from '@lucide/angular';
import { InternshipsApi } from '../../core/api/internships.api';
import { CompanyProfile } from '../../core/api/models';
import { CompanyLogoComponent } from '../../shared/company-logo.component';
import { OfferCardComponent } from '../../shared/offer-card.component';
import { SkeletonComponent } from '../../shared/skeleton.component';
import { EmptyStateComponent } from '../../shared/empty-state.component';
import { AvatarComponent } from '../../shared/avatar.component';

@Component({
  selector: 'sf-company-profile',
  imports: [TranslatePipe, RouterLink, DatePipe, LucideDynamicIcon, CompanyLogoComponent, OfferCardComponent, SkeletonComponent, EmptyStateComponent, AvatarComponent],
  template: `
    @if (error()) {
      <div class="container" style="padding-top:40px"><sf-empty icon="building" [title]="'ui.b596aa27a2b2' | t"><a class="btn" routerLink="/companies">{{ 'landing.company.all' | t }}</a></sf-empty></div>
    } @else if (company(); as c) {
      <div class="banner" [style.--c]="c.brandColor || '#3a36b0'"></div>
      <div class="container">
        <header class="head">
          <sf-company-logo [name]="c.name" [color]="c.brandColor" [size]="88" />
          <div class="stack" style="--gap:6px">
            <div class="row"><h1><bdi dir="auto">{{ c.name }}</bdi></h1>@if (c.verified) { <span class="tag accent"><svg lucideIcon="badge-check"></svg>{{ 'ui.8cf24a3a0fa3' | t }}</span> }</div>
            @if (c.tagline) { <p class="muted"><bdi dir="auto">{{ translation.text('tagline', c.tagline) }}</bdi></p> }
            <div class="row small muted" style="--gap:16px">
              @if (c.sector) { <span class="row" style="--gap:5px"><svg lucideIcon="layers" [size]="15"></svg><bdi dir="auto">{{ translation.text('sector', c.sector) }}</bdi></span> }
              @if (c.city) { <span class="row" style="--gap:5px"><svg lucideIcon="map-pin" [size]="15"></svg><bdi dir="auto">{{ c.city }}</bdi></span> }
              @if (c.sizeRange) { <span class="row" style="--gap:5px"><svg lucideIcon="users" [size]="15"></svg>{{ c.sizeRange }} {{ 'ui.1a7a6dfc5bc9' | t }}</span> }
              @if (c.website) { <a [href]="c.website" target="_blank" rel="noopener noreferrer" class="row" style="--gap:5px"><svg lucideIcon="external-link" [size]="15"></svg>{{ 'ui.2e8a57cc5c47' | t }}</a> }
              @if (c.linkedinUrl) { <a [href]="c.linkedinUrl" target="_blank" rel="noopener noreferrer">LinkedIn</a> }
            </div>
          </div>
        </header>
        <div class="row small muted" style="margin:10px 0;gap:10px" aria-live="polite">
      @if (translation.pending()) { <span>{{ 'translation.loading' | t }}</span> }
      @else if (translation.result()?.status === 'translated') { <span>{{ 'translation.auto' | t }}</span><button type="button" class="btn sm" (click)="translation.toggle()">{{ (translation.original() ? 'translation.show' : 'translation.original') | t }}</button> }
      @else if (translation.result()?.status === 'disabled') { <span>{{ 'translation.disabled' | t }}</span> }
      @else if (translation.result()?.status === 'unavailable') { <span>{{ 'translation.unavailable' | t }}</span> }
    </div>
        <div class="layout">
          <div class="stack" style="--gap:20px">
            @if (c.description) { <section class="card"><h3>{{ 'ui.6b21fb791ac0' | t }}</h3><p class="pre-line muted" style="margin-top:8px"><bdi dir="auto">{{ translation.text('description', c.description) }}</bdi></p></section> }
            <section><h3 style="margin-bottom:12px">{{ 'ui.aa5c1b9d095e' | t }}{{ c.openOffers.length }})</h3>
              <div class="grid grid-2">@for (o of c.openOffers; track o.id) { <sf-offer-card [offer]="o" /> }</div>
              @if (!c.openOffers.length) { <sf-empty icon="briefcase" [title]="'ui.b2932cf20651' | t" [text]="'ui.4860f5732cb7' | t" /> }
            </section>
          </div>
          <aside class="stack" style="--gap:16px">
            @if (c.culture) { <div class="card"><h4>{{ 'ui.1db19285e437' | t }}</h4><p class="small muted pre-line" style="margin-top:6px"><bdi dir="auto">{{ translation.text('culture', c.culture) }}</bdi></p></div> }
            @if (c.benefits) { <div class="card"><h4>{{ 'ui.927f40673764' | t }}</h4><ul class="benefits">@for (b of translation.text('benefits', c.benefits).split('\\n'); track $index) { @if (b.trim()) { <li><svg lucideIcon="check" [size]="14"></svg><bdi dir="auto">{{ b }}</bdi></li> } }</ul></div> }
            @if (c.team.length) { <div class="card stack" style="--gap:10px"><h4>{{ 'team.title' | t }}</h4>
              @for (m of c.team; track m.userId) { <div class="row nowrap"><sf-avatar [name]="m.fullName" [size]="30" /><div><div class="small"><bdi dir="auto">{{ m.fullName }}</bdi></div><div class="xsmall muted"><bdi dir="auto">{{ m.jobTitle }}</bdi></div></div></div> }</div> }
            <p class="xsmall muted">{{ 'ui.836a4eafe067' | t }} {{ c.createdAt | date: 'MMMM y' }}</p>
          </aside>
        </div>
      </div>
    } @else { <div class="container" style="padding-top:40px"><sf-skeleton [lines]="6" /></div> }
  `,
  styles: `
    .banner { height: 160px; background: radial-gradient(500px 160px at 80% 0, color-mix(in srgb, var(--c) 45%, transparent), transparent), linear-gradient(120deg, color-mix(in srgb, var(--c) 30%, var(--sf-surface)), var(--sf-surface-2)); border-bottom: 1px solid var(--sf-border); }
    .head { display: flex; gap: 20px; align-items: flex-end; margin-top: -44px; margin-bottom: 28px; flex-wrap: wrap; }
    .head sf-company-logo { box-shadow: var(--sf-shadow-2); border-radius: 28%; background: var(--sf-surface); }
    .layout { display: grid; grid-template-columns: minmax(0, 1fr) 320px; gap: 24px; align-items: start; }
    .benefits { list-style: none; padding: 0; margin: 8px 0 0; display: flex; flex-direction: column; gap: 6px; font-size: 0.88rem; }
    .benefits li { display: flex; gap: 8px; align-items: center; } .benefits svg { color: var(--sf-accent); }
    @media (max-width: 900px) { .layout { grid-template-columns: 1fr; } }
  `,
})
export class CompanyProfileComponent {
  readonly slug = input.required<string>();
  private readonly api = inject(InternshipsApi);
  protected readonly company = signal<CompanyProfile | null>(null);
  protected readonly error = signal(false);
  protected readonly translation = publicTranslation(() => this.company() ? `/api/v1/companies/${encodeURIComponent(this.company()!.slug)}/translation` : null);

  constructor() {
    effect(onCleanup => {
      const slug = this.slug();
      this.company.set(null); this.error.set(false);
      const request = this.api.company(slug).subscribe({ next: (c) => this.company.set(c), error: () => this.error.set(true) });
      onCleanup(() => request.unsubscribe());
    });
  }
}
