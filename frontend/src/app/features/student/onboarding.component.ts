import { SfTextPipe, TranslatePipe } from '../../i18n/i18n';
import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import { LucideDynamicIcon } from '@lucide/angular';
import { StudentApi } from '../../core/api/student.api';
import { AuthStore } from '../../core/auth/auth.store';
import { ResumeDto, StudentProfile } from '../../core/api/models';
import { ToastService } from '../../core/ui/toast.service';
import { SkeletonComponent } from '../../shared/skeleton.component';
import { buildProfileForm, patchProfileForm, profilePayload } from './profile-form';
import { ProfileFieldsComponent } from './profile-fields.component';
import { EditableSkill, SkillEditorComponent } from './skill-editor.component';
import { ResumeManagerComponent } from './resume-manager.component';

type Step = { key: string; title: string; text: string; icon: string };

/** Guided onboarding: each step is saved immediately (progressive saving), so the student can leave and resume later. */
@Component({
  selector: 'sf-onboarding',
  imports: [SfTextPipe, TranslatePipe, RouterLink, LucideDynamicIcon, SkeletonComponent, ProfileFieldsComponent, SkillEditorComponent, ResumeManagerComponent],
  templateUrl: './onboarding.component.html',
  styleUrl: './onboarding.component.scss',
})
export class OnboardingComponent {
  private readonly api = inject(StudentApi);
  private readonly toast = inject(ToastService);
  private readonly router = inject(Router);
  private readonly auth = inject(AuthStore);
  protected readonly form = buildProfileForm(inject(NonNullableFormBuilder));
  protected readonly steps: Step[] = [
    { key: 'Personal', title: 'Tell us about you', text: 'Your name, city and a one-line headline recruiters will read first.', icon: 'user-round' },
    { key: 'Education', title: 'Your education', text: 'School, program, current level and field of specialization.', icon: 'graduation-cap' },
    { key: 'Skills', title: 'Your skills', text: 'Add technical and soft skills with an honest level — it drives Smart Match.', icon: 'wrench' },
    { key: 'Preferences', title: 'What are you looking for?', text: 'Work mode, internship type, cities and availability.', icon: 'sliders-horizontal' },
    { key: 'Resume', title: 'Resume & links', text: 'Upload a PDF resume and add your LinkedIn / GitHub.', icon: 'file-text' },
    { key: 'Done', title: 'All set!', text: 'Your career workspace is ready.', icon: 'flag' },
  ];
  protected readonly index = signal(0);
  protected readonly profile = signal<StudentProfile | null>(null);
  protected readonly skills = signal<EditableSkill[]>([]);
  protected readonly resumes = signal<ResumeDto[]>([]);
  protected readonly saving = signal(false);

  constructor() {
    this.api.profile().subscribe((p) => {
      this.profile.set(p);
      patchProfileForm(this.form, p);
      this.skills.set(p.skills.map((s) => ({ skillId: s.skillId, name: s.name, level: s.level })));
      this.resumes.set(p.resumes);
    });
  }

  go(i: number): void { if (i >= 0 && i < this.steps.length) this.index.set(i); }

  next(): void {
    if (this.form.invalid) { this.form.markAllAsTouched(); this.toast.error('Please fix the highlighted fields'); return; }
    const key = this.steps[this.index()].key;
    const save$: Observable<StudentProfile> = key === 'Skills'
      ? this.api.updateSkills(this.skills().map((s) => ({ skillId: s.skillId, level: s.level })))
      : this.api.updateProfile(profilePayload(this.form));
    this.saving.set(true);
    save$.subscribe({
      next: (p) => { this.profile.set(p); this.saving.set(false); this.index.update((i) => i + 1); if (this.steps[this.index()].key === 'Done') this.auth.reloadMe(); },
      error: (e) => { this.saving.set(false); this.toast.fromHttp(e, 'Could not save this step'); },
    });
  }
}
