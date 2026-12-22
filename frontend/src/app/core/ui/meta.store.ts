import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';

/** Knows whether the backend runs with the fictional demo dataset (to show an honest banner). */
@Injectable({ providedIn: 'root' })
export class MetaStore {
  private readonly http = inject(HttpClient);
  readonly demoMode = signal(false);

  load(): void {
    this.http.get<{ demoMode: boolean }>('/api/v1/meta').subscribe({ next: (m) => this.demoMode.set(m.demoMode), error: () => {} });
  }
}
