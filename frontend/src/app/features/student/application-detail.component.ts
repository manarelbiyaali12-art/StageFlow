import { displayLanguage } from '../../i18n/i18n';
import { TranslatePipe } from '../../i18n/i18n';
import { Component, effect, inject, input, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { LucideDynamicIcon } from '@lucide/angular';
import { StudentApi } from '../../core/api/student.api';
import { MessagingApi } from '../../core/api/messaging.api';
import { StudentApplicationDetail } from '../../core/api/models';
import { ToastService } from '../../core/ui/toast.service';
import { DialogService } from '../../shared/dialog.service';
import { TimelineComponent } from '../../shared/timeline.component';
import { StatusBadgeComponent } from '../../shared/status-badge.component';
import { CompanyLogoComponent } from '../../shared/company-logo.component';
import { SkeletonComponent } from '../../shared/skeleton.component';
import { downloadFile } from '../../shared/download';

@Component({
  selector: 'sf-application-detail',
  imports: [TranslatePipe, DatePipe, RouterLink, LucideDynamicIcon, TimelineComponent, StatusBadgeComponent, CompanyLogoComponent, SkeletonComponent],
  templateUrl: './application-detail.component.html',
  styleUrl: './application-detail.component.scss',
})
export class ApplicationDetailComponent {
  protected readonly displayLanguage = displayLanguage;
  readonly id = input.required<string>();
  private readonly api = inject(StudentApi);
  private readonly messaging = inject(MessagingApi);
  private readonly toast = inject(ToastService);
  private readonly dialogs = inject(DialogService);
  private readonly router = inject(Router);
  protected readonly d = signal<StudentApplicationDetail | null>(null);

  constructor() {
    effect(() => this.api.application(Number(this.id())).subscribe({ next: (d) => this.d.set(d), error: (e) => { this.toast.fromHttp(e); this.router.navigate(['/student/applications']); } }));
  }

  async withdraw(): Promise<void> {
    const reason = await this.dialogs.prompt({ title: 'Withdraw this application?', message: 'The recruiter will be notified. This cannot be undone.',
      inputLabel: 'Reason (optional, shared with the recruiter)', confirmLabel: 'Withdraw', danger: true });
    if (reason === null) return;
    this.api.withdraw(Number(this.id()), reason).subscribe({ next: (d) => { this.d.set(d); this.toast.success('Application withdrawn'); }, error: (e) => this.toast.fromHttp(e) });
  }

  message(): void {
    this.messaging.open(Number(this.id())).subscribe({ next: (c) => this.router.navigate(['/student/messages', c.id]), error: (e) => this.toast.fromHttp(e) });
  }

  downloadResume(): void {
    downloadFile(this.api.applicationResumeUrl(Number(this.id())), this.d()?.resumeFilename ?? 'resume.pdf').catch(() => this.toast.error('Download failed'));
  }
}
