import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { forkJoin } from 'rxjs';
import { Category, Skill } from './models';

/**
 * Reference data cached once per session in signals.
 * A plain service + signals is enough here — no need for NgRx.
 */
@Injectable({ providedIn: 'root' })
export class CatalogStore {
  private readonly http = inject(HttpClient);
  readonly skills = signal<Skill[]>([]);
  readonly categories = signal<Category[]>([]);
  readonly skillsById = computed(() => new Map(this.skills().map((s) => [s.id, s])));
  private loaded = false;

  load(force = false): void {
    if (this.loaded && !force) return;
    this.loaded = true;
    forkJoin({ skills: this.http.get<Skill[]>('/api/v1/catalog/skills'), categories: this.http.get<Category[]>('/api/v1/catalog/categories') }).subscribe({
      next: ({skills,categories}) => { this.skills.set(skills); this.categories.set(categories); }, error: () => { this.loaded = false; },
    });
  }
}
