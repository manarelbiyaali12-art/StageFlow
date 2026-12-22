import { TranslatePipe } from '../../../i18n/i18n';
import { Component, computed, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { LucideDynamicIcon } from '@lucide/angular';
import { AdminApi } from '../../../core/api/admin.api';
import { CatalogStore } from '../../../core/api/catalog.store';
import { SKILL_FAMILY } from '../../../core/api/labels';
import { ToastService } from '../../../core/ui/toast.service';

@Component({
  selector: 'sf-admin-catalog',
  imports: [TranslatePipe, FormsModule, LucideDynamicIcon],
  templateUrl: './admin-catalog.component.html',
})
export class AdminCatalogComponent {
  private readonly api = inject(AdminApi);
  private readonly toast = inject(ToastService);
  protected readonly catalog = inject(CatalogStore);
  protected readonly families = Object.keys(SKILL_FAMILY);
  protected readonly familyLabel = SKILL_FAMILY;
  protected skillName = ''; protected family = 'FRONTEND'; protected catName = '';
  protected readonly byFamily = computed(() => { const m = new Map<string, { id: number; name: string }[]>(); for (const s of this.catalog.skills()) m.set(s.family, [...(m.get(s.family) ?? []), s]); return m; });
  constructor() { this.catalog.load(true); }
  addSkill(): void { this.api.addSkill(this.skillName.trim(), this.family).subscribe({ next: (s) => { this.catalog.skills.update((l) => [...l, s]); this.skillName = ''; this.toast.success('Skill added'); }, error: (e) => this.toast.fromHttp(e) }); }
  addCategory(): void { this.api.addCategory(this.catName.trim()).subscribe({ next: (c) => { this.catalog.categories.update((l) => [...l, c]); this.catName = ''; this.toast.success('Category added'); }, error: (e) => this.toast.fromHttp(e) }); }
}
