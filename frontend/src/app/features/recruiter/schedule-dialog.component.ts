import { TranslatePipe } from '../../i18n/i18n';
import { Component, inject, signal } from '@angular/core';
import { DialogRef, DIALOG_DATA } from '@angular/cdk/dialog';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { LucideDynamicIcon } from '@lucide/angular';
import { RecruiterApi } from '../../core/api/recruiter.api';
import { InterviewDto } from '../../core/api/models';
import { ToastService } from '../../core/ui/toast.service';

export interface ScheduleData { applicationId: number; candidateName: string; existing?: InterviewDto; }

/** Proposes (or edits) an interview. Datetime is entered in local time and sent as an ISO UTC instant. */
@Component({
  selector: 'sf-schedule-dialog',
  imports: [TranslatePipe, ReactiveFormsModule, LucideDynamicIcon],
  template: `
    <form class="dialog" [formGroup]="form" (ngSubmit)="submit()">
      <div class="dialog-head"><div><span class="eyebrow">{{ data.existing ? 'Edit interview' : 'Schedule interview' }}</span><h3>{{ data.candidateName }}</h3></div>
        <button class="btn icon sm ghost" type="button" (click)="ref.close()" [attr.aria-label]="'common.close' | t"><svg lucideIcon="x" [size]="16"></svg></button></div>
      <div class="dialog-body grid grid-2">
        <div class="field"><label for="s-at">{{ 'ui.7eb29d356518' | t }}</label><input id="s-at" class="input" type="datetime-local" formControlName="at" />
          @if (form.controls.at.touched && form.controls.at.invalid) { <span class="error">{{ 'ui.5a4b120ce156' | t }}</span> }</div>
        <div class="field"><label for="s-dur">{{ 'ui.1370004da76f' | t }}</label><select id="s-dur" class="select" formControlName="durationMinutes">
          <option [value]="30">{{ 'ui.d3ddf7a34d22' | t }}</option><option [value]="45">{{ 'ui.983be76344ba' | t }}</option><option [value]="60">{{ 'ui.db101bfd73fb' | t }}</option><option [value]="90">{{ 'ui.6d8c99902e92' | t }}</option></select></div>
        <div class="field full"><label>{{ 'ui.041a5dec481d' | t }}</label>
          <div class="segmented"><button type="button" [class.active]="form.value.mode === 'ONLINE'" (click)="form.patchValue({ mode: 'ONLINE' })"><svg lucideIcon="video"></svg>{{ 'ui.c3e839df6084' | t }}</button>
            <button type="button" [class.active]="form.value.mode === 'ONSITE'" (click)="form.patchValue({ mode: 'ONSITE' })"><svg lucideIcon="map-pin"></svg>{{ 'ui.4eabb64cc9a7' | t }}</button>
            <button type="button" [class.active]="form.value.mode === 'PHONE'" (click)="form.patchValue({ mode: 'PHONE' })"><svg lucideIcon="phone"></svg>{{ 'ui.77064d526523' | t }}</button></div></div>
        @if (form.value.mode === 'ONLINE') { <div class="field full"><label for="s-url">{{ 'ui.bdb529220816' | t }}</label><input id="s-url" class="input" formControlName="meetingUrl" placeholder="https://meet.example.com/…" /></div> }
        @if (form.value.mode === 'ONSITE') { <div class="field full"><label for="s-loc">{{ 'ui.d70f93df5e8f' | t }}</label><input id="s-loc" class="input" formControlName="location" /></div> }
        <div class="field full"><label for="s-ins">{{ 'ui.072cd4a3b507' | t }}</label><textarea id="s-ins" class="textarea" rows="3" formControlName="instructions"></textarea></div>
        <div class="field full"><label for="s-notes">{{ 'ui.a2c2ffc93c06' | t }} <span class="muted">{{ 'ui.b78c961dfd86' | t }}</span></label><textarea id="s-notes" class="textarea" rows="2" formControlName="internalNotes"></textarea></div>
      </div>
      <div class="dialog-foot"><button class="btn ghost" type="button" (click)="ref.close()">{{ 'common.cancel' | t }}</button>
        <button class="btn primary" type="submit" [disabled]="saving()"><svg lucideIcon="send"></svg>{{ data.existing ? 'Update & notify' : 'Send invitation' }}</button></div>
    </form>
  `,
  styles: `.full { grid-column: 1 / -1; }`,
})
export class ScheduleDialogComponent {
  protected readonly data = inject<ScheduleData>(DIALOG_DATA);
  protected readonly ref = inject<DialogRef<InterviewDto>>(DialogRef);
  private readonly api = inject(RecruiterApi);
  private readonly toast = inject(ToastService);
  protected readonly saving = signal(false);
  private readonly e = this.data.existing;

  protected readonly form = inject(NonNullableFormBuilder).group({
    at: [this.e ? toLocalInput(new Date(this.e.scheduledAt)) : toLocalInput(nextSlot()), Validators.required],
    durationMinutes: [this.e?.durationMinutes ?? 45],
    mode: [this.e?.mode ?? 'ONLINE'],
    meetingUrl: [this.e?.meetingUrl ?? ''],
    location: [this.e?.location ?? ''],
    instructions: [this.e?.instructions ?? ''],
    internalNotes: [this.e?.internalNotes ?? ''],
  });

  submit(): void {
    const v = this.form.getRawValue();
    const when = new Date(v.at);
    if (isNaN(when.getTime()) || when.getTime() < Date.now()) { this.form.controls.at.setErrors({ past: true }); this.form.controls.at.markAsTouched(); return; }
    const body = { scheduledAt: when.toISOString(), durationMinutes: Number(v.durationMinutes), mode: v.mode,
      meetingUrl: v.mode === 'ONLINE' ? v.meetingUrl : null, location: v.mode === 'ONSITE' ? v.location : null,
      instructions: v.instructions || null, internalNotes: v.internalNotes || null };
    this.saving.set(true);
    const req = this.e ? this.api.updateInterview(this.e.id, body) : this.api.schedule(this.data.applicationId, body);
    req.subscribe({ next: (i) => { this.toast.success(this.e ? 'Interview updated' : 'Invitation sent', 'The candidate has been notified.'); this.ref.close(i); },
      error: (err) => { this.saving.set(false); this.toast.fromHttp(err, 'Could not schedule'); } });
  }
}

function nextSlot(): Date { const d = new Date(Date.now() + 2 * 864e5); d.setHours(10, 0, 0, 0); return d; }
function toLocalInput(d: Date): string { const p = (n: number) => String(n).padStart(2, '0'); return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}T${p(d.getHours())}:${p(d.getMinutes())}`; }
