import { NonNullableFormBuilder, Validators } from '@angular/forms';
import { StudentProfile } from '../../core/api/models';

const URL = /^$|^https?:\/\/.{3,250}$/;

/** Shared typed Reactive Form for the profile page and the onboarding wizard (DRY). */
export function buildProfileForm(fb: NonNullableFormBuilder) {
  return fb.group({
    fullName: ['', [Validators.required, Validators.maxLength(120)]],
    headline: ['', Validators.maxLength(160)],
    bio: ['', Validators.maxLength(3000)],
    city: ['', Validators.maxLength(80)],
    university: ['', Validators.maxLength(160)],
    degree: ['', Validators.maxLength(160)],
    studyLevel: [''],
    domainCategoryId: [''],
    preferredWorkMode: [''],
    preferredType: [''],
    preferredCities: [''],
    availableFrom: [''],
    languages: ['', Validators.maxLength(255)],
    linkedinUrl: ['', Validators.pattern(URL)],
    githubUrl: ['', Validators.pattern(URL)],
    portfolioUrl: ['', Validators.pattern(URL)],
    publicProfile: [true],
  });
}

export type ProfileForm = ReturnType<typeof buildProfileForm>;

export function patchProfileForm(form: ProfileForm, p: StudentProfile): void {
  form.patchValue({
    fullName: p.fullName, headline: p.headline ?? '', bio: p.bio ?? '', city: p.city ?? '', university: p.university ?? '',
    degree: p.degree ?? '', studyLevel: p.studyLevel ?? '', domainCategoryId: p.domain ? String(p.domain.id) : '',
    preferredWorkMode: p.preferredWorkMode ?? '', preferredType: p.preferredType ?? '', preferredCities: p.preferredCities.join(', '),
    availableFrom: p.availableFrom ?? '', languages: p.languages ?? '', linkedinUrl: p.linkedinUrl ?? '', githubUrl: p.githubUrl ?? '',
    portfolioUrl: p.portfolioUrl ?? '', publicProfile: p.publicProfile,
  });
}

export function profilePayload(form: ProfileForm): Record<string, unknown> {
  const v = form.getRawValue();
  const nil = (s: string) => (s.trim() ? s.trim() : null);
  return {
    ...v,
    headline: nil(v.headline), bio: nil(v.bio), city: nil(v.city), university: nil(v.university), degree: nil(v.degree),
    studyLevel: nil(v.studyLevel), domainCategoryId: v.domainCategoryId ? Number(v.domainCategoryId) : null,
    preferredWorkMode: nil(v.preferredWorkMode), preferredType: nil(v.preferredType),
    preferredCities: v.preferredCities.split(',').map((c) => c.trim()).filter(Boolean).slice(0, 5),
    availableFrom: nil(v.availableFrom), languages: nil(v.languages), linkedinUrl: nil(v.linkedinUrl), githubUrl: nil(v.githubUrl), portfolioUrl: nil(v.portfolioUrl),
  };
}
