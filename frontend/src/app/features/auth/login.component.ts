import { Component, inject, input, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { LucideDynamicIcon } from '@lucide/angular';
import { AuthStore, homeFor } from '../../core/auth/auth.store';
import { safeReturnUrl } from '../../core/auth/session-policy';
import { ToastService } from '../../core/ui/toast.service';
import { TranslatePipe, translate } from '../../i18n/i18n';

/** Reactive Forms: the form model lives in TypeScript (typed FormGroup), the template only binds to it. */
@Component({
  selector: 'sf-login',
  imports: [ReactiveFormsModule, RouterLink, LucideDynamicIcon, TranslatePipe],
  templateUrl: './login.component.html',
  styleUrl: './auth-layout.scss',
})
export class LoginComponent {
  readonly returnUrl = input<string>();
  readonly expired = input<string>();
  readonly reset = input<string>();
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly auth = inject(AuthStore);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notVerified = signal(false);
  protected readonly show = signal(false);
  protected readonly mfaRequired = signal(false);

  protected readonly form = this.fb.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required]],
    otp: ['', [Validators.pattern(/^[0-9]{6}$/)]],
  });

  submit(): void {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    this.loading.set(true);
    this.error.set(null);
    this.notVerified.set(false);
    const { email, password, otp } = this.form.getRawValue();
    if (this.mfaRequired() && !otp) { this.loading.set(false); this.error.set(translate('auth.login.mfaRequired')); return; }
    this.auth.login(email, password, otp).subscribe({
      next: (me) => {
        this.toast.success(`${me.fullName.split(' ')[0]} 👋`);
        this.router.navigateByUrl(safeReturnUrl(this.returnUrl()) ?? homeFor(me.role));
      },
      error: (e: HttpErrorResponse) => {
        this.loading.set(false);
        if (['mfa-required', 'mfa-invalid'].includes(e.error?.code)) {
          this.mfaRequired.set(true); this.form.controls.otp.reset();
          this.error.set(translate(e.error?.code === 'mfa-invalid' ? 'auth.login.mfaInvalid' : 'auth.login.mfaRequired')); return;
        }
        if (e.error?.code === 'email-not-verified') {
          this.notVerified.set(true);
          return;
        }
        this.error.set(e.status === 0 ? translate('common.error.network') : (e.error?.detail ?? translate('common.error.title')));
      },
    });
  }

  resend(): void {
    const email = this.form.controls.email.value;
    this.auth.resendVerification(email).subscribe({
      next: () => this.router.navigate(['/check-email'], { queryParams: { email } }),
      error: (e) => this.toast.fromHttp(e),
    });
  }
}
