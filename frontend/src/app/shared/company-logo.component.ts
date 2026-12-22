import { Component, computed, input } from '@angular/core';

/** Generated monogram logo from the company's brand color (no uploaded images needed). */
const sfMarks: Record<string,{d:string;bg:string}> = {"Atlas Pixel (Démo)":{"d":"M4 24L14 5L20 16M12 24L21 10L28 24Z","bg":"#4851b5"},"Rif Logic (Démo)":{"d":"M12 6L4 16L12 26M20 6L28 16L20 26M18 12L14 20","bg":"#006e73"},"Zellige Studio (Démo)":{"d":"M16 3L29 16L16 29L3 16ZM16 10L22 16L16 22L10 16Z","bg":"#95276b"},"Argan Data (Démo)":{"d":"M6 25V17M13 25V11M20 25V6M27 25V13","bg":"#a34417"},"Oasis Connect (Démo)":{"d":"M5 16A11 11 0 1 0 27 16A11 11 0 1 0 5 16M9 16H23M16 9V23","bg":"#0b647d"},"Dunes Lab (Démo)":{"d":"M4 22Q10 6 16 16T28 12M4 27Q10 11 16 21T28 17","bg":"#6643ac"},"Safi Signal (Démo)":{"d":"M5 13Q16 2 27 13M9 18Q16 11 23 18M13 23Q16 20 19 23","bg":"#007456"},"Medina Code (Démo)":{"d":"M6 26V13Q16 -1 26 13V26M12 26V16Q16 10 20 16V26","bg":"#4851b5"},"Targa Conseil (Démo)":{"d":"M5 25L25 5M10 5H25V20","bg":"#006e73"},"Noria Systems (Démo)":{"d":"M16 4V28M4 16H28M8 8L24 24M8 24L24 8","bg":"#95276b"},"Azrou Vision (Démo)":{"d":"M3 16Q16 -2 29 16Q16 34 3 16ZM12 16A4 4 0 1 0 20 16A4 4 0 1 0 12 16","bg":"#a34417"},"Bouregreg Digital (Démo)":{"d":"M4 23V13Q16 -2 28 13V23M4 17H28M11 17V24M21 17V24","bg":"#0b647d"},"Amande Tech (Démo)":{"d":"M16 4Q-3 26 16 28Q35 26 16 4ZM16 25V15","bg":"#6643ac"},"Mistral Atlas (Démo)":{"d":"M16 3Q16 16 29 16Q16 16 16 29Q16 16 3 16Q16 16 16 3Z","bg":"#007456"},"Palmier Cloud (Démo)":{"d":"M16 4L6 17H12L5 24H27L20 17H26ZM16 24V28","bg":"#4851b5"},"Tamuda Works (Démo)":{"d":"M4 8L16 20L28 8M4 16L16 28L28 16","bg":"#006e73"},"Mogador Analytics (Démo)":{"d":"M5 26V6M5 26H28M9 20L15 13L20 17L27 7","bg":"#95276b"},"Tiziri Création (Démo)":{"d":"M5 9L16 4L27 9L16 15ZM5 16L16 22L27 16M5 23L16 29L27 23","bg":"#a34417"},"Cèdre Finance (Démo)":{"d":"M4 12L16 5L28 12ZM8 16V23M16 16V23M24 16V23M4 27H28","bg":"#0b647d"},"Loukkos Innovation (Démo)":{"d":"M7 23L23 7M6 7H14V15H6ZM19 19H27V27H19Z","bg":"#6643ac"}};
@Component({
  selector: 'sf-company-logo',
  template: `<span class="cl" [style.width.px]="size()" [style.height.px]="size()" [style.font-size.px]="size() * 0.42"
     [style.--c]="color() || '#3a36b0'" aria-hidden="true" [style.background]="mark()?.bg ?? null">
  @if(mark(); as m){<svg width="82%" height="82%" viewBox="0 0 32 32" fill="none" stroke="white" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"><path [attr.d]="m.d"/></svg>} @else { {{ letter() }} }</span>`,
  styles: `.cl { display: inline-grid; place-items: center; border-radius: 28%; font-weight: 800; font-family: var(--sf-font-display); flex: none;
    color: var(--c); background: color-mix(in srgb, var(--c) 14%, var(--sf-surface)); border: 1px solid color-mix(in srgb, var(--c) 28%, transparent); }`,
})
export class CompanyLogoComponent {
  readonly name = input.required<string>();
  readonly color = input<string | undefined>();
  readonly size = input(40);
  protected readonly mark = computed(() => sfMarks[this.name().trim()] ?? sfMarks[this.name().trim() + ' (Démo)'] ?? null);
  protected readonly letter = computed(() => this.name().trim()[0]?.toUpperCase() ?? '?');
}
