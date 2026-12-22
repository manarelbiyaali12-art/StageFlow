import { Component, inject } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { AdminApi } from '../../../core/api/admin.api';
import { loadState } from '../../../shared/async-state';
import { ErrorStateComponent } from '../../../shared/error-state.component';
import { SkeletonComponent } from '../../../shared/skeleton.component';
import { TranslatePipe, TranslateDynamicPipe } from '../../../i18n/i18n';

/** Shows how the match score relates to real recruiter decisions — or says plainly that there is not enough data. */
@Component({
  selector: 'sf-matching-evaluation',
  imports: [DecimalPipe, ErrorStateComponent, SkeletonComponent, TranslatePipe, TranslateDynamicPipe],
  template: `
    <section class="card" aria-labelledby="eval-title">
      <div class="card-head"><h3 id="eval-title">{{ 'eval.title' | t }}</h3></div>
      <p class="small muted">{{ 'eval.subtitle' | t }}</p>
      @if (state.data(); as e) {
        <dl class="kv">
          <div><dt>{{ 'eval.decided' | t }}</dt><dd class="tnum">{{ e.decided }}</dd></div>
          <div><dt>{{ 'eval.positives' | t }}</dt><dd class="tnum">{{ e.positives }}</dd></div>
          <div><dt>{{ 'eval.negatives' | t }}</dt><dd class="tnum">{{ e.negatives }}</dd></div>
          @if (e.auc != null) { <div><dt>{{ 'eval.auc' | t }}</dt><dd class="tnum"><strong>{{ e.auc | number: '1.2-3' }}</strong></dd></div> }
        </dl>
        @if (e.status === 'INSUFFICIENT_DATA') {
          <p class="notice small">{{ 'eval.insufficient' | t }}</p>
        } @else {
          <table class="small">
            <caption class="sr-only">{{ 'eval.rate' | t }}</caption>
            <thead><tr><th scope="col">{{ 'eval.band' | t }}</th><th scope="col">{{ 'eval.decided' | t }}</th><th scope="col">{{ 'eval.rate' | t }}</th></tr></thead>
            <tbody>
              @for (b of e.byBand; track b.band) {
                <tr><td>{{ ('match.band.' + b.band) | td }}</td><td class="tnum">{{ b.decided }}</td><td class="tnum">{{ b.positiveRate == null ? '—' : (b.positiveRate | number: '1.0-1') + ' %' }}</td></tr>
              }
            </tbody>
          </table>
        }
        <details>
          <summary class="small">{{ 'eval.caveats' | t }}</summary>
          <ul class="xsmall muted" lang="en" dir="ltr">@for (c of e.caveats; track c) { <li>{{ c }}</li> }</ul>
          <p class="xsmall muted" lang="en" dir="ltr">{{ e.method }}</p>
        </details>
      } @else if (state.error()) {
        <sf-error-state [message]="state.error()" (retry)="state.reload()" />
      } @else {
        <sf-skeleton [lines]="3" />
      }
    </section>
  `,
  styles: `
    .kv { display: grid; grid-template-columns: repeat(auto-fit, minmax(140px, 1fr)); gap: 12px; margin: 12px 0; }
    .kv dt { font-size: 12px; color: var(--sf-ink-3); }
    .kv dd { margin: 2px 0 0; font-size: 20px; font-weight: 700; }
    .notice { background: var(--sf-surface-2); padding: 10px 12px; border-radius: var(--sf-radius); }
    table { width: 100%; border-collapse: collapse; margin: 8px 0; }
    th, td { text-align: start; padding: 6px 8px; border-bottom: 1px solid var(--sf-border); }
    details { margin-top: 8px; }
  `,
})
export class MatchingEvaluationComponent {
  private readonly api = inject(AdminApi);
  protected readonly state = loadState(() => this.api.matchingEvaluation());
}
