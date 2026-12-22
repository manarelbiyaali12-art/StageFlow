import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Component, inject, signal, computed } from '@angular/core';
import { RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { BehaviorSubject, Subject, debounceTime, distinctUntilChanged, switchMap, catchError, of } from 'rxjs';
import { LucideDynamicIcon } from '@lucide/angular';
import { InternshipsApi } from '../../core/api/internships.api';
import { CompanyCard, Page } from '../../core/api/models';
import { CompanyLogoComponent } from '../../shared/company-logo.component';
import { SkeletonComponent } from '../../shared/skeleton.component';
import { TranslatePipe } from '../../i18n/i18n';
import { EmptyStateComponent } from '../../shared/empty-state.component';

@Component({
  selector: 'sf-companies',
  imports: [RouterLink, FormsModule, LucideDynamicIcon, CompanyLogoComponent, SkeletonComponent, EmptyStateComponent, TranslatePipe],
  template: `
    <div class="container" style="padding-top:36px">
      <div class="page-head"><div><h1>{{ 'nav.companies' | t }}</h1><p>{{ 'ui.9cecb521e8e2' | t }}</p></div>
        <div class="input-icon" style="width:min(320px,100%)"><svg lucideIcon="search"></svg>
          <input class="input" [placeholder]="'ui.7e8378bcb75d' | t" [ngModel]="q()" (ngModelChange)="q.set($event); input$.next($event)" [attr.aria-label]="'ui.c53bd4099485' | t" /></div>
      </div>
      <div class="grid grid-3">
        @if (loading()) { @for (i of [1,2,3]; track i) { <div class="card"><sf-skeleton [lines]="4" /></div> } }
        @for (c of companies(); track c.id) {
          <a class="card hoverable co" [routerLink]="['/companies', c.slug]">
            <div class="row nowrap"><sf-company-logo [name]="c.name" [color]="c.brandColor" [size]="48" />
              <div class="grow"><strong>{{ c.name }}</strong>
                @if (c.verified) { <span class="tag accent" style="margin-left:6px"><svg lucideIcon="badge-check"></svg>{{ 'ui.aed3b8c6a7c0' | t }}</span> }
                <div class="xsmall muted">{{ c.sector }}@if (c.city) { · {{ c.city }} }</div></div></div>
            @if (c.tagline) { <p class="small muted">{{ c.tagline }}</p> }
            <div class="row between xsmall"><span class="muted">{{ c.sizeRange ? c.sizeRange + ' employees' : '' }}</span><span class="tag req">{{ c.openOffers }} {{ 'ui.56ff76e4be47' | t }}{{ c.openOffers === 1 ? '' : 's' }}</span></div>
          </a>
        }
      </div>
      @if (failed()) { <div class="card" role="status"><p>{{ 'search.offline' | t }}</p><button type="button" class="btn" (click)="retry()">{{ 'common.retry' | t }}</button></div> }
      @else if (!loading() && !companies().length) { <sf-empty icon="building" [title]="'ui.9fd2f22f6641' | t" /> }
      @if (result(); as r) {
        @if (r.totalPages > 1) {
          <nav class="row pager" [attr.aria-label]="'ui.d46de707c28d' | t">
            <button class="btn" type="button" (click)="go(r.page - 1)" [disabled]="r.page === 0">←</button>
            <span class="small muted">{{ r.page + 1 }} / {{ r.totalPages }}</span>
            <button class="btn" type="button" (click)="go(r.page + 1)" [disabled]="r.page + 1 >= r.totalPages">→</button>
          </nav>
        }
      }
    </div>
  `,
  styles: `.pager {justify-content:center;margin:24px 0;} .co { display: flex; flex-direction: column; gap: 12px; color: inherit; text-decoration: none !important; }`,
})
export class CompaniesComponent {
  private readonly api = inject(InternshipsApi);
  protected readonly result = signal<Page<CompanyCard> | null>(null);
  protected readonly companies = computed(() => this.result()?.content ?? []);
  protected readonly loading = signal(true);
  protected readonly failed = signal(false);
  protected readonly q = signal('');
  protected readonly input$ = new Subject<string>();
  private readonly requests = new BehaviorSubject<{ q: string; page: number }>({q:'',page:0});

  constructor() {
    this.requests.pipe(switchMap(({q,page}) => {
      this.loading.set(true); this.failed.set(false); this.result.set(null);
      return this.api.companies(q,page).pipe(catchError(() => { this.failed.set(true); return of(null); }));
    }), takeUntilDestroyed()).subscribe(p => { this.result.set(p); this.loading.set(false); });
    this.input$.pipe(debounceTime(300), distinctUntilChanged(), takeUntilDestroyed()).subscribe(q => this.requests.next({q:q.trim(),page:0}));
  }
  go(page: number): void { this.requests.next({q:this.requests.value.q,page}); }
  retry(): void { this.requests.next(this.requests.value); }
}
