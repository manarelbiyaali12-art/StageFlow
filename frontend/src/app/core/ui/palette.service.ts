import { Injectable, signal } from '@angular/core';

/** Lets any button (topbar, navbar) open the global command palette. */
@Injectable({ providedIn: 'root' })
export class PaletteService {
  readonly open = signal(false);
}
