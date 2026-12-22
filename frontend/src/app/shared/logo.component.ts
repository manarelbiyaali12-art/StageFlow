
import { Component, input } from '@angular/core';


@Component({
  selector: 'sf-logo',
  template: `
    <span class="logo" [class.compact]="compact()">
      <svg viewBox="0 0 32 32" width="30" height="30" aria-hidden="true">
        <rect width="32" height="32" rx="9" fill="var(--sf-primary)" />
        <path d="M21.5 9.5c-1.6-1.4-3.5-2-5.6-2-3 0-5.4 1.7-5.4 4.3 0 5.6 11 3.2 11 8.6 0 2.7-2.5 4.3-5.6 4.3-2.3 0-4.4-.8-6-2.4"
              fill="none" stroke="var(--sf-on-primary)" stroke-width="2.4" stroke-linecap="round" />
        <circle cx="9.9" cy="22.3" r="2.5" fill="var(--sf-accent)" />
      </svg>
      @if (!compact()) {
       <span class="word" translate="no" dir="ltr">Stage<span>Flow</span></span>}
    </span>
  `,
  styles: `
    .logo { display: inline-flex; align-items: center; gap: 10px; color: var(--sf-ink); }
    .word { font-family: var(--sf-font-display); font-weight: 800; font-size: 1.15rem; letter-spacing: -0.03em; }
    .word span { color: var(--sf-primary); }
  `,
})
export class LogoComponent {
  readonly compact = input(false);
}
