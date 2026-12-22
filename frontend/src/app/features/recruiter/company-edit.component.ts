import { TranslatePipe } from '../../i18n/i18n';
import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { LucideDynamicIcon } from '@lucide/angular';
import { RecruiterApi } from '../../core/api/recruiter.api';
import { AuthStore } from '../../core/auth/auth.store';
import { CompanyProfile } from '../../core/api/models';
import { ToastService } from '../../core/ui/toast.service';
import { CompanyLogoComponent } from '../../shared/company-logo.component';
import { AvatarComponent } from '../../shared/avatar.component';
import { SkeletonComponent } from '../../shared/skeleton.component';

const URL = /^$|^https?:\/\/.{3,250}$/;

@Component({
  selector: 'sf-company-edit',
  imports: [TranslatePipe, ReactiveFormsModule, RouterLink, LucideDynamicIcon, CompanyLogoComponent, AvatarComponent, SkeletonComponent],
  templateUrl: './company-edit.component.html',
  styles: `.layout { display: grid; grid-template-columns: minmax(0, 1fr) 320px; gap: 16px; align-items: start; } .full { grid-column: 1 / -1; }
    .color { width: 44px; height: 36px; border: 1px solid var(--sf-border-strong); border-radius: 8px; padding: 2px; background: var(--sf-surface); }
    @media (max-width: 1000px) { .layout { grid-template-columns: 1fr; } }`,
})
export class CompanyEditComponent {
  private readonly api = inject(RecruiterApi);
  private readonly toast = inject(ToastService);
  private readonly auth = inject(AuthStore);
  protected readonly sizes = ['1-10', '11-50', '51-200', '201-1000', '1000+'];
  protected readonly c = signal<CompanyProfile | null>(null);
  protected readonly saving = signal(false);
  protected readonly form = inject(NonNullableFormBuilder).group({
    name: ['', [Validators.required, Validators.minLength(2)]], sector: [''], sizeRange: [''], city: [''], tagline: [''], description: [''],
    culture: [''], benefits: [''], website: ['', Validators.pattern(URL)], linkedinUrl: ['', Validators.pattern(URL)], brandColor: ['#3a36b0'],
  });

  constructor() { this.api.company().subscribe((c) => this.patch(c)); }

  save(): void {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    this.saving.set(true);
    this.api.updateCompany(this.form.getRawValue()).subscribe({
      next: (c) => { this.patch(c); this.saving.set(false); this.auth.reloadMe(); this.toast.success('Company profile saved'); },
      error: (e) => { this.saving.set(false); this.toast.fromHttp(e); },
    });
  }

  private patch(c: CompanyProfile): void {
    this.c.set(c);
    this.form.patchValue({ name: c.name, sector: c.sector ?? '', sizeRange: c.sizeRange ?? '', city: c.city ?? '', tagline: c.tagline ?? '', description: c.description ?? '',
      culture: c.culture ?? '', benefits: c.benefits ?? '', website: c.website ?? '', linkedinUrl: c.linkedinUrl ?? '', brandColor: c.brandColor ?? '#3a36b0' });
  }
}
