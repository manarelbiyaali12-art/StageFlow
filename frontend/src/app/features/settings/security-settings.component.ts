import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { LucideDynamicIcon } from '@lucide/angular';
import { AccountApi } from '../../core/api/account.api';
import { AccountSession } from '../../core/api/models';
import { AuthStore } from '../../core/auth/auth.store';
import { DialogService } from '../../shared/dialog.service';
import { ToastService } from '../../core/ui/toast.service';
import { TranslatePipe, translate } from '../../i18n/i18n';
import { loadState } from '../../shared/async-state';
import { ErrorStateComponent } from '../../shared/error-state.component';
import { SkeletonComponent } from '../../shared/skeleton.component';
import { TimeAgoPipe } from '../../shared/time-ago.pipe';
import { matchFields, strongPassword } from '../auth/password-validators';

/**
 * Account security for every role: active sessions (server-side, revocable) and password change.
 * Nothing here is decided client-side: the backend checks ownership of every session id and the current password.
 */
@Component({
  selector: 'sf-security-settings',
  imports: [ReactiveFormsModule, DatePipe, LucideDynamicIcon, TranslatePipe, TimeAgoPipe, ErrorStateComponent, SkeletonComponent],
  templateUrl: './security-settings.component.html',
  styles: `
    .sessions { list-style: none; padding: 0; margin: 0; display: flex; flex-direction: column; gap: 12px; }
    .sessions li { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; }
    .sessions .grow { flex: 1 1 200px; min-width: 0; }
    .actions { display: flex; gap: 8px; flex-wrap: wrap; }
  `,
})
export class SecuritySettingsComponent {
  private readonly api = inject(AccountApi);
  private readonly toast = inject(ToastService);
  private readonly dialog = inject(DialogService);
  private readonly auth = inject(AuthStore);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly sessions = loadState(() => this.api.sessions());
  protected readonly deletion = loadState(() => this.api.deletionStatus());
  protected readonly busy = signal(false);
  protected readonly wrongDeletePassword = signal(false);
  protected readonly wrongCurrent = signal(false);
  protected readonly otherCount = computed(() => (this.sessions.data() ?? []).filter((s) => !s.current).length);

  protected readonly form = this.fb.group(
    {
      currentPassword: ['', Validators.required],
      newPassword: ['', [Validators.required, strongPassword]],
      confirm: ['', Validators.required],
    },
    { validators: matchFields('newPassword', 'confirm') },
  );

  protected readonly deleteForm = this.fb.group({ password: ['', Validators.required] });

  protected downloadData(): void {
    this.busy.set(true);
    this.api.exportData().subscribe({
      next: (blob) => {
        this.busy.set(false);
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url; a.download = 'stageflow-my-data.json'; a.click();
        URL.revokeObjectURL(url);
      },
      error: (e) => { this.busy.set(false); this.toast.fromHttp(e); },
    });
  }

  protected requestDeletion(): void {
    this.wrongDeletePassword.set(false);
    if (this.deleteForm.invalid) { this.deleteForm.markAllAsTouched(); return; }
    this.busy.set(true);
    this.api.requestDeletion(this.deleteForm.getRawValue().password).subscribe({
      next: () => { this.busy.set(false); this.deleteForm.reset(); this.toast.success(translate('security.deleteRequested')); this.deletion.reload(); },
      error: (e: unknown) => {
        this.busy.set(false);
        if (e instanceof HttpErrorResponse && (e.error as { code?: string } | null)?.code === 'wrong-current-password') this.wrongDeletePassword.set(true);
        else this.toast.fromHttp(e); // includes the 409 messages (last company owner, admin)
      },
    });
  }

  protected cancelDeletion(): void {
    this.busy.set(true);
    this.api.cancelDeletion().subscribe({
      next: () => { this.busy.set(false); this.toast.success(translate('security.deleteCancelled')); this.deletion.reload(); },
      error: (e) => { this.busy.set(false); this.toast.fromHttp(e); },
    });
  }

  /** The backend sends a language-neutral label; only the fallback needs translating. */
  protected deviceName(s: AccountSession): string {
    return s.device === 'Unknown device' ? translate('security.unknownDevice') : s.device;
  }

  protected revoke(s: AccountSession): void {
    this.run(this.api.revokeSession(s.id), 'security.revoked');
  }

  protected async revokeOthers(): Promise<void> {
    const ok = await this.dialog.confirm({
      title: translate('security.revokeOthers'), message: translate('security.revokeOthersConfirm'),
      confirmLabel: translate('security.revokeOthers'), danger: true,
    });
    if (ok) this.run(this.api.revokeOtherSessions(), 'security.revoked');
  }

  protected async revokeAll(): Promise<void> {
    const ok = await this.dialog.confirm({
      title: translate('security.revokeAll'), message: translate('security.revokeAllConfirm'),
      confirmLabel: translate('security.revokeAll'), danger: true,
    });
    if (!ok) return;
    this.busy.set(true);
    this.api.revokeAllSessions().subscribe({
      next: () => { this.busy.set(false); this.auth.logout(); }, // the server already ended this session too
      error: (e) => { this.busy.set(false); this.toast.fromHttp(e); },
    });
  }

  protected changePassword(): void {
    this.wrongCurrent.set(false);
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    const { currentPassword, newPassword } = this.form.getRawValue();
    this.busy.set(true);
    this.api.changePassword(currentPassword, newPassword).subscribe({
      next: () => {
        this.busy.set(false);
        this.form.reset();
        this.toast.success(translate('security.passwordChanged'));
        this.sessions.reload();
      },
      error: (e: unknown) => {
        this.busy.set(false);
        if (e instanceof HttpErrorResponse && (e.error as { code?: string } | null)?.code === 'wrong-current-password') {
          this.wrongCurrent.set(true);
        } else {
          this.toast.fromHttp(e);
        }
      },
    });
  }

  private run(request: ReturnType<AccountApi['revokeSession']>, successKey: 'security.revoked'): void {
    this.busy.set(true);
    request.subscribe({
      next: () => { this.busy.set(false); this.toast.success(translate(successKey)); this.sessions.reload(); },
      error: (e) => { this.busy.set(false); this.toast.fromHttp(e); this.sessions.reload(); },
    });
  }
}
