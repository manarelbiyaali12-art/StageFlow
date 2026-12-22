import { SfTextPipe } from '../../i18n/i18n';
import { displayLanguage } from '../../i18n/i18n';
import { TranslatePipe } from '../../i18n/i18n';
import { Component, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { Dialog } from '@angular/cdk/dialog';
import { LucideDynamicIcon } from '@lucide/angular';
import { RecruiterApi } from '../../core/api/recruiter.api';
import { InterviewDto } from '../../core/api/models';
import { ToastService } from '../../core/ui/toast.service';
import { DialogService } from '../../shared/dialog.service';
import { CalendarComponent } from '../../shared/calendar.component';
import { StatusBadgeComponent } from '../../shared/status-badge.component';
import { EmptyStateComponent } from '../../shared/empty-state.component';
import { ScheduleDialogComponent } from './schedule-dialog.component';

@Component({
  selector: 'sf-recruiter-interviews',
  imports: [SfTextPipe, TranslatePipe, DatePipe, RouterLink, LucideDynamicIcon, CalendarComponent, StatusBadgeComponent, EmptyStateComponent],
  templateUrl: './recruiter-interviews.component.html',
  styleUrl: './recruiter-interviews.component.scss',
})
export class RecruiterInterviewsComponent {
  protected readonly displayLanguage = displayLanguage;
  private readonly api = inject(RecruiterApi);
  private readonly dialog = inject(Dialog);
  private readonly dialogs = inject(DialogService);
  private readonly toast = inject(ToastService);
  protected readonly items = signal<InterviewDto[]>([]);
  protected readonly focus = signal<number | null>(null);
  protected readonly sorted = computed(() => [...this.items()].sort((a, b) => b.scheduledAt.localeCompare(a.scheduledAt)));
  protected readonly pending = computed(() => this.items().filter((i) => i.status === 'PROPOSED').length);
  protected readonly reschedule = computed(() => this.items().filter((i) => i.status === 'RESCHEDULE_REQUESTED').length);

  constructor() { this.load(); }

  isPast(i: InterviewDto): boolean { return new Date(i.scheduledAt).getTime() < Date.now(); }

  edit(i: InterviewDto): void {
    this.dialog.open<InterviewDto>(ScheduleDialogComponent, { data: { applicationId: i.applicationId, candidateName: i.candidateName ?? '', existing: i }, panelClass: 'sf-dialog-panel', backdropClass: 'cdk-overlay-dark-backdrop' })
      .closed.subscribe((u) => { if (u) this.replace(u); });
  }

  async cancel(i: InterviewDto): Promise<void> {
    const msg = await this.dialogs.prompt({ title: 'Cancel this interview?', message: 'The candidate will be notified. If no other interview remains, the application returns to Shortlisted.',
      inputLabel: 'Message to the candidate (optional)', confirmLabel: 'Cancel interview', danger: true });
    if (msg === null) return;
    this.api.cancelInterview(i.id, msg).subscribe({ next: (u) => { this.replace(u); this.toast.success('Interview cancelled'); }, error: (e) => this.toast.fromHttp(e) });
  }

  complete(i: InterviewDto): void {
    this.api.completeInterview(i.id).subscribe({ next: (u) => { this.replace(u); this.toast.success('Marked as completed'); }, error: (e) => this.toast.fromHttp(e) });
  }

  private load(): void { this.api.interviews().subscribe((i) => this.items.set(i)); }
  private replace(u: InterviewDto): void { this.items.update((l) => l.map((x) => (x.id === u.id ? u : x))); }
}
