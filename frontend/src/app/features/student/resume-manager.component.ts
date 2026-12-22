import { displayLanguage } from '../../i18n/i18n';
import { Component, inject, model, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { LucideDynamicIcon } from '@lucide/angular';
import { StudentApi } from '../../core/api/student.api';
import { ResumeDto } from '../../core/api/models';
import { ToastService } from '../../core/ui/toast.service';
import { DialogService } from '../../shared/dialog.service';
import { downloadFile } from '../../shared/download';
import { SfTextPipe, TranslateDynamicPipe, TranslatePipe } from '../../i18n/i18n';

@Component({
  selector: 'sf-resume-manager',
  imports: [SfTextPipe, TranslatePipe, DatePipe, DecimalPipe, LucideDynamicIcon, TranslateDynamicPipe],
  template: `
    <div class="stack" style="--gap:10px">
      @for (r of resumes(); track r.id) {
        <div class="file">
          <span class="ic"><svg lucideIcon="file-text" [size]="18"></svg></span>
          <div class="grow"><strong class="small">{{ r.label }}</strong><div class="xsmall muted">{{ r.originalFilename }} · {{ r.sizeBytes / 1024 | number: '1.0-0' }} {{ 'ui.aa78375d2744' | t }} {{ r.uploadedAt | date: 'mediumDate' : undefined : displayLanguage() }}</div>
            <div class="xsmall text-status" [class.ok]="r.textStatus === 'EXTRACTED'">{{ ('resume.text.' + (r.textStatus ?? 'PENDING')) | td }}</div></div>
          <button class="btn icon sm ghost" type="button" (click)="download(r)" [attr.aria-label]="'ui.a479c9c34e87' | t"><svg lucideIcon="download" [size]="15"></svg></button>
          <button class="btn icon sm ghost" type="button" (click)="remove(r)" [attr.aria-label]="'ui.f6fdbe48dc54' | t"><svg lucideIcon="trash" [size]="15"></svg></button>
        </div>
      }
      <label class="drop" [class.over]="over()" (dragover)="$event.preventDefault(); over.set(true)" (dragleave)="over.set(false)" (drop)="onDrop($event)">
        <svg lucideIcon="cloud-upload" [size]="22"></svg>
        <span class="small"><strong>{{ (uploading() ? 'Uploading…' : 'Drop a PDF here or click to browse') | sfText }}</strong></span>
        <span class="xsmall muted">{{ 'ui.43972b9cfba7' | t }}</span>
        <input type="file" accept="application/pdf" class="sr-only" (change)="onPick($event)" [disabled]="uploading()" />
      </label>
    </div>
  `,
  styles: `
    .file { display: flex; align-items: center; gap: 12px; padding: 10px 12px; border: 1px solid var(--sf-border); border-radius: var(--sf-radius); }
    .ic { width: 36px; height: 36px; border-radius: 9px; display: grid; place-items: center; background: var(--sf-danger-soft); color: var(--sf-danger); }
    .text-status { color: var(--sf-ink-3); margin-top: 2px; }
    .text-status.ok { color: var(--sf-accent); }
    .drop { display: flex; flex-direction: column; align-items: center; gap: 4px; padding: 22px; border: 1.5px dashed var(--sf-border-strong); border-radius: var(--sf-radius-lg); cursor: pointer; text-align: center; color: var(--sf-ink-3); transition: all var(--sf-fast); }
    .drop:hover, .drop.over { border-color: var(--sf-primary); background: var(--sf-primary-soft); color: var(--sf-primary-ink); }
  `,
})
export class ResumeManagerComponent {
  protected readonly displayLanguage = displayLanguage;
  private readonly api = inject(StudentApi);
  private readonly toast = inject(ToastService);
  private readonly dialogs = inject(DialogService);
  readonly resumes = model<ResumeDto[]>([]);
  protected readonly uploading = signal(false);
  protected readonly over = signal(false);

  onPick(e: Event): void {
    const input = e.target as HTMLInputElement;
    const f = input.files?.[0];
    if (f) this.upload(f);
    input.value = '';
  }

  onDrop(e: DragEvent): void {
    e.preventDefault();
    this.over.set(false);
    const f = e.dataTransfer?.files?.[0];
    if (f) this.upload(f);
  }

  private upload(f: File): void {
    if (this.uploading()) return;
    if (f.type && f.type !== 'application/pdf') return this.toast.error('PDF only', 'Please choose a PDF file.');
    if (f.size > 5 * 1024 * 1024) return this.toast.error('File too large', 'Maximum size is 5 MB.');
    this.uploading.set(true);
    this.api.uploadResume(f, f.name.replace(/\.pdf$/i, '')).subscribe({
      next: (r) => { this.resumes.update((l) => [r, ...l]); this.uploading.set(false); this.toast.success('Resume uploaded'); },
      error: (e) => { this.uploading.set(false); this.toast.fromHttp(e, 'Upload failed'); },
    });
  }

  async remove(r: ResumeDto): Promise<void> {
    if (!(await this.dialogs.confirm({ title: 'Delete this resume?', message: `“${r.label}” will be deleted. Applications already sent keep their own copy.`, confirmLabel: 'Delete', danger: true }))) return;
    this.api.deleteResume(r.id).subscribe({
      next: () => { this.resumes.update((l) => l.filter((x) => x.id !== r.id)); this.toast.success('Resume deleted'); },
      error: (e) => this.toast.fromHttp(e),
    });
  }

  download(r: ResumeDto): void {
    downloadFile(this.api.resumeUrl(r.id), r.originalFilename).catch(() => this.toast.error('Download failed'));
  }
}
