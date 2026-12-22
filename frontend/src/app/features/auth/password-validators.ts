import { AbstractControl, AsyncValidatorFn, ValidationErrors, ValidatorFn } from '@angular/forms';
import { Observable, catchError, map, of } from 'rxjs';

/** Mirrors the backend rule (>= 10 chars, letters AND digits). The backend remains the authority. */
export const strongPassword: ValidatorFn = (c: AbstractControl): ValidationErrors | null => {
  const v: string = c.value ?? '';
  return v.length >= 10 && /[A-Za-z]/.test(v) && /\d/.test(v) ? null : { weak: true };
};

/** Cross-field validator placed on the FormGroup: both password fields must be equal. */
export function matchFields(a: string, b: string): ValidatorFn {
  return (group: AbstractControl): ValidationErrors | null => {
    const x = group.get(a)?.value;
    const y = group.get(b)?.value;
    return x && y && x !== y ? { mismatch: true } : null;
  };
}

/** 0..4 strength meter (UX only). */
export function passwordStrength(v: string): number {
  return [v.length >= 10, /[A-Z]/.test(v) && /[a-z]/.test(v), /\d/.test(v), /[^A-Za-z0-9]/.test(v) || v.length >= 14].filter(Boolean).length;
}

/**
 * ASYNC validator: when registering through an invitation, the e-mail must be the invited address.
 * It asks the server (invitation preview) — a legitimate async check because the truth lives on the backend.
 * Note: we deliberately do NOT offer an "is this e-mail already registered?" async check on the normal
 * sign-up form: it would let anyone enumerate accounts (OWASP). The server answers 409 on submit instead.
 */
export function invitedEmailValidator(lookup: () => Observable<string | null>): AsyncValidatorFn {
  return (c: AbstractControl): Observable<ValidationErrors | null> =>
    lookup().pipe(
      map((invited) => (!invited || !c.value || invited.toLowerCase() === String(c.value).trim().toLowerCase() ? null : { invitationEmail: true })),
      catchError(() => of(null)),
    );
}
