import { SfTextPipe } from '../../i18n/i18n';
import { displayLanguage } from '../../i18n/i18n';
import { TranslatePipe } from '../../i18n/i18n';
import { Component, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { LucideDynamicIcon } from '@lucide/angular';
import { StudentApi } from '../../core/api/student.api';
import { InterviewDto } from '../../core/api/models';
import { ToastService } from '../../core/ui/toast.service';
import { DialogService } from '../../shared/dialog.service';
import { CalendarComponent } from '../../shared/calendar.component';
import { StatusBadgeComponent } from '../../shared/status-badge.component';
import { EmptyStateComponent } from '../../shared/empty-state.component';
import { SkeletonComponent } from '../../shared/skeleton.component';

/** Interview Hub: calendar + agenda, with confirm / reschedule-request actions. */
@Component({
  selector: 'sf-student-interviews',
  imports: [SfTextPipe, TranslatePipe, DatePipe, LucideDynamicIcon, CalendarComponent, StatusBadgeComponent, EmptyStateComponent, SkeletonComponent],
  templateUrl: './interviews.component.html',
  styleUrl: './interviews.component.scss',
})
export class StudentInterviewsComponent {
  protected readonly displayLanguage = displayLanguage;
  private readonly api = inject(StudentApi);
  private readonly toast = inject(ToastService);
  private readonly dialogs = inject(DialogService);
  protected readonly items = signal<InterviewDto[]>([]);
  protected readonly loading = signal(true);
  protected readonly selected = signal<InterviewDto | null>(null);
  protected readonly sorted = computed(() => {
    const now = Date.now();
    return [...this.items()].sort((a, b) => {
      const pa = new Date(a.scheduledAt).getTime() < now, pb = new Date(b.scheduledAt).getTime() < now;
      return pa === pb ? (pa ? b.scheduledAt.localeCompare(a.scheduledAt) : a.scheduledAt.localeCompare(b.scheduledAt)) : pa ? 1 : -1;
    });
  });
  protected readonly upcoming = computed(() => this.items().filter((i) => !this.isPast(i) && i.status !== 'CANCELLED'));

  constructor() {
    this.api.interviews().subscribe({ next: (i) => { this.items.set(i); this.loading.set(false); }, error: () => this.loading.set(false) });
  }

  isPast(i: InterviewDto): boolean { return new Date(i.scheduledAt).getTime() < Date.now(); }

  confirm(i: InterviewDto): void {
    this.api.confirmInterview(i.id).subscribe({ next: (u) => { this.replace(u); this.toast.success('Interview confirmed', 'The recruiter has been notified.'); }, error: (e) => this.toast.fromHttp(e) });
  }

  async reschedule(i: InterviewDto): Promise<void> {
    const msg = await this.dialogs.prompt({ title: 'Request another slot', message: 'Explain briefly and suggest alternatives. The recruiter will propose a new time.',
      inputLabel: 'Message', inputRequired: true, inputPlaceholder: 'I have an exam that morning — would Thursday afternoon work?', confirmLabel: 'Send request' });
    if (!msg) return;
    this.api.requestReschedule(i.id, msg).subscribe({ next: (u) => { this.replace(u); this.toast.success('Request sent'); }, error: (e) => this.toast.fromHttp(e) });
  }

  private replace(u: InterviewDto): void { this.items.update((l) => l.map((x) => (x.id === u.id ? u : x))); this.selected.set(null); }
}
