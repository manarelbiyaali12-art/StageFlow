import { displayLanguage } from '../../i18n/i18n';
import { currentLang } from '../../i18n/i18n';
import { Component, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { LucideDynamicIcon } from '@lucide/angular';
import { StudentApi } from '../../core/api/student.api';
import { StudentDashboard } from '../../core/api/models';
import { APPLICATION_STATUS } from '../../core/api/labels';
import { ToastService } from '../../core/ui/toast.service';
import { ChartComponent } from '../../shared/chart.component';
import { SkeletonComponent } from '../../shared/skeleton.component';
import { StatusBadgeComponent } from '../../shared/status-badge.component';
import { ScoreRingComponent } from '../../shared/score-ring.component';
import { EmptyStateComponent } from '../../shared/empty-state.component';
import { TimeAgoPipe } from '../../shared/time-ago.pipe';
import { loadState } from '../../shared/async-state';
import { ErrorStateComponent } from '../../shared/error-state.component';
import { SfTextPipe, TranslatePipe, translate } from '../../i18n/i18n';

@Component({
  selector: 'sf-student-dashboard',
  imports: [SfTextPipe, RouterLink, DatePipe, LucideDynamicIcon, ChartComponent, SkeletonComponent, StatusBadgeComponent, ScoreRingComponent, EmptyStateComponent, TimeAgoPipe, ErrorStateComponent, TranslatePipe],
  templateUrl: './student-dashboard.component.html',
  styleUrl: './student-dashboard.component.scss',
})
export class StudentDashboardComponent {
  protected readonly displayLanguage = displayLanguage;
  private readonly api = inject(StudentApi);
  private readonly toast = inject(ToastService);
  protected readonly state = loadState(() => this.api.dashboard());
  protected readonly d = computed<StudentDashboard | null>(() => this.state.data());

  protected readonly weekly = computed(() => (this.d()?.applicationsPerWeek ?? []).map((w) => ({
    label: new Date(w.weekStart).toLocaleDateString(currentLang, { month: 'short', day: 'numeric' }), value: w.value })));
  protected readonly distribution = computed(() => Object.entries(this.d()?.byStatus ?? {})
    .filter(([, v]) => v > 0).map(([k, v]) => ({ label: APPLICATION_STATUS[k as keyof typeof APPLICATION_STATUS].label, value: v })));
  protected readonly inProgress = computed(() => {
    const b = this.d()?.byStatus ?? {};
    return (b['SUBMITTED'] ?? 0) + (b['UNDER_REVIEW'] ?? 0) + (b['SHORTLISTED'] ?? 0) + (b['INTERVIEW_SCHEDULED'] ?? 0);
  });
  protected readonly greeting = computed(() => { const h = new Date().getHours(); return translate(h < 12 ? 'page.studentDashboard.greetingMorning' : h < 18 ? 'page.studentDashboard.greetingAfternoon' : 'page.studentDashboard.greetingEvening'); });


  protected label(s: string): string { return APPLICATION_STATUS[s as keyof typeof APPLICATION_STATUS]?.label ?? s; }
  protected tone(s: string): string { return APPLICATION_STATUS[s as keyof typeof APPLICATION_STATUS]?.tone ?? 'neutral'; }
}
