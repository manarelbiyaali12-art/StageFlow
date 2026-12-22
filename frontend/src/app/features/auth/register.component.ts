import { Component, computed, inject, input, signal, OnInit } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { toSignal } from '@angular/core/rxjs-interop';
import { Observable, map, of, shareReplay } from 'rxjs';
import { LucideDynamicIcon } from '@lucide/angular';
import { AuthStore } from '../../core/auth/auth.store';
import { InvitationPreview } from '../../core/api/models';
import { ToastService } from '../../core/ui/toast.service';
import { TranslateDynamicPipe, TranslatePipe, translate } from '../../i18n/i18n';
import { invitedEmailValidator, passwordStrength, strongPassword } from './password-validators';

@Component({
  selector: 'sf-register',
  imports: [ReactiveFormsModule, RouterLink, LucideDynamicIcon, TranslatePipe, TranslateDynamicPipe],
  templateUrl: './register.component.html',
  styleUrl: './auth-layout.scss',
})
export class RegisterComponent implements OnInit {
  readonly as = input<string>();
  /** ?invitation=<token> — joining an existing company */
  readonly invitation = input<string>();
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly auth = inject(AuthStore);
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);
  protected readonly type = signal<'STUDENT' | 'RECRUITER'>('STUDENT');
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly serverErrors = signal<Record<string, string>>({});
  protected readonly invite = signal<InvitationPreview | null>(null);
  private invite$: Observable<InvitationPreview | null> = of(null);

  protected readonly form = this.fb.group({
    fullName: ['', [Validators.required, Validators.minLength(2), Validators.maxLength(120)]],
    email: ['', { validators: [Validators.required, Validators.email],
      asyncValidators: [invitedEmailValidator(() => this.invite$.pipe(map((i) => i?.email ?? null)))], updateOn: 'blur' }],
    password: ['', [Validators.required, strongPassword]],
    companyName: [''],
    jobTitle: [''],
    terms: [false, Validators.requiredTrue],
  });

  private readonly pw = toSignal(this.form.controls.password.valueChanges, { initialValue: '' });
  protected readonly strength = computed(() => passwordStrength(this.pw()));

  ngOnInit(): void {
    const token = this.invitation();
    if (token) {
      this.invite$ = this.http.get<InvitationPreview>('/api/v1/invitations/preview', { params: { token } }).pipe(shareReplay(1));
      this.invite$.subscribe({ next: (p) => { this.invite.set(p); if (p) this.form.controls.email.setValue(p.email); }, error: () => this.invite.set(null) });
      this.setType('RECRUITER');
    } else if (this.as() === 'recruiter') {
      this.setType('RECRUITER');
    }
  }

  setType(t: 'STUDENT' | 'RECRUITER'): void {
    this.type.set(t);
    const company = this.form.controls.companyName;
    company.setValidators(t === 'RECRUITER' && !this.invitation() ? [Validators.required, Validators.maxLength(120)] : []);
    company.updateValueAndValidity();
  }

  invalid(name: keyof typeof this.form.controls): boolean {
    const c = this.form.controls[name];
    return c.touched && c.invalid;
  }

  submit(): void {
    if (this.form.invalid || this.form.pending) { this.form.markAllAsTouched(); return; }
    this.loading.set(true);
    this.error.set(null);
    const v = this.form.getRawValue();
    this.auth.register({
      email: v.email, password: v.password, fullName: v.fullName, accountType: this.type(),
      companyName: this.type() === 'RECRUITER' && !this.invitation() ? v.companyName : undefined,
      jobTitle: v.jobTitle || undefined, invitationToken: this.invitation() || undefined,
    }).subscribe({
      next: (r) => {
        if (r.verificationRequired) {
          this.router.navigate(['/check-email'], { queryParams: { email: r.email } });
        } else {
          this.toast.success(translate('invite.accepted'));
          this.router.navigate(['/login'], { queryParams: { returnUrl: '/recruiter' } });
        }
      },
      error: (e: HttpErrorResponse) => {
        this.loading.set(false);
        this.error.set(e.status === 0 ? translate('common.error.network') : (e.error?.detail ?? translate('common.error.title')));
        this.serverErrors.set(e.error?.errors ?? {});
      },
    });
  }
}
