import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { LucideDynamicIcon } from '@lucide/angular';
import { AccountApi } from '../../core/api/account.api';
import { NotificationPreferences } from '../../core/api/models';
import { AuthStore } from '../../core/auth/auth.store';
import { ThemeService } from '../../core/ui/theme.service';
import { ToastService } from '../../core/ui/toast.service';
import { I18nService, Lang, TranslatePipe, translate } from '../../i18n/i18n';
import { loadState } from '../../shared/async-state';
import { ErrorStateComponent } from '../../shared/error-state.component';
import { SkeletonComponent } from '../../shared/skeleton.component';
import { SecuritySettingsComponent } from './security-settings.component';

type PrefKey = keyof NotificationPreferences;

@Component({
  selector: 'sf-settings',
  imports: [FormsModule, LucideDynamicIcon, TranslatePipe, ErrorStateComponent, SkeletonComponent, SecuritySettingsComponent],
  templateUrl: './settings.component.html',
  styles: `.prefs { list-style: none; padding: 0; margin: 0; display: flex; flex-direction: column; gap: 12px; }`,
})
export class SettingsComponent {
  private readonly api = inject(AccountApi);
  private readonly toast = inject(ToastService);
  protected readonly auth = inject(AuthStore);
  protected readonly theme = inject(ThemeService);
  protected readonly i18n = inject(I18nService);
  protected readonly prefs = loadState(() => this.api.preferences());
  protected readonly saving = signal(false);
  protected readonly items: { key: PrefKey; label: 'settings.applications' | 'settings.interviews' | 'settings.messages' | 'settings.digest'; studentOnly?: boolean }[] = [
    { key: 'emailApplicationUpdates', label: 'settings.applications' },
    { key: 'emailInterviews', label: 'settings.interviews' },
    { key: 'emailMessages', label: 'settings.messages' },
    { key: 'emailWeeklyDigest', label: 'settings.digest', studentOnly: true },
  ];

  toggle(key: PrefKey, value: boolean): void {
    const current = this.prefs.data();
    if (!current) return;
    const next = { ...current, [key]: value };
    this.prefs.set(next); // optimistic
    this.saving.set(true);
    this.api.savePreferences(next).subscribe({
      next: (saved) => { this.prefs.set(saved); this.saving.set(false); this.toast.success(translate('settings.saved')); },
      error: (e) => { this.prefs.set(current); this.saving.set(false); this.toast.fromHttp(e); },
    });
  }

  setLang(lang: string): void { this.i18n.setLanguage(lang as Lang); }
}
