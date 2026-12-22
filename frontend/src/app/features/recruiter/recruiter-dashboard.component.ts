import { currentLang, TranslatePipe, translate } from '../../i18n/i18n';
import { Component, computed, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { LucideDynamicIcon } from '@lucide/angular';
import { RecruiterApi } from '../../core/api/recruiter.api';
import { RecruiterDashboard } from '../../core/api/models';
import { APPLICATION_STATUS } from '../../core/api/labels';
import { ToastService } from '../../core/ui/toast.service';
import { ChartComponent } from '../../shared/chart.component';
import { SkeletonComponent } from '../../shared/skeleton.component';
import { StatusBadgeComponent } from '../../shared/status-badge.component';
import { EmptyStateComponent } from '../../shared/empty-state.component';
import { TimeAgoPipe } from '../../shared/time-ago.pipe';
import { loadState } from '../../shared/async-state';
import { ErrorStateComponent } from '../../shared/error-state.component';

@Component({
  selector: 'sf-recruiter-dashboard',
  imports: [TranslatePipe, RouterLink, DecimalPipe, LucideDynamicIcon, ChartComponent, SkeletonComponent, StatusBadgeComponent, EmptyStateComponent, TimeAgoPipe, ErrorStateComponent],
  templateUrl: './recruiter-dashboard.component.html',
  styles: `
    .main { grid-template-columns: minmax(0, 1fr) 340px; align-items: start; }
    .activity { list-style: none; padding: 0; margin: 0; display: flex; flex-direction: column; gap: 10px; }
    .activity a { display: flex; flex-direction: column; color: inherit; text-decoration: none; }
    @media (max-width: 1100px) { .main { grid-template-columns: 1fr; } }
  `,
})
export class RecruiterDashboardComponent {
  private readonly api = inject(RecruiterApi);
  private readonly toast = inject(ToastService);
  protected readonly state = loadState(() => this.api.dashboard());
  protected readonly d = computed<RecruiterDashboard | null>(() => this.state.data());
  protected readonly funnel = computed(() => (this.d()?.funnel ?? []).map((f) => ({ label: this.funnelLabel(f.label), value: f.count })));
  protected readonly weekly = computed(() => (this.d()?.applicationsPerWeek ?? []).map((w) => ({ label: new Date(w.weekStart).toLocaleDateString(currentLang, { month: 'short', day: 'numeric' }), value: w.value })));
  protected readonly skills = computed(() => (this.d()?.topRequestedSkills ?? []).map((e) => { const [name, count] = Object.entries(e)[0]; return { name, count }; }));


  private funnelLabel(label: string): string {
    const keys = {"Applied": "ui.a3e4a569ead0", "Reviewed": "ui.31ef8593372c", "Shortlisted": "sd.shortlisted", "Interview": "ui.19ad8ec7231e", "Hired": "landing.step.hired"} as const;
    return Object.prototype.hasOwnProperty.call(keys, label) ? translate(keys[label as keyof typeof keys]) : label;
  }
  protected label(s: string): string { return APPLICATION_STATUS[s as keyof typeof APPLICATION_STATUS]?.label ?? s; }
  protected readonly language = () => currentLang;
  protected offerCounts(counts: Record<string, number>): string {
    const drafts = counts['DRAFT'] ?? 0, paused = counts['PAUSED'] ?? 0, closed = counts['CLOSED'] ?? 0;
    return [
      drafts + (drafts > 1 ? ' brouillons' : ' brouillon'),
      paused + (paused > 1 ? ' offres suspendues' : ' offre suspendue'),
      closed + (closed > 1 ? ' offres fermées' : ' offre fermée')
    ].join(' · ');
  }
  protected rate(n: number): string {
    return new Intl.NumberFormat(currentLang, { style: 'percent', maximumFractionDigits: 1 }).format(n / 100);
  }
  protected formatHours(h: number): string {
    if (currentLang === 'fr') return h < 48 ? h.toLocaleString('fr', {maximumFractionDigits: 1}) + ' h' : Math.round(h / 24) + ' j';
    return h < 48 ? new Intl.NumberFormat(currentLang, { style: 'unit', unit: 'hour', unitDisplay: 'short' }).format(h) : new Intl.NumberFormat(currentLang, { style: 'unit', unit: 'day', unitDisplay: 'short' }).format(Math.round(h / 24)); }
}
