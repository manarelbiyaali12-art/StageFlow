import { Component, computed, input } from '@angular/core';

/** Circular gauge for the Smart Match score (0..100). Numeric label always visible. */
@Component({
  selector: 'sf-score-ring',
  template: `
    <div class="ring" [style.width.px]="size()" [style.height.px]="size()" role="img" [attr.aria-label]="'Match score ' + score() + ' out of 100'">
      <svg [attr.viewBox]="'0 0 ' + size() + ' ' + size()">
        <circle [attr.cx]="c()" [attr.cy]="c()" [attr.r]="r()" class="track" [attr.stroke-width]="stroke()" />
        <circle [attr.cx]="c()" [attr.cy]="c()" [attr.r]="r()" class="value" [attr.stroke-width]="stroke()"
                [attr.stroke-dasharray]="dash()" [attr.transform]="'rotate(-90 ' + c() + ' ' + c() + ')'" [attr.data-band]="band()" />
      </svg>
      <span class="label tnum" [style.font-size.px]="size() * 0.3">{{ score() }}</span>
    </div>
  `,
  styles: `
    .ring { position: relative; flex: none; }
    svg { width: 100%; height: 100%; }
    .track { fill: none; stroke: var(--sf-surface-3); }
    .value { fill: none; stroke: var(--sf-primary); stroke-linecap: round; transition: stroke-dasharray 700ms var(--sf-ease); }
    .value[data-band='high'] { stroke: var(--sf-accent); }
    .value[data-band='low'] { stroke: var(--sf-ink-3); }
    .label { position: absolute; inset: 0; display: grid; place-items: center; font-family: var(--sf-font-display); font-weight: 800; letter-spacing: -0.03em; }
  `,
})
export class ScoreRingComponent {
  readonly score = input.required<number>();
  readonly size = input(56);
  protected readonly stroke = computed(() => Math.max(4, this.size() / 11));
  protected readonly c = computed(() => this.size() / 2);
  protected readonly r = computed(() => this.size() / 2 - this.stroke() / 2 - 1);
  protected readonly dash = computed(() => {
    const circ = 2 * Math.PI * this.r();
    return `${(circ * Math.max(0, Math.min(100, this.score()))) / 100} ${circ}`;
  });
  protected readonly band = computed(() => (this.score() >= 75 ? 'high' : this.score() < 40 ? 'low' : 'mid'));
}
