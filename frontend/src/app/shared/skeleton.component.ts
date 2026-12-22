import { Component, input } from '@angular/core';

/** Skeleton placeholder: shows the *shape* of content while it loads (better perceived speed than a spinner). */
@Component({
  selector: 'sf-skeleton',
  template: `
    @for (i of rows(); track $index) {
      <div class="skeleton" [style.height.px]="height()" [style.width]="$index === rows().length - 1 && rows().length > 1 ? '60%' : '100%'"></div>
    }
  `,
  styles: `:host { display: flex; flex-direction: column; gap: 10px; }`,
  host: { 'aria-busy': 'true', 'aria-label': 'Loading' },
})
export class SkeletonComponent {
  readonly lines = input(3);
  readonly height = input(14);
  protected rows = () => Array.from({ length: this.lines() });
}
