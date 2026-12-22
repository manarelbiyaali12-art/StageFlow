import { Component, OnDestroy, OnInit, computed, inject, input, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { toSignal } from '@angular/core/rxjs-interop';
import { LucideDynamicIcon } from '@lucide/angular';
import { AuthStore, homeFor } from '../../core/auth/auth.store';
import { ToastService } from '../../core/ui/toast.service';
import { TranslatePipe, translate } from '../../i18n/i18n';
import { matchFields, passwordStrength, strongPassword } from './password-validators';

const RESEND_COOLDOWN = 60;

/** Shown after registration: explains the e-mail step and lets the user resend (with a cooldown). */
@Component({
  selector: 'sf-check-email',
  imports: [RouterLink, LucideDynamicIcon, TranslatePipe],
  template: `
    <div class="single"><div class="center-card card">
      <div class="big-icon"><svg lucideIcon="mail-check" [size]="30" aria-hidden="true"></svg></div>
      <h1>{{ 'auth.check.title' | t }}</h1>
      <p class="muted">{{ 'auth.check.text' | t: { email: email() ?? '' } }}</p>
      <p class="small muted">{{ 'auth.check.noMail' | t }}</p>
      @if (cooldown() > 0) { <p class="small" aria-live="polite">{{ 'auth.check.wait' | t: { seconds: cooldown() } }}</p> }
      <button class="btn primary" type="button" (click)="resend()" [disabled]="cooldown() > 0 || !email()">{{ 'auth.check.resend' | t }}</button>
      <a class="small" routerLink="/login">{{ 'auth.forgot.backToLogin' | t }}</a>
    </div></div>
  `,
  styleUrl: './auth-layout.scss',
})
export class CheckEmailComponent implements OnInit, OnDestroy {
  readonly email = input<string>();
  private readonly auth = inject(AuthStore);
  private readonly toast = inject(ToastService);
  protected readonly cooldown = signal(0);
  private timer: ReturnType<typeof setInterval> | null = null;

  ngOnInit(): void { this.startCooldown(); }
  ngOnDestroy(): void { if (this.timer) clearInterval(this.timer); } // lifecycle: no timer leak

  resend(): void {
    const email = this.email();
    if (!email) return;
    this.auth.resendVerification(email).subscribe({
      next: () => { this.toast.info(translate('auth.check.sent')); this.startCooldown(); },
      error: (e) => this.toast.fromHttp(e),
    });
  }

  private startCooldown(): void {
    this.cooldown.set(RESEND_COOLDOWN);
    if (this.timer) clearInterval(this.timer);
    this.timer = setInterval(() => {
      this.cooldown.update((c) => Math.max(0, c - 1));
      if (this.cooldown() === 0 && this.timer) { clearInterval(this.timer); this.timer = null; }
    }, 1000);
  }
}

/** Landing page of the confirmation link: /verify-email?token=… */
@Component({
  selector: 'sf-verify-email',
  imports: [ReactiveFormsModule, RouterLink, LucideDynamicIcon, TranslatePipe],
  template: `
    <div class="single"><div class="center-card card" aria-live="polite">
      @switch (state()) {
        @case ('loading') { <div class="big-icon"><svg lucideIcon="loader-circle" [size]="30" class="spin" aria-hidden="true"></svg></div><h1>{{ 'auth.verify.title' | t }}</h1> }
        @case ('ok') { <div class="big-icon ok"><svg lucideIcon="circle-check" [size]="30" aria-hidden="true"></svg></div><h1>{{ 'auth.verify.ok' | t }}</h1> }
        @case ('error') {
          <div class="big-icon err"><svg lucideIcon="circle-x" [size]="30" aria-hidden="true"></svg></div>
          <h1>{{ 'auth.verify.failed' | t }}</h1>
          <p class="muted">{{ 'auth.verify.askNew' | t }}</p>
          <form class="row nowrap" style="width:100%" [formGroup]="form" (ngSubmit)="resend()">
            <label class="sr-only" for="v-email">{{ 'common.email' | t }}</label>
            <input id="v-email" class="input" type="email" formControlName="email" autocomplete="email" />
            <button class="btn primary" type="submit" [disabled]="form.invalid">{{ 'auth.check.resend' | t }}</button>
          </form>
          <a class="small" routerLink="/login">{{ 'auth.forgot.backToLogin' | t }}</a>
        }
      }
    </div></div>
  `,
  styles: `.spin { animation: spin 1s linear infinite; } @keyframes spin { to { transform: rotate(360deg); } }`,
  styleUrl: './auth-layout.scss',
})
export class VerifyEmailComponent implements OnInit {
  readonly token = input<string>();
  private readonly auth = inject(AuthStore);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);
  protected readonly state = signal<'loading' | 'ok' | 'error'>('loading');
  protected readonly form = inject(NonNullableFormBuilder).group({ email: ['', [Validators.required, Validators.email]] });

  ngOnInit(): void {
    const token = this.token();
    if (!token) { this.state.set('error'); return; }
    this.auth.verifyEmail(token).subscribe({
      next: (me) => {
        this.state.set('ok');
        setTimeout(() => this.router.navigateByUrl(me.role === 'STUDENT' ? '/student/onboarding' : homeFor(me.role)), 1200);
      },
      error: (e) => {
        if (e.error?.code === 'mfa-login-required') { this.state.set('ok'); void this.router.navigate(['/login']); }
        else this.state.set('error');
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

@Component({
  selector: 'sf-forgot-password',
  imports: [ReactiveFormsModule, RouterLink, LucideDynamicIcon, TranslatePipe],
  template: `
    <div class="single"><form class="center-card card" [formGroup]="form" (ngSubmit)="submit()" novalidate>
      <div class="big-icon"><svg lucideIcon="key-round" [size]="30" aria-hidden="true"></svg></div>
      <h1>{{ 'auth.forgot.title' | t }}</h1>
      @if (sent()) {
        <p class="notice ok" role="status">{{ 'auth.forgot.sent' | t }}</p>
      } @else {
        <p class="muted">{{ 'auth.forgot.text' | t }}</p>
        <div class="field" style="width:100%; text-align:start">
          <label for="f-email">{{ 'common.email' | t }}</label>
          <input id="f-email" class="input" type="email" formControlName="email" autocomplete="email" aria-describedby="f-err" />
          @if (form.controls.email.touched && form.controls.email.invalid) { <span id="f-err" class="error">{{ 'auth.login.invalidEmail' | t }}</span> }
        </div>
        <button class="btn primary block" type="submit" [disabled]="loading()">{{ 'auth.forgot.submit' | t }}</button>
      }
      <a class="small" routerLink="/login">{{ 'auth.forgot.backToLogin' | t }}</a>
    </form></div>
  `,
  styleUrl: './auth-layout.scss',
})
export class ForgotPasswordComponent {
  private readonly auth = inject(AuthStore);
  private readonly toast = inject(ToastService);
  protected readonly sent = signal(false);
  protected readonly loading = signal(false);
  protected readonly form = inject(NonNullableFormBuilder).group({ email: ['', [Validators.required, Validators.email]] });

  submit(): void {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    this.loading.set(true);
    this.auth.forgotPassword(this.form.controls.email.value).subscribe({
      next: () => { this.sent.set(true); this.loading.set(false); },
      error: (e) => { this.loading.set(false); this.toast.fromHttp(e); },
    });
  }
}

@Component({
  selector: 'sf-reset-password',
  imports: [ReactiveFormsModule, RouterLink, LucideDynamicIcon, TranslatePipe],
  template: `
    <div class="single"><form class="center-card card" [formGroup]="form" (ngSubmit)="submit()" novalidate>
      <div class="big-icon"><svg lucideIcon="lock-keyhole" [size]="30" aria-hidden="true"></svg></div>
      <h1>{{ 'auth.reset.title' | t }}</h1>
      @if (!token()) {
        <p class="notice warn" role="alert">{{ 'auth.reset.missingToken' | t }}</p>
        <a class="btn" routerLink="/forgot-password">{{ 'auth.forgot.submit' | t }}</a>
      } @else {
        <div class="field" style="width:100%; text-align:start">
          <label for="r-new">{{ 'auth.reset.new' | t }}</label>
          <input id="r-new" class="input" type="password" formControlName="password" autocomplete="new-password" aria-describedby="r-hint" />
          <div class="strength" aria-hidden="true">@for (i of [1,2,3,4]; track i) { <span [class.on]="strength() >= i"></span> }</div>
          <span id="r-hint" class="hint">{{ 'auth.register.passwordHint' | t }}</span>
          @if (form.controls.password.touched && form.controls.password.invalid) { <span class="error">{{ 'auth.error.weak' | t }}</span> }
        </div>
        <div class="field" style="width:100%; text-align:start">
          <label for="r-confirm">{{ 'auth.reset.confirm' | t }}</label>
          <input id="r-confirm" class="input" type="password" formControlName="confirm" autocomplete="new-password" />
          @if (form.hasError('mismatch') && form.controls.confirm.touched) { <span class="error" role="alert">{{ 'auth.error.mismatch' | t }}</span> }
        </div>
        <p class="xsmall muted">{{ 'auth.reset.sessions' | t }}</p>
        @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
        <button class="btn primary block" type="submit" [disabled]="loading()">{{ 'auth.reset.submit' | t }}</button>
      }
    </form></div>
  `,
  styleUrl: './auth-layout.scss',
})
export class ResetPasswordComponent {
  readonly token = input<string>();
  private readonly auth = inject(AuthStore);
  private readonly router = inject(Router);
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly form = inject(NonNullableFormBuilder).group(
    { password: ['', [Validators.required, strongPassword]], confirm: ['', Validators.required] },
    { validators: matchFields('password', 'confirm') },
  );
  private readonly pw = toSignal(this.form.controls.password.valueChanges, { initialValue: '' });
  protected readonly strength = computed(() => passwordStrength(this.pw()));

  submit(): void {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    this.loading.set(true);
    this.auth.resetPassword(this.token()!, this.form.controls.password.value).subscribe({
      next: () => this.router.navigate(['/login'], { queryParams: { reset: 1 } }),
      error: (e: HttpErrorResponse) => { this.loading.set(false); this.error.set(e.error?.detail ?? translate('common.error.title')); },
    });
  }
}
