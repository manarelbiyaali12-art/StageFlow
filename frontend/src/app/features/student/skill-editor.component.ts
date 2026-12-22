import { TranslatePipe } from '../../i18n/i18n';
import { Component, computed, inject, model, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { LucideDynamicIcon } from '@lucide/angular';
import { CatalogStore } from '../../core/api/catalog.store';
import { SKILL_FAMILY, SKILL_LEVEL } from '../../core/api/labels';

export interface EditableSkill { skillId: number; name: string; level: number; }

/** Two-way bound skill list (model() signal): pick from the catalog, set a 1..5 level. */
@Component({
  selector: 'sf-skill-editor',
  imports: [TranslatePipe, FormsModule, LucideDynamicIcon],
  templateUrl: './skill-editor.component.html',
  styleUrl: './skill-editor.component.scss',
})
export class SkillEditorComponent {
  private readonly catalog = inject(CatalogStore);
  readonly skills = model<EditableSkill[]>([]);
  protected readonly q = signal('');
  protected readonly family = SKILL_FAMILY;
  protected readonly levelLabel = SKILL_LEVEL;

  protected readonly suggestions = computed(() => {
    const q = this.q().toLowerCase().trim();
    const have = new Set(this.skills().map((s) => s.skillId));
    return this.catalog.skills().filter((s) => !have.has(s.id) && s.name.toLowerCase().includes(q)).slice(0, 8);
  });

  constructor() { this.catalog.load(); }

  add(skillId: number, name: string): void {
    this.skills.update((list) => [...list, { skillId, name, level: 3 }]);
    this.q.set('');
  }
  remove(id: number): void { this.skills.update((list) => list.filter((s) => s.skillId !== id)); }
  setLevel(id: number, level: number): void { this.skills.update((list) => list.map((s) => (s.skillId === id ? { ...s, level } : s))); }
}
