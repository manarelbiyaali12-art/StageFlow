import { TranslatePipe } from '../i18n/i18n';
import { Component, Injectable, inject, signal } from '@angular/core';
import { Dialog, DialogRef, DIALOG_DATA } from '@angular/cdk/dialog';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';

export interface ConfirmOptions {
  title: string; message: string; confirmLabel?: string; danger?: boolean;
  /** If set, the dialog asks for a text (e.g. a reason) and resolves with it. */
  inputLabel?: string; inputRequired?: boolean; inputPlaceholder?: string;
}

@Component({
  selector: 'sf-confirm-dialog',
  imports: [TranslatePipe, FormsModule],
  template: `
    <div class="dialog" role="alertdialog" [attr.aria-labelledby]="'dlg-title'">
      <div class="dialog-head"><h3 id="dlg-title">{{ data.title }}</h3></div>
      <div class="dialog-body stack">
        <p class="muted">{{ data.message }}</p>
        @if (data.inputLabel) {
          <div class="field">
            <label for="dlg-input">{{ data.inputLabel }}</label>
            <textarea id="dlg-input" class="textarea" [(ngModel)]="text" [placeholder]="data.inputPlaceholder ?? ''" maxlength="500" cdkFocusInitial></textarea>
          </div>
        }
      </div>
      <div class="dialog-foot">
        <button class="btn ghost" type="button" (click)="ref.close(undefined)">{{ 'common.cancel' | t }}</button>
        <button class="btn" [class.primary]="!data.danger" [class.danger]="data.danger" type="button"
                [disabled]="data.inputRequired && !text().trim()" (click)="ref.close(data.inputLabel ? text() : true)">
          {{ data.confirmLabel ?? 'Confirm' }}
        </button>
      </div>
    </div>
  `,
})
export class ConfirmDialogComponent {
  protected readonly data = inject<ConfirmOptions>(DIALOG_DATA);
  protected readonly ref = inject<DialogRef<string | boolean | undefined>>(DialogRef);
  protected readonly text = signal('');
}

/** Promise-based confirmation for sensitive actions (reject, withdraw, suspend...). */
@Injectable({ providedIn: 'root' })
export class DialogService {
  private readonly dialog = inject(Dialog);

  async confirm(opts: ConfirmOptions): Promise<boolean> {
    const ref = this.dialog.open<string | boolean | undefined>(ConfirmDialogComponent, { data: opts, panelClass: 'sf-dialog-panel', backdropClass: 'cdk-overlay-dark-backdrop' });
    return !!(await firstValueFrom(ref.closed));
  }

  /** Resolves with the typed text, or null if cancelled. */
  async prompt(opts: ConfirmOptions): Promise<string | null> {
    const ref = this.dialog.open<string | boolean | undefined>(ConfirmDialogComponent, { data: opts, panelClass: 'sf-dialog-panel', backdropClass: 'cdk-overlay-dark-backdrop' });
    const r = await firstValueFrom(ref.closed);
    return typeof r === 'string' ? r : null;
  }
}
