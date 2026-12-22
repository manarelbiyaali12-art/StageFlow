import { TranslatePipe } from '../../i18n/i18n';
import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { LucideDynamicIcon } from '@lucide/angular';
import { StudentApi } from '../../core/api/student.api';
import { FavoriteDto } from '../../core/api/models';
import { ToastService } from '../../core/ui/toast.service';
import { OfferCardComponent } from '../../shared/offer-card.component';
import { EmptyStateComponent } from '../../shared/empty-state.component';
import { SkeletonComponent } from '../../shared/skeleton.component';

@Component({
  selector: 'sf-saved',
  imports: [TranslatePipe, RouterLink, LucideDynamicIcon, OfferCardComponent, EmptyStateComponent, SkeletonComponent],
  template: `
    <div class="page">
      <div class="page-head"><div><h1>{{ 'page.saved.title' | t }}</h1><p>{{ 'ui.5ec82cb64838' | t }}</p></div></div>
      @if (loading()) { <div class="grid grid-3">@for (i of [1,2,3]; track i) { <div class="card"><sf-skeleton [lines]="5" /></div> }</div> }
      <div class="grid grid-3">
        @for (f of items(); track f.id) {
          <div class="wrap">
            @if (!f.open) { <span class="ribbon closed">{{ 'offer.CLOSED' | t }}</span> } @else if (f.daysLeft <= 3) { <span class="ribbon soon"><svg lucideIcon="hourglass" [size]="12"></svg>{{ f.daysLeft <= 0 ? 'Closes today' : f.daysLeft + ' day' + (f.daysLeft > 1 ? 's' : '') + ' left' }}</span> }
            <sf-offer-card [offer]="f.offer" [favoritable]="true" [favorite]="true" (toggleFavorite)="remove(f)" />
          </div>
        }
      </div>
      @if (!loading() && !items().length) { <sf-empty icon="bookmark" [title]="'ui.b54a5380d13e' | t" [text]="'ui.be059d4922c3' | t"><a class="btn primary" routerLink="/student/explore">{{ 'page.explore.title' | t }}</a></sf-empty> }
    </div>
  `,
  styles: `
    .wrap { position: relative; }
    .ribbon { position: absolute; z-index: 2; top: -9px; left: 16px; display: inline-flex; gap: 4px; align-items: center; font-size: 0.7rem; font-weight: 700; padding: 3px 9px; border-radius: 99px; }
    .soon { background: var(--sf-warning-soft); color: var(--sf-warning); border: 1px solid currentColor; }
    .closed { background: var(--sf-surface-2); color: var(--sf-ink-3); border: 1px solid var(--sf-border-strong); }
  `,
})
export class SavedComponent {
  private readonly api = inject(StudentApi);
  private readonly toast = inject(ToastService);
  protected readonly items = signal<FavoriteDto[]>([]);
  protected readonly loading = signal(true);

  constructor() { this.api.favorites().subscribe({ next: (f) => { this.items.set(f); this.loading.set(false); }, error: () => this.loading.set(false) }); }

  remove(f: FavoriteDto): void {
    const before = this.items();
    this.items.update((l) => l.filter((x) => x.id !== f.id));
    this.api.removeFavorite(f.offer.id).subscribe({ next: () => this.toast.success('Removed from saved'), error: (e) => { this.items.set(before); this.toast.fromHttp(e); } });
  }
}
