import { Component, input } from '@angular/core';
import { LucideDynamicIcon } from '@lucide/angular';

@Component({
  selector: 'sf-empty',
  imports: [LucideDynamicIcon],
  template: `
    <div class="empty">
      <div class="icon"><svg [lucideIcon]="icon()" [size]="22" aria-hidden="true"></svg></div>
      <h3>{{ title() }}</h3>
      @if (text()) { <p>{{ text() }}</p> }
      <div class="actions"><ng-content /></div>
    </div>
  `,
  styles: `
    .empty { display: flex; flex-direction: column; align-items: center; text-align: center; gap: 8px; padding: 40px 20px; border: 1px dashed var(--sf-border-strong); border-radius: var(--sf-radius-lg); background: var(--sf-surface); }
    .icon { width: 46px; height: 46px; border-radius: 14px; display: grid; place-items: center; background: var(--sf-primary-soft); color: var(--sf-primary); margin-bottom: 6px; }
    p { color: var(--sf-ink-3); max-width: 420px; font-size: 0.9rem; }
    .actions { margin-top: 8px; display: flex; gap: 8px; }
  `,
})
export class EmptyStateComponent {
  readonly icon = input('inbox');
  readonly title = input.required<string>();
  readonly text = input<string>();
}
