import { displayLanguage } from '../../../i18n/i18n';
import { TranslatePipe } from '../../../i18n/i18n';
import { Component, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { AdminApi } from '../../../core/api/admin.api';
import { AuditDto, Page } from '../../../core/api/models';
import { SkeletonComponent } from '../../../shared/skeleton.component';

@Component({
  selector: 'sf-admin-audit',
  imports: [TranslatePipe, DatePipe, SkeletonComponent],
  templateUrl: './admin-audit.component.html',
  styleUrl: './admin-audit.component.scss',
})
export class AdminAuditComponent {
  protected readonly displayLanguage = displayLanguage;
  private readonly api = inject(AdminApi);
  protected readonly page = signal<Page<AuditDto> | null>(null);
  constructor() { this.load(0); }
  load(p: number): void { this.api.audit(p).subscribe((r) => this.page.set(r)); }
}
