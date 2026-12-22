import { displayLanguage } from '../../../i18n/i18n';
import { TranslatePipe } from '../../../i18n/i18n';
import { Component, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { LucideDynamicIcon } from '@lucide/angular';
import { AdminApi } from '../../../core/api/admin.api';
import { AdminCompany } from '../../../core/api/models';
import { ToastService } from '../../../core/ui/toast.service';
import { DialogService } from '../../../shared/dialog.service';
import { SkeletonComponent } from '../../../shared/skeleton.component';

@Component({
  selector: 'sf-admin-companies',
  imports: [TranslatePipe, DatePipe, RouterLink, LucideDynamicIcon, SkeletonComponent],
  templateUrl: './admin-companies.component.html',
})
export class AdminCompaniesComponent {
  protected readonly displayLanguage = displayLanguage;
  private readonly api = inject(AdminApi);
  private readonly toast = inject(ToastService);
  private readonly dialogs = inject(DialogService);
  protected readonly items = signal<AdminCompany[] | null>(null);
  constructor() { this.api.companies().subscribe((c) => this.items.set(c)); }
  async verify(c: AdminCompany): Promise<void> {
    if (!(await this.dialogs.confirm({ title: `Verify ${c.name}?`, message: 'Confirm you checked this organisation is genuine. The badge is visible to all students.', confirmLabel: 'Verify' }))) return;
    this.api.verify(c.id).subscribe({ next: () => { this.items.update((l) => l!.map((x) => (x.id === c.id ? { ...x, verified: true } : x))); this.toast.success('Company verified'); }, error: (e) => this.toast.fromHttp(e) });
  }
}
