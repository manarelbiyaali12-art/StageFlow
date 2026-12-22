import { currentLang, TranslatePipe } from '../../../i18n/i18n';
import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { LucideDynamicIcon } from '@lucide/angular';
import { OFFER_STATUS } from '../../../core/api/labels';
import { AdminApi } from '../../../core/api/admin.api';
import { AdminDashboard } from '../../../core/api/models';
import { loadState } from '../../../shared/async-state';
import { ErrorStateComponent } from '../../../shared/error-state.component';
import { ChartComponent } from '../../../shared/chart.component';
import { SkeletonComponent } from '../../../shared/skeleton.component';
import { TimeAgoPipe } from '../../../shared/time-ago.pipe';
import { MatchingEvaluationComponent } from './matching-evaluation.component';

@Component({
  selector: 'sf-admin-dashboard',
  imports: [TranslatePipe, ErrorStateComponent, RouterLink, LucideDynamicIcon, ChartComponent, SkeletonComponent, TimeAgoPipe, MatchingEvaluationComponent],
  templateUrl: './admin-dashboard.component.html',
  styleUrl: './admin-dashboard.component.scss',
})
export class AdminDashboardComponent {
  private readonly api = inject(AdminApi);
  protected readonly state = loadState(() => this.api.dashboard());
  protected readonly d = computed<AdminDashboard | null>(() => this.state.data());
  private readonly fmt = (w: { weekStart: string; value: number }) => ({ label: new Date(w.weekStart).toLocaleDateString(currentLang, { month: 'short', day: 'numeric' }), value: w.value });
  protected readonly signups = computed(() => (this.d()?.signupsPerWeek ?? []).map(this.fmt));
  protected readonly apps = computed(() => (this.d()?.applicationsPerWeek ?? []).map(this.fmt));
  protected readonly offers = computed(() => Object.entries(this.d()?.offersByStatus ?? {}).map(([k, v]) => ({ label: OFFER_STATUS[k as keyof typeof OFFER_STATUS]?.label ?? k, value: v })));
}
