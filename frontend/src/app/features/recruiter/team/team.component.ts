import { displayLanguage } from '../../../i18n/i18n';
import { Component, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { LucideDynamicIcon } from '@lucide/angular';
import { AccountApi } from '../../../core/api/account.api';
import { InvitationDto, TeamMemberDto } from '../../../core/api/models';
import { ToastService } from '../../../core/ui/toast.service';
import { TranslateDynamicPipe, TranslatePipe, translate } from '../../../i18n/i18n';
import { loadState } from '../../../shared/async-state';
import { AvatarComponent } from '../../../shared/avatar.component';
import { DialogService } from '../../../shared/dialog.service';
import { ErrorStateComponent } from '../../../shared/error-state.component';
import { SkeletonComponent } from '../../../shared/skeleton.component';

/** Recruiting team management. Owners invite/remove/promote; members get a read-only view. */
@Component({
  selector: 'sf-team',
  imports: [DatePipe, ReactiveFormsModule, LucideDynamicIcon, TranslatePipe, TranslateDynamicPipe, AvatarComponent, ErrorStateComponent, SkeletonComponent],
  templateUrl: './team.component.html',
  styleUrl: './team.component.scss',
})
export class TeamComponent {
  protected readonly displayLanguage = displayLanguage;
  private readonly api = inject(AccountApi);
  private readonly toast = inject(ToastService);
  private readonly dialogs = inject(DialogService);
  protected readonly team = loadState(() => this.api.team());
  protected readonly sending = signal(false);
  protected readonly form = inject(NonNullableFormBuilder).group({
    email: ['', [Validators.required, Validators.email]],
    role: ['MEMBER' as 'OWNER' | 'MEMBER', Validators.required],
  });

  invite(): void {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    const { email, role } = this.form.getRawValue();
    this.sending.set(true);
    this.api.invite(email, role).subscribe({
      next: () => { this.sending.set(false); this.form.reset({ email: '', role: 'MEMBER' }); this.toast.success(translate('team.inviteSent', { email })); this.team.reload(); },
      error: (e) => { this.sending.set(false); this.toast.fromHttp(e); },
    });
  }

  revoke(i: InvitationDto): void {
    this.api.revokeInvitation(i.id).subscribe({ next: () => this.team.reload(), error: (e) => this.toast.fromHttp(e) });
  }

  setRole(m: TeamMemberDto, role: 'OWNER' | 'MEMBER'): void {
    this.api.changeRole(m.id, role).subscribe({ next: () => this.team.reload(), error: (e) => this.toast.fromHttp(e) });
  }

  async remove(m: TeamMemberDto): Promise<void> {
    const ok = await this.dialogs.confirm({ title: translate('team.remove'), message: translate('team.removeConfirm', { name: m.fullName }),
      confirmLabel: translate('team.remove'), danger: true });
    if (!ok) return;
    this.api.removeMember(m.id).subscribe({ next: () => this.team.reload(), error: (e) => this.toast.fromHttp(e) });
  }
}
