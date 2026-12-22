import { displayLanguage } from '../../i18n/i18n';
import { TranslatePipe } from '../../i18n/i18n';
import { Component, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { LucideDynamicIcon } from '@lucide/angular';
import { StudentApi } from '../../core/api/student.api';
import { ApplicationStatus, StudentApplication } from '../../core/api/models';
import { APPLICATION_STATUS } from '../../core/api/labels';
import { ToastService } from '../../core/ui/toast.service';
import { StatusBadgeComponent } from '../../shared/status-badge.component';
import { CompanyLogoComponent } from '../../shared/company-logo.component';
import { SkeletonComponent } from '../../shared/skeleton.component';
import { EmptyStateComponent } from '../../shared/empty-state.component';
import { TimeAgoPipe } from '../../shared/time-ago.pipe';

type View = 'list' | 'table' | 'kanban' | 'timeline';
const COLUMNS: ApplicationStatus[] = ['SUBMITTED', 'UNDER_REVIEW', 'SHORTLISTED', 'INTERVIEW_SCHEDULED', 'ACCEPTED', 'REJECTED', 'WITHDRAWN'];

/** Application Tracker — four views over the same signal. Students read; recruiters decide. */
@Component({
  selector: 'sf-applications',
  imports: [TranslatePipe, DatePipe, FormsModule, RouterLink, LucideDynamicIcon, StatusBadgeComponent, CompanyLogoComponent, SkeletonComponent, EmptyStateComponent, TimeAgoPipe],
  templateUrl: './applications.component.html',
  styleUrl: './applications.component.scss',
})
export class ApplicationsComponent {
  protected readonly displayLanguage = displayLanguage;
  private readonly api = inject(StudentApi);
  private readonly toast = inject(ToastService);
  protected readonly meta = APPLICATION_STATUS;
  protected readonly columns = COLUMNS;
  protected readonly views: { key: View; label: string; icon: string }[] = [
    { key: 'list', label: 'List', icon: 'list' }, { key: 'table', label: 'Table', icon: 'table-2' },
    { key: 'kanban', label: 'Kanban', icon: 'kanban' }, { key: 'timeline', label: 'Timeline', icon: 'git-commit-vertical' },
  ];
  protected readonly view = signal<View>(this.savedView());
  protected readonly apps = signal<StudentApplication[]>([]);
  protected readonly loading = signal(true);
  protected readonly q = signal('');
  protected readonly status = signal<ApplicationStatus | null>(null);

  protected readonly filtered = computed(() => {
    const q = this.q().toLowerCase();
    return this.apps().filter((a) => (!this.status() || a.status === this.status()) &&
      (!q || a.offerTitle.toLowerCase().includes(q) || a.company.name.toLowerCase().includes(q)));
  });
  protected readonly byStatus = computed(() => {
    const m = new Map<ApplicationStatus, StudentApplication[]>();
    for (const a of this.filtered()) m.set(a.status, [...(m.get(a.status) ?? []), a]);
    return m;
  });
  protected readonly byDate = computed(() => [...this.filtered()].sort((a, b) => b.submittedAt.localeCompare(a.submittedAt)));
  protected readonly active = computed(() => this.apps().filter((a) => !['ACCEPTED', 'REJECTED', 'WITHDRAWN'].includes(a.status)).length);

  constructor() {
    this.api.applications().subscribe({ next: (a) => { this.apps.set(a); this.loading.set(false); }, error: (e) => { this.loading.set(false); this.toast.fromHttp(e); } });
  }

  count(s: ApplicationStatus): number { return this.apps().filter((a) => a.status === s).length; }

  setView(v: View): void {
    this.view.set(v);
    try { localStorage.setItem('sf-tracker-view', v); } catch { /* ignore */ }
  }

  private savedView(): View {
    try { return (localStorage.getItem('sf-tracker-view') as View) || 'list'; } catch { return 'list'; }
  }
}
