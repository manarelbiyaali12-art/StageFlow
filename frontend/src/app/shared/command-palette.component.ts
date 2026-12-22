import { Component, ElementRef, computed, effect, inject, signal, viewChild } from '@angular/core';
import { Router } from '@angular/router';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { catchError, debounceTime, distinctUntilChanged, map, of, switchMap } from 'rxjs';
import { LucideDynamicIcon } from '@lucide/angular';
import { AuthStore } from '../core/auth/auth.store';
import { InternshipsApi } from '../core/api/internships.api';
import { ThemeService } from '../core/ui/theme.service';
import { NAV } from '../layouts/nav';
import { PaletteService } from '../core/ui/palette.service';
import { translate, TranslatePipe } from '../i18n/i18n';
import { CdkTrapFocus } from '@angular/cdk/a11y';

interface Command { id: string; label: string; hint?: string; icon: string; group: string; run: () => void; }

/**
 * Ctrl/Cmd + K command palette: navigate, search internships (debounced, cancellable with switchMap), run actions.
 */
@Component({
  selector: 'sf-command-palette',
  imports: [TranslatePipe, FormsModule, LucideDynamicIcon, CdkTrapFocus],
  host: { '(document:keydown)': 'onGlobalKey($event)' },
  template: `
    @if (open()) {
      <div class="backdrop" (click)="close()"></div>
      <div class="palette" role="dialog" aria-modal="true" [attr.aria-label]="'ui.7b6b539e73d9' | t" cdkTrapFocus [cdkTrapFocusAutoCapture]="true">
        <div class="search">
          <svg lucideIcon="search" [size]="18" aria-hidden="true"></svg>
          <input #input [ngModel]="query()" (ngModelChange)="query.set($event); active.set(0)" [placeholder]="'ui.7aa45caee2e0' | t"
                 (keydown)="onKey($event)" [attr.aria-label]="'ui.8901895fb1b1' | t" role="combobox" aria-controls="cmd-list" [attr.aria-activedescendant]="'cmd-' + active()" />
          <kbd>Esc</kbd>
        </div>
        <ul id="cmd-list" role="listbox">
          @for (c of commands(); track c.id; let i = $index) {
            @if (i === 0 || commands()[i - 1].group !== c.group) { <li class="group" role="presentation">{{ c.group }}</li> }
            <li [id]="'cmd-' + i" role="option" [attr.aria-selected]="i === active()" [class.active]="i === active()"
                (mouseenter)="active.set(i)" (click)="exec(c)">
              <svg [lucideIcon]="c.icon" [size]="16" aria-hidden="true"></svg>
              <span class="grow truncate">{{ c.label }}</span>
              @if (c.hint) { <span class="xsmall muted">{{ c.hint }}</span> }
            </li>
          } @empty { <li class="none muted small">{{ 'ui.2a5f91d1c5f1' | t }}{{ query() }}”</li> }
        </ul>
        <div class="foot xsmall muted"><span><kbd>↑</kbd><kbd>↓</kbd> {{ 'ui.fb6aa5c2f5f1' | t }}</span><span><kbd>↵</kbd> {{ 'ui.5fc7e38bffe0' | t }}</span></div>
      </div>
    }
  `,
  styles: `
    .backdrop { position: fixed; inset: 0; background: var(--sf-overlay); z-index: 1500; animation: sf-fade 150ms; backdrop-filter: blur(2px); }
    .palette { position: fixed; left: 50%; top: 12vh; transform: translateX(-50%); width: min(620px, calc(100vw - 24px)); background: var(--sf-surface); border: 1px solid var(--sf-border); border-radius: var(--sf-radius-lg); box-shadow: var(--sf-shadow-2); z-index: 1501; overflow: hidden; animation: sf-pop 180ms var(--sf-ease); }
    .search { display: flex; align-items: center; gap: 10px; padding: 14px 16px; border-bottom: 1px solid var(--sf-border); color: var(--sf-ink-3); }
    .search input { flex: 1; border: 0; background: transparent; font-size: 1rem; outline: none; color: var(--sf-ink); }
    ul { list-style: none; margin: 0; padding: 6px; max-height: 50vh; overflow-y: auto; }
    li[role='option'] { display: flex; align-items: center; gap: 10px; padding: 9px 12px; border-radius: 8px; cursor: pointer; font-size: 0.9rem; color: var(--sf-ink-2); }
    li.active { background: var(--sf-primary-soft); color: var(--sf-primary-ink); }
    .group { font-size: 0.7rem; text-transform: uppercase; letter-spacing: 0.08em; color: var(--sf-ink-3); padding: 10px 12px 4px; font-weight: 600; }
    .none { padding: 20px; text-align: center; }
    .foot { display: flex; gap: 16px; padding: 10px 16px; border-top: 1px solid var(--sf-border); }
    kbd { font-family: var(--sf-font); font-size: 0.7rem; border: 1px solid var(--sf-border-strong); border-bottom-width: 2px; border-radius: 5px; padding: 1px 5px; margin-right: 3px; background: var(--sf-surface-2); color: var(--sf-ink-2); }
  `,
})
export class CommandPaletteComponent {
  private readonly router = inject(Router);
  private readonly auth = inject(AuthStore);
  private readonly theme = inject(ThemeService);
  private readonly api = inject(InternshipsApi);
  private readonly input = viewChild<ElementRef<HTMLInputElement>>('input');

  readonly open = inject(PaletteService).open;
  protected readonly query = signal('');
  protected readonly active = signal(0);

  /** Debounced remote search: switchMap cancels the previous HTTP call if the user keeps typing. */
  private readonly offers = toSignal(
    toObservable(this.query).pipe(
      map((q) => q.trim()), debounceTime(220), distinctUntilChanged(),
      switchMap((q) => (q.length < 2 ? of([]) : this.api.search({ q, size: 5 }).pipe(map((p) => p.content), catchError(() => of([]))))),
    ),
    { initialValue: [] },
  );

  protected readonly commands = computed<Command[]>(() => {
    const q = this.query().trim().toLowerCase();
    const role = this.auth.role();
    const nav = (role ? NAV[role] : [
      { label: 'nav.internships' as const, icon: 'compass', path: '/internships' }, { label: 'nav.companies' as const, icon: 'building', path: '/companies' },
      { label: 'nav.howItWorks' as const, icon: 'route', path: '/how-it-works' },
    ]).map((n) => ({ id: 'nav' + n.path, label: translate(n.label), icon: n.icon, group: 'Go to', run: () => this.go(n.path) }));
    const actions: Command[] = [
      { id: 'theme', label: this.theme.theme() === 'dark' ? 'Switch to light mode' : 'Switch to dark mode', icon: this.theme.theme() === 'dark' ? 'sun' : 'moon', group: 'Actions', run: () => this.theme.toggle() },
      ...(this.auth.isAuthenticated()
        ? [{ id: 'logout', label: 'Log out', icon: 'log-out', group: 'Actions', run: () => this.auth.logout() }]
        : [{ id: 'login', label: 'Log in', icon: 'log-in', group: 'Actions', run: () => this.go('/login') },
           { id: 'register', label: 'Create an account', icon: 'user-plus', group: 'Actions', run: () => this.go('/register') }]),
    ];
    const local = [...nav, ...actions].filter((c) => !q || c.label.toLowerCase().includes(q));
    const offers: Command[] = this.offers().map((o) => ({ id: 'offer' + o.id, label: o.title, hint: o.company.name, icon: 'briefcase', group: 'Internships',
      run: () => this.go('/internships/' + o.id) }));
    const searchAll: Command[] = q ? [{ id: 'search', label: `Search “${this.query().trim()}” in all internships`, icon: 'search', group: 'Internships',
      run: () => this.router.navigate([role === 'STUDENT' ? '/student/explore' : '/internships'], { queryParams: { q: this.query().trim() } }) }] : [];
    return [...offers, ...searchAll, ...local];
  });

  constructor() {
    effect(() => { if (this.open()) setTimeout(() => this.input()?.nativeElement.focus()); });
  }

  onGlobalKey(e: KeyboardEvent): void {
    if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') { e.preventDefault(); this.toggle(); }
    else if (e.key === 'Escape' && this.open()) this.close();
  }

  toggle(): void { this.open() ? this.close() : this.openPalette(); }
  openPalette(): void { this.query.set(''); this.active.set(0); this.open.set(true); }
  close(): void { this.open.set(false); }

  onKey(e: KeyboardEvent): void {
    const n = this.commands().length;
    if (e.key === 'ArrowDown') { e.preventDefault(); this.active.set((this.active() + 1) % Math.max(n, 1)); }
    else if (e.key === 'ArrowUp') { e.preventDefault(); this.active.set((this.active() - 1 + n) % Math.max(n, 1)); }
    else if (e.key === 'Enter') { e.preventDefault(); const c = this.commands()[this.active()]; if (c) this.exec(c); }
  }

  exec(c: Command): void { this.close(); c.run(); }
  private go(path: string): void { this.router.navigateByUrl(path); }
}
