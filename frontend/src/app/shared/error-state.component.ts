import { Component, input, output } from '@angular/core';
import { LucideDynamicIcon } from '@lucide/angular';
import { TranslatePipe } from '../i18n/i18n';

/** Consistent error state with a retry action (instead of an endless skeleton when a request fails). */
@Component({
  selector: 'sf-error-state',
  imports: [LucideDynamicIcon, TranslatePipe],
  template: `
    <div class="err" role="alert">
      <div class="icon"><svg lucideIcon="cloud-off" [size]="22" aria-hidden="true"></svg></div>
      <h3>{{ 'common.error.title' | t }}</h3>
      <p>{{ message() }}</p>
      <button class="btn" type="button" (click)="retry.emit()"><svg lucideIcon="rotate-ccw" aria-hidden="true"></svg>{{ 'common.retry' | t }}</button>
    </div>
  `,
  styles: `
    .err { display: flex; flex-direction: column; align-items: center; text-align: center; gap: 8px; padding: 36px 20px; border: 1px solid color-mix(in srgb, var(--sf-danger) 30%, var(--sf-border)); border-radius: var(--sf-radius-lg); background: var(--sf-surface); }
    .icon { width: 46px; height: 46px; border-radius: 14px; display: grid; place-items: center; background: var(--sf-danger-soft); color: var(--sf-danger); }
    p { color: var(--sf-ink-3); max-width: 460px; font-size: 0.9rem; }
  `,
})
export class ErrorStateComponent {
  readonly message = input<string | null>(null);
  readonly retry = output<void>();
}
