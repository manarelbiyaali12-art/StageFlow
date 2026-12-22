import { displayLanguage } from '../../../i18n/i18n';
import { TranslatePipe } from '../../../i18n/i18n';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Component, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Subject, debounceTime } from 'rxjs';
import { LucideDynamicIcon } from '@lucide/angular';
import { AdminApi } from '../../../core/api/admin.api';
import { Page, UserSummary } from '../../../core/api/models';
import { ToastService } from '../../../core/ui/toast.service';
import { DialogService } from '../../../shared/dialog.service';
import { SkeletonComponent } from '../../../shared/skeleton.component';
import { AvatarComponent } from '../../../shared/avatar.component';
import { TimeAgoPipe } from '../../../shared/time-ago.pipe';

@Component({
  selector: 'sf-admin-users',
  imports: [TranslatePipe, FormsModule, DatePipe, LucideDynamicIcon, AvatarComponent, SkeletonComponent, TimeAgoPipe],
  templateUrl: './admin-users.component.html',
})
export class AdminUsersComponent {
  protected readonly roleLabels = { STUDENT: 'ui.71ad6e5b60a0', RECRUITER: 'ui.85620639f7fb', ADMIN: 'ui.b521caa6e1db' } as const;
  protected readonly displayLanguage = displayLanguage;
  private readonly api = inject(AdminApi);
  private readonly toast = inject(ToastService);
  private readonly dialogs = inject(DialogService);
  protected readonly page = signal<Page<UserSummary> | null>(null);
  protected readonly q = signal(''); protected readonly role = signal(''); protected readonly status = signal('');
  protected readonly search$ = new Subject<void>();
  constructor() { this.load(0); this.search$.pipe(debounceTime(300), takeUntilDestroyed()).subscribe(() => this.load(0)); }
  load(p: number): void { this.api.users(this.q(), this.role(), this.status(), p).subscribe((r) => this.page.set(r)); }
  async suspend(u: UserSummary): Promise<void> {
    const reason = await this.dialogs.prompt({ title: `Suspend ${u.fullName}?`, message: 'They will be logged out and unable to use StageFlow until reactivated.', inputLabel: 'Reason (audit log)', inputRequired: true, confirmLabel: 'Suspend', danger: true });
    if (!reason) return;
    this.api.suspend(u.id, reason).subscribe({ next: (x) => { this.update(x); this.toast.success('Account suspended'); }, error: (e) => this.toast.fromHttp(e) });
  }
  reactivate(u: UserSummary): void { this.api.reactivate(u.id).subscribe({ next: (x) => { this.update(x); this.toast.success('Account reactivated'); }, error: (e) => this.toast.fromHttp(e) }); }
  private update(x: UserSummary): void { this.page.update((p) => (p ? { ...p, content: p.content.map((u) => (u.id === x.id ? x : u)) } : p)); }
}
