import { Component, computed, input } from '@angular/core';

/** Initials avatar. Deliberately no photo: photos are never used in StageFlow's matching or pipeline. */
@Component({
  selector: 'sf-avatar',
  template: `<span class="av" [style.width.px]="size()" [style.height.px]="size()" [style.font-size.px]="size() * 0.38"
    [style.background]="bg()" aria-hidden="true">{{ initials() }}</span>`,
  styles: `.av { display: inline-grid; place-items: center; border-radius: 30%; color: #fff; font-weight: 700; font-family: var(--sf-font-display); flex: none; letter-spacing: -0.02em; }`,
})
export class AvatarComponent {
  readonly name = input.required<string>();
  readonly size = input(34);
  readonly color = input<string | undefined>();
  protected readonly initials = computed(() =>
    this.name().split(/\s+/).filter(Boolean).slice(0, 2).map((p) => p[0]?.toUpperCase()).join(''));
  protected readonly bg = computed(() => {
    if (this.color()) return this.color();
    const palette = ['#3a36b0', '#0c7d6e', '#2563c9', '#7c3aed', '#b45309', '#be185d', '#047857'];
    let h = 0;
    for (const ch of this.name()) h = (h * 31 + ch.charCodeAt(0)) >>> 0;
    return palette[h % palette.length];
  });
}
