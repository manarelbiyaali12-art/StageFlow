import { Component, computed, inject, signal } from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { toSignal } from '@angular/core/rxjs-interop';
import { filter, map } from 'rxjs';
import { CdkMenu, CdkMenuItem, CdkMenuTrigger } from '@angular/cdk/menu';
import { LucideDynamicIcon } from '@lucide/angular';
import { AuthStore } from '../core/auth/auth.store';
import { ThemeService } from '../core/ui/theme.service';
import { PaletteService } from '../core/ui/palette.service';
import { MetaStore } from '../core/ui/meta.store';
import { LogoComponent } from '../shared/logo.component';
import { AvatarComponent } from '../shared/avatar.component';
import { NotificationBellComponent } from '../shared/notification-bell.component';
import { NAV } from './nav';
import { I18nService, TranslatePipe, translate } from '../i18n/i18n';
import { RealtimeService } from '../core/realtime/realtime.service';

/** Authenticated workspace: collapsible sidebar + topbar with breadcrumbs, search, notifications and user menu. */
@Component({
  selector: 'sf-app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, LucideDynamicIcon, LogoComponent, AvatarComponent, NotificationBellComponent, CdkMenu, CdkMenuItem, CdkMenuTrigger, TranslatePipe],
  templateUrl: './app-shell.component.html',
  styleUrl: './app-shell.component.scss',
})
export class AppShellComponent {
  protected readonly auth = inject(AuthStore);
  protected readonly theme = inject(ThemeService);
  protected readonly palette = inject(PaletteService);
  protected readonly meta = inject(MetaStore);
  protected readonly router = inject(Router);
  protected readonly i18n = inject(I18nService);
  protected readonly realtime = inject(RealtimeService);
  protected readonly collapsed = signal(this.readCollapsed());
  protected readonly mobileOpen = signal(false);
  protected readonly initials = computed(() => (this.auth.user()?.fullName ?? '?').split(/\s+/).filter(Boolean).slice(0, 2).map((p) => p[0]!.toUpperCase()).join(''));
  protected readonly nav = computed(() => (this.auth.role() ? NAV[this.auth.role()!] : []));
  protected readonly roleLabel = computed(() => translate(({ STUDENT: 'shell.student', RECRUITER: 'shell.recruiter', ADMIN: 'shell.admin' } as const)[this.auth.role() ?? 'STUDENT']));

  private readonly url = toSignal(this.router.events.pipe(filter((e) => e instanceof NavigationEnd), map(() => this.router.url)), { initialValue: this.router.url });

  /** Breadcrumbs derived from the URL + the nav labels. */
  protected readonly crumbs = computed(() => {
    const path = this.url().split('?')[0];
    const parts = path.split('/').filter(Boolean);
    const items = this.nav();
    const out: { label: string; url: string }[] = [];
    let acc = '';
    parts.forEach((p, i) => {
      acc += '/' + p;
      const match = items.find((n) => n.path === acc);
      const label = i === 0 ? (items[0] ? translate(items[0].label) : p) : match ? translate(match.label) : (/^\d+$/.test(p) ? '#' + p : p.replace(/-/g, ' ').replace(/^\w/, (c) => c.toUpperCase()));
      out.push({ label, url: acc });
    });
    return out;
  });

  toggleCollapsed(): void {
    this.collapsed.update((c) => !c);
    try { localStorage.setItem('sf-sidebar', this.collapsed() ? '1' : '0'); } catch { /* ignore */ }
  }

  private readCollapsed(): boolean {
    try { return localStorage.getItem('sf-sidebar') === '1'; } catch { return false; }
  }
}
