import { Component, computed, effect, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { takeUntilDestroyed, toObservable, toSignal } from '@angular/core/rxjs-interop';
import { Subject, catchError, debounceTime, distinctUntilChanged, of, switchMap } from 'rxjs';
import { LucideDynamicIcon } from '@lucide/angular';
import { InternshipsApi, OfferSearch } from '../../core/api/internships.api';
import { CatalogStore } from '../../core/api/catalog.store';
import { StudentApi } from '../../core/api/student.api';
import { AuthStore } from '../../core/auth/auth.store';
import { OfferCard, Page, Recommendation } from '../../core/api/models';
import { INTERNSHIP_TYPE, LEVEL, WORK_MODE } from '../../core/api/labels';
import { SfTextPipe, TranslatePipe } from '../../i18n/i18n';
import { ToastService } from '../../core/ui/toast.service';
import { OfferCardComponent } from '../../shared/offer-card.component';
import { SkeletonComponent } from '../../shared/skeleton.component';
import { EmptyStateComponent } from '../../shared/empty-state.component';

const HISTORY_KEY = 'sf-search-history';

/**
 * Smart Internship Explorer. Filters live in the URL (shareable, back-button friendly);
 * the text box is debounced; pagination, filtering and sorting happen on the server.
 */
@Component({
  selector: 'sf-explore',
  imports: [SfTextPipe, FormsModule, RouterLink, LucideDynamicIcon, DecimalPipe, OfferCardComponent, SkeletonComponent, EmptyStateComponent, TranslatePipe],
  templateUrl: './explore.component.html',
  styleUrl: './explore.component.scss',
})
export class ExploreComponent {
  private readonly api = inject(InternshipsApi);
  private readonly studentApi = inject(StudentApi);
  private readonly auth = inject(AuthStore);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);
  protected readonly catalog = inject(CatalogStore);
  protected readonly inShell = this.router.url.startsWith('/student');

  protected readonly workMode = WORK_MODE;
  protected readonly level = LEVEL;
  protected readonly types = Object.keys(INTERNSHIP_TYPE).filter((t) => t !== 'ANY');
  protected readonly modes = ['ONSITE', 'HYBRID', 'REMOTE'];
  protected readonly levels = ['ANY', 'BAC_2', 'BAC_3', 'BAC_4', 'BAC_5'];

  /** The filter state IS the URL query string. */
  private readonly qp = toSignal(this.route.queryParams, { requireSync: true });
  protected readonly f = computed(() => this.qp() as OfferSearch);
  protected readonly page = signal<Page<OfferCard> | null>(null);
  protected readonly loading = signal(true);
  protected readonly searchError = signal(false);
  private readonly retryVersion = signal(0);
  private readonly request = computed(() => ({ params: this.qp(), revision: this.retryVersion() }));
  protected readonly favorites = signal(new Set<number>());
  protected readonly recos = signal<Recommendation[]>([]);
  protected readonly history = signal<string[]>(this.readHistory());
  protected readonly isStudent = computed(() => this.auth.role() === 'STUDENT');
  protected readonly activeFilters = computed(() => Object.keys(this.qp()).filter((k) => !['page', 'sort'].includes(k)).length);

  protected readonly textInput$ = new Subject<string>();
  protected readonly cityInput$ = new Subject<string>();

  constructor() {
    this.catalog.load();
    this.textInput$.pipe(debounceTime(300), distinctUntilChanged(), takeUntilDestroyed()).subscribe((q) => { this.set({ q: q.trim() || undefined }); this.remember(q.trim()); });
    this.cityInput$.pipe(debounceTime(350), distinctUntilChanged(), takeUntilDestroyed()).subscribe((city) => this.set({ city: city.trim() || undefined }));

    // Re-query whenever the URL filters change. switchMap cancels the previous in-flight search (no out-of-order results).
    toObservable(this.request).pipe(
      switchMap(({params}) => { this.loading.set(true); this.searchError.set(false); this.page.set(null); return this.api.search({ ...params, size: 12 }).pipe(catchError(() => { this.searchError.set(true); return of(null); })); }),
      takeUntilDestroyed(),
    ).subscribe((p) => { this.loading.set(false); this.page.set(p); });
    effect(onCleanup => {
      this.favorites.set(new Set()); this.recos.set([]);
      if (this.isStudent()) {
        const a = this.studentApi.favoriteIds().subscribe({ next: ids => this.favorites.set(new Set(ids)), error: () => {} });
        const b = this.studentApi.recommendations(4).subscribe({ next: r => this.recos.set(r), error: () => {} });
        onCleanup(() => { a.unsubscribe(); b.unsubscribe(); });
      }
    });
  }

  /** Merges a filter change into the URL; any filter change resets to page 0. */
  set(change: Partial<OfferSearch>, resetPage = true): void {
    const next: Record<string, unknown> = { ...this.qp(), ...change };
    if (resetPage) delete next['page'];
    for (const k of Object.keys(next)) if (next[k] === undefined || next[k] === null || next[k] === '') delete next[k];
    this.router.navigate([], { relativeTo: this.route, queryParams: next });
  }

  retry(): void { this.retryVersion.update(n => n + 1); }

  reset(): void { this.router.navigate([], { relativeTo: this.route, queryParams: {} }); }

  toggleFavorite(o: OfferCard): void {
    const has = this.favorites().has(o.id);
    const req = has ? this.studentApi.removeFavorite(o.id) : this.studentApi.addFavorite(o.id);
    this.favorites.update((s) => { const n = new Set(s); has ? n.delete(o.id) : n.add(o.id); return n; }); // optimistic
    req.subscribe({
      next: () => this.toast.success(has ? 'Removed from saved' : 'Saved', o.title),
      error: (e) => { this.favorites.update((s) => { const n = new Set(s); has ? n.add(o.id) : n.delete(o.id); return n; }); this.toast.fromHttp(e); },
    });
  }

  clearHistory(): void { this.history.set([]); try { localStorage.removeItem(HISTORY_KEY); } catch { /* ignore */ } }

  private remember(q: string): void {
    if (q.length < 2) return;
    const list = [q, ...this.history().filter((h) => h.toLowerCase() !== q.toLowerCase())].slice(0, 5);
    this.history.set(list);
    try { localStorage.setItem(HISTORY_KEY, JSON.stringify(list)); } catch { /* ignore */ }
  }

  private readHistory(): string[] {
    try { return JSON.parse(localStorage.getItem(HISTORY_KEY) ?? '[]'); } catch { return []; }
  }
}
