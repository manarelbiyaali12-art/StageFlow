import { SfTextPipe, TranslatePipe } from '../../i18n/i18n';
import { Component, inject, signal } from '@angular/core';
import { DialogRef, DIALOG_DATA } from '@angular/cdk/dialog';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { LucideDynamicIcon } from '@lucide/angular';
import { StudentApi } from '../../core/api/student.api';
import { MatchResult, OfferDetail, StudentApplicationDetail, StudentProfile } from '../../core/api/models';
import { ToastService } from '../../core/ui/toast.service';
import { SkeletonComponent } from '../../shared/skeleton.component';
import { ScoreRingComponent } from '../../shared/score-ring.component';

/** 4-step application flow: profile check → resume → cover letter → review & submit. */
@Component({
  selector: 'sf-apply-dialog',
  imports: [SfTextPipe, TranslatePipe, FormsModule, RouterLink, LucideDynamicIcon, SkeletonComponent, ScoreRingComponent],
  templateUrl: './apply-dialog.component.html',
  styleUrl: './apply-dialog.component.scss',
})
export class ApplyDialogComponent {
  protected readonly data = inject<{ offer: OfferDetail; match?: MatchResult }>(DIALOG_DATA);
  protected readonly ref = inject<DialogRef<StudentApplicationDetail>>(DialogRef);
  private readonly api = inject(StudentApi);
  private readonly toast = inject(ToastService);
  protected readonly steps = ['Profile', 'Resume', 'Cover letter', 'Review'];
  protected readonly step = signal(0);
  protected readonly profile = signal<StudentProfile | null>(null);
  protected readonly resumeId = signal<number | null>(null);
  protected readonly cover = signal('');
  protected readonly uploading = signal(false);
  protected readonly submitting = signal(false);

  constructor() {
    this.api.profile().subscribe((p) => { this.profile.set(p); this.resumeId.set(p.resumes[0]?.id ?? null); });
  }

  protected resumeLabel(): string {
    const r = this.profile()?.resumes.find((x) => x.id === this.resumeId());
    return r ? `${r.label} (${r.originalFilename})` : 'No resume attached';
  }

  upload(e: Event): void {
    const file = (e.target as HTMLInputElement).files?.[0];
    if (!file) return;
    if (file.size > 5 * 1024 * 1024) return this.toast.error('File too large', 'Maximum size is 5 MB.');
    this.uploading.set(true);
    this.api.uploadResume(file, file.name.replace(/\.pdf$/i, '')).subscribe({
      next: (r) => { this.profile.update((p) => (p ? { ...p, resumes: [r, ...p.resumes] } : p)); this.resumeId.set(r.id); this.uploading.set(false); },
      error: (err) => { this.uploading.set(false); this.toast.fromHttp(err, 'Upload failed'); },
    });
  }

  submit(): void {
    this.submitting.set(true);
    this.api.apply(this.data.offer.id, this.resumeId(), this.cover()).subscribe({
      next: (app) => { this.toast.success('Application sent 🎉', 'Follow its progress in your tracker.'); this.ref.close(app); },
      error: (e) => { this.submitting.set(false); this.toast.fromHttp(e, 'Could not submit'); },
    });
  }
}
