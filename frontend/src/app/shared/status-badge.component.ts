import { Component, computed, input } from '@angular/core';
import { LucideDynamicIcon } from '@lucide/angular';
import { APPLICATION_STATUS, INTERVIEW_STATUS, OFFER_STATUS, Tone } from '../core/api/labels';

/** Status is never conveyed by color alone: icon + label + tone. */
@Component({
  selector: 'sf-status',
  imports: [LucideDynamicIcon],
  template: `<span class="badge" [attr.data-tone]="meta().tone">
    @if (meta().icon) { <svg [lucideIcon]="meta().icon!" [size]="13" aria-hidden="true"></svg> }
    {{ meta().label }}</span>`,
  styles: `
    .badge { display: inline-flex; align-items: center; gap: 5px; height: 24px; padding: 0 9px; border-radius: 999px; font-size: 0.75rem; font-weight: 600; white-space: nowrap; background: var(--sf-surface-2); color: var(--sf-ink-2); }
    [data-tone='info'] { background: var(--sf-info-soft); color: var(--sf-info); }
    [data-tone='primary'] { background: var(--sf-primary-soft); color: var(--sf-primary-ink); }
    [data-tone='accent'] { background: var(--sf-accent-soft); color: var(--sf-accent); }
    [data-tone='success'] { background: var(--sf-success-soft); color: var(--sf-success); }
    [data-tone='warning'] { background: var(--sf-warning-soft); color: var(--sf-warning); }
    [data-tone='danger'] { background: var(--sf-danger-soft); color: var(--sf-danger); }
  `,
})
export class StatusBadgeComponent {
  readonly status = input.required<string>();
  readonly kind = input<'application' | 'offer' | 'interview'>('application');

  protected readonly meta = computed<{ label: string; tone: Tone; icon?: string }>(() => {
    const s = this.status();
    const map: Record<string, { label: string; tone: Tone; icon?: string }> =
      this.kind() === 'offer' ? OFFER_STATUS : this.kind() === 'interview' ? INTERVIEW_STATUS : APPLICATION_STATUS;
    return map[s] ?? { label: s, tone: 'neutral' };
  });
}
