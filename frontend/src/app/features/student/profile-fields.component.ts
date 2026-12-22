import { SfTextPipe, TranslatePipe } from '../../i18n/i18n';
import { Component, inject, input } from '@angular/core';
import { ReactiveFormsModule } from '@angular/forms';
import { CatalogStore } from '../../core/api/catalog.store';
import { ProfileForm } from './profile-form';

/** Renders one section of the profile form. Used by both the profile page and the onboarding wizard. */
@Component({
  selector: 'sf-profile-fields',
  imports: [SfTextPipe, TranslatePipe, ReactiveFormsModule],
  templateUrl: './profile-fields.component.html',
  styles: `.full { grid-column: 1 / -1; }`,
})
export class ProfileFieldsComponent {
  readonly form = input.required<ProfileForm>();
  readonly section = input.required<'personal' | 'education' | 'preferences' | 'links'>();
  protected readonly catalog = inject(CatalogStore);
  constructor() { this.catalog.load(); }
}
