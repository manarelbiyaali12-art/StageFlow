import { Component, OnInit, inject, input, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { LucideDynamicIcon } from '@lucide/angular';
import { AccountApi } from '../../core/api/account.api';
import { InvitationPreview } from '../../core/api/models';
import { AuthStore } from '../../core/auth/auth.store';
import { ToastService } from '../../core/ui/toast.service';
import { TranslateDynamicPipe, TranslatePipe, translate } from '../../i18n/i18n';

/** /invitations/accept?token=… — joins a recruiting team (new account or existing recruiter account). */
@Component({
  selector: 'sf-invitation-accept',
  imports: [RouterLink, LucideDynamicIcon, TranslatePipe, TranslateDynamicPipe],
  template: `
    <div class="single"><div class="center-card card" aria-live="polite">
      <div class="big-icon"><svg lucideIcon="users" [size]="30" aria-hidden="true"></svg></div>
      <h1>{{ 'invite.title' | t }}</h1>
      @if (invalid()) {
        <p class="notice warn" role="alert">{{ 'invite.invalid' | t }}</p>
      } @else if (preview(); as p) {
        <p class="muted">{{ 'invite.text' | t: { company: p.companyName, email: p.email, role: ('team.role.' + p.role) | td } }}</p>
        @if (auth.user(); as me) {
          <button class="btn primary" type="button" (click)="accept()" [disabled]="busy()">{{ 'invite.accept' | t }}</button>
        } @else if (p.accountExists) {
          <a class="btn primary" routerLink="/login" [queryParams]="{ returnUrl: '/invitations/accept?token=' + token() }">{{ 'invite.loginFirst' | t }}</a>
        } @else {
          <a class="btn primary" routerLink="/register" [queryParams]="{ invitation: token() }">{{ 'invite.createAccount' | t }}</a>
        }
      } @else { <p class="muted">{{ 'common.loading' | t }}</p> }
    </div></div>
  `,
  styleUrl: './auth-layout.scss',
})
export class InvitationAcceptComponent implements OnInit {
  readonly token = input<string>();
  private readonly api = inject(AccountApi);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);
  protected readonly auth = inject(AuthStore);
  protected readonly preview = signal<InvitationPreview | null>(null);
  protected readonly invalid = signal(false);
  protected readonly busy = signal(false);

  ngOnInit(): void {
    const token = this.token();
    if (!token) { this.invalid.set(true); return; }
    this.api.previewInvitation(token).subscribe({
      next: (p) => (p.status === 'PENDING' ? this.preview.set(p) : this.invalid.set(true)),
      error: () => this.invalid.set(true),
    });
  }

  accept(): void {
    this.busy.set(true);
    this.api.acceptInvitation(this.token()!).subscribe({
      next: () => { this.toast.success(translate('invite.accepted')); this.auth.reloadMe(); this.router.navigateByUrl('/recruiter'); },
      error: (e) => { this.busy.set(false); this.toast.fromHttp(e); },
    });
  }
}
