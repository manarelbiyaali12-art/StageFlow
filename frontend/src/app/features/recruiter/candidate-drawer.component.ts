import { SfTextPipe } from '../../i18n/i18n';
import { displayLanguage } from '../../i18n/i18n';
import { TranslatePipe } from '../../i18n/i18n';
import { Component, inject, signal } from '@angular/core';
import { DialogRef, DIALOG_DATA, Dialog } from '@angular/cdk/dialog';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { LucideDynamicIcon } from '@lucide/angular';
import { RecruiterApi } from '../../core/api/recruiter.api';
import { MessagingApi } from '../../core/api/messaging.api';
import { ApplicationStatus, InterviewDto, RecruiterApplicationDetail } from '../../core/api/models';
import { APPLICATION_STATUS, LEVEL, SKILL_LEVEL } from '../../core/api/labels';
import { ToastService } from '../../core/ui/toast.service';
import { AvatarComponent } from '../../shared/avatar.component';
import { MatchPanelComponent } from '../../shared/match-panel.component';
import { TimelineComponent } from '../../shared/timeline.component';
import { StatusBadgeComponent } from '../../shared/status-badge.component';
import { SkeletonComponent } from '../../shared/skeleton.component';
import { TimeAgoPipe } from '../../shared/time-ago.pipe';
import { downloadFile } from '../../shared/download';
import { ScheduleDialogComponent } from './schedule-dialog.component';

export interface DrawerResult { changed: boolean; }

/** Candidate side panel: profile, explainable match, timeline, internal notes and decision buttons. */
@Component({
  selector: 'sf-candidate-drawer',
  imports: [SfTextPipe, TranslatePipe, DatePipe, FormsModule, LucideDynamicIcon, AvatarComponent, MatchPanelComponent, TimelineComponent, StatusBadgeComponent, SkeletonComponent, TimeAgoPipe],
  templateUrl: './candidate-drawer.component.html',
  styleUrl: './candidate-drawer.component.scss',
})
export class CandidateDrawerComponent {
  protected readonly displayLanguage = displayLanguage;
  private readonly data = inject<{ applicationId: number }>(DIALOG_DATA);
  private readonly ref = inject<DialogRef<DrawerResult>>(DialogRef);
  private readonly api = inject(RecruiterApi);
  private readonly messaging = inject(MessagingApi);
  private readonly dialog = inject(Dialog);
  private readonly toast = inject(ToastService);
  private readonly router = inject(Router);
  protected readonly d = signal<RecruiterApplicationDetail | null>(null);
  protected readonly tabs = ['Profile', 'Match', 'Timeline', 'Notes'] as const;
  protected readonly tab = signal<(typeof this.tabs)[number]>('Profile');
  protected readonly meta = APPLICATION_STATUS;
  protected readonly level = LEVEL;
  protected readonly skillLevel = SKILL_LEVEL;
  protected readonly verb: Record<string, string> = { UNDER_REVIEW: 'Mark as reviewing', SHORTLISTED: 'Shortlist', ACCEPTED: 'Accept', REJECTED: 'Reject' };
  protected note = '';
  private changed = false;
  /** Set by the pipeline so status changes go through its confirm + optimistic logic. */
  onMove?: (target: ApplicationStatus) => Promise<boolean>;

  constructor() { this.load(); }

  close(): void { this.ref.close({ changed: this.changed }); }

  async move(t: ApplicationStatus): Promise<void> {
    if (this.onMove && (await this.onMove(t))) { this.changed = true; this.load(); }
  }

  schedule(): void {
    const d = this.d();
    if (!d) return;
    this.dialog.open<InterviewDto>(ScheduleDialogComponent, { data: { applicationId: d.card.id, candidateName: d.candidate.fullName }, panelClass: 'sf-dialog-panel', backdropClass: 'cdk-overlay-dark-backdrop' })
      .closed.subscribe((i) => { if (i) { this.changed = true; this.load(); } });
  }

  addNote(): void {
    const body = this.note.trim();
    if (!body) return;
    this.api.addNote(this.data.applicationId, body).subscribe({ next: (n) => { this.d.update((d) => (d ? { ...d, notes: [n, ...d.notes] } : d)); this.note = ''; }, error: (e) => this.toast.fromHttp(e) });
  }

  resume(): void {
    downloadFile(this.api.resumeUrl(this.data.applicationId), this.d()?.resumeFilename ?? 'resume.pdf').catch(() => this.toast.error('Download failed'));
  }

  message(): void {
    this.messaging.open(this.data.applicationId).subscribe({ next: (c) => { this.close(); this.router.navigate(['/recruiter/messages', c.id]); }, error: (e) => this.toast.fromHttp(e) });
  }

  private load(): void {
    this.api.candidate(this.data.applicationId).subscribe({ next: (d) => this.d.set(d), error: (e) => { this.toast.fromHttp(e); this.close(); } });
  }
}
