import { TranslatePipe } from '../i18n/i18n';
import { Component, inject } from '@angular/core';
import { LucideDynamicIcon } from '@lucide/angular';
import { ToastService } from '../core/ui/toast.service';

@Component({
  selector: 'sf-toaster',
  imports: [TranslatePipe, LucideDynamicIcon],
  template: `
    <div class="toaster" aria-live="polite" aria-atomic="false">
      @for (t of toasts.toasts(); track t.id) {
        <div class="toast" [attr.data-kind]="t.kind" role="status">
          <svg [lucideIcon]="t.kind === 'success' ? 'circle-check' : t.kind === 'error' ? 'circle-exclamation-point' : 'info'" [size]="18" aria-hidden="true"></svg>
          <div class="grow"><strong>{{ t.title }}</strong>@if (t.message) { <p class="small">{{ t.message }}</p> }</div>
          <button class="btn icon sm ghost" type="button" (click)="toasts.dismiss(t.id)" [attr.aria-label]="'ui.70afe9eff3f2' | t"><svg lucideIcon="x" [size]="14"></svg></button>
        </div>
      }
    </div>
  `,
  styles: `
    .toaster { position: fixed; right: 16px; bottom: 16px; display: flex; flex-direction: column; gap: 10px; z-index: 2000; width: min(380px, calc(100vw - 32px)); }
    .toast { display: flex; gap: 10px; align-items: flex-start; padding: 12px 12px 12px 14px; background: var(--sf-surface); border: 1px solid var(--sf-border); border-radius: var(--sf-radius); box-shadow: var(--sf-shadow-2); animation: sf-pop 240ms var(--sf-ease); }
    .toast > svg { margin-top: 2px; flex: none; }
    [data-kind='success'] > svg { color: var(--sf-success); }
    [data-kind='error'] > svg { color: var(--sf-danger); }
    [data-kind='info'] > svg { color: var(--sf-info); }
    strong { font-size: 0.9rem; }
    p { color: var(--sf-ink-3); }
  `,
})
export class ToasterComponent {
  protected readonly toasts = inject(ToastService);
}
