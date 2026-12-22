import { SfTextPipe } from '../../i18n/i18n';
import { TranslatePipe } from '../../i18n/i18n';
import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { LucideDynamicIcon } from '@lucide/angular';
import { StudentApi } from '../../core/api/student.api';
import { AuthStore } from '../../core/auth/auth.store';
import { ResumeDto, StudentProfile } from '../../core/api/models';
import { ToastService } from '../../core/ui/toast.service';
import { ScoreRingComponent } from '../../shared/score-ring.component';
import { SkeletonComponent } from '../../shared/skeleton.component';
import { buildProfileForm, patchProfileForm, profilePayload } from './profile-form';
import { ProfileFieldsComponent } from './profile-fields.component';
import { EditableSkill, SkillEditorComponent } from './skill-editor.component';
import { ResumeManagerComponent } from './resume-manager.component';

@Component({
  selector: 'sf-profile',
  imports: [SfTextPipe, TranslatePipe, ReactiveFormsModule, RouterLink, LucideDynamicIcon, ScoreRingComponent, SkeletonComponent, ProfileFieldsComponent, SkillEditorComponent, ResumeManagerComponent],
  templateUrl: './profile.component.html',
  styleUrl: './profile.component.scss',
})
export class ProfileComponent {
  private readonly api = inject(StudentApi);
  private readonly toast = inject(ToastService);
  private readonly auth = inject(AuthStore);
  protected readonly form = buildProfileForm(inject(NonNullableFormBuilder));
  protected readonly profile = signal<StudentProfile | null>(null);
  protected readonly skills = signal<EditableSkill[]>([]);
  protected readonly resumes = signal<ResumeDto[]>([]);
  protected readonly saving = signal(false);

  constructor() {
    this.api.profile().subscribe((p) => this.apply(p));
  }

  save(): void {
    if (this.form.invalid) { this.form.markAllAsTouched(); this.toast.error('Some fields are invalid'); return; }
    this.saving.set(true);
    forkJoin([this.api.updateProfile(profilePayload(this.form)), this.api.updateSkills(this.skills().map((s) => ({ skillId: s.skillId, level: s.level })))]).subscribe({
      next: ([, p]) => { this.apply(p); this.saving.set(false); this.auth.reloadMe(); this.toast.success('Profile saved', `Profile strength: ${p.completeness}%`); },
      error: (e) => { this.saving.set(false); this.toast.fromHttp(e, 'Could not save'); },
    });
  }

  private apply(p: StudentProfile): void {
    this.profile.set(p);
    patchProfileForm(this.form, p);
    this.skills.set(p.skills.map((s) => ({ skillId: s.skillId, name: s.name, level: s.level })));
    this.resumes.set(p.resumes);
  }
}
