import { displayLanguage } from '../../../i18n/i18n';
import { TranslatePipe } from '../../../i18n/i18n';
import { Component, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { AdminApi } from '../../../core/api/admin.api';
import { ReportDto } from '../../../core/api/models';
import { ToastService } from '../../../core/ui/toast.service';
import { DialogService } from '../../../shared/dialog.service';
import { SkeletonComponent } from '../../../shared/skeleton.component';
import { EmptyStateComponent } from '../../../shared/empty-state.component';

@Component({
  selector: 'sf-admin-reports',
  imports: [TranslatePipe, DatePipe, RouterLink, SkeletonComponent, EmptyStateComponent],
  templateUrl: './admin-reports.component.html',
  styleUrl: './admin-reports.component.scss',
})
export class AdminReportsComponent {
  protected readonly displayLanguage = displayLanguage;
  private readonly api = inject(AdminApi);
  private readonly toast = inject(ToastService);
  private readonly dialogs = inject(DialogService);
  protected readonly items = signal<ReportDto[] | null>(null);
  constructor() { this.load(); }
  async resolve(r: ReportDto, status: 'RESOLVED' | 'DISMISSED'): Promise<void> {
    const resolution = await this.dialogs.prompt({ title: status === 'RESOLVED' ? 'Resolve report' : 'Dismiss report', message: 'Describe the action taken (kept in the audit log).', inputLabel: 'Resolution', inputRequired: true, confirmLabel: status === 'RESOLVED' ? 'Resolve' : 'Dismiss' });
    if (!resolution) return;
    this.api.resolve(r.id, status, resolution).subscribe({ next: () => { this.toast.success('Report updated'); this.load(); }, error: (e) => this.toast.fromHttp(e) });
  }
  private load(): void { this.api.reports().subscribe((r) => this.items.set(r)); }
}
