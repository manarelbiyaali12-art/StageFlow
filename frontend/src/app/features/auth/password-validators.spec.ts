import { FormControl, FormGroup } from '@angular/forms';
import { firstValueFrom, of, Observable } from 'rxjs';
import { invitedEmailValidator, matchFields, passwordStrength, strongPassword } from './password-validators';

describe('custom validators', () => {
  it('strongPassword mirrors the backend rule', () => {
    expect(strongPassword(new FormControl('short1'))).toEqual({ weak: true });
    expect(strongPassword(new FormControl('onlyletterslong'))).toEqual({ weak: true });
    expect(strongPassword(new FormControl('Password123'))).toBeNull();
  });

  it('matchFields is a cross-field (group) validator', () => {
    const g = new FormGroup({ password: new FormControl('Password123'), confirm: new FormControl('Password124') }, { validators: matchFields('password', 'confirm') });
    expect(g.hasError('mismatch')).toBe(true);
    g.controls.confirm.setValue('Password123');
    expect(g.hasError('mismatch')).toBe(false);
  });

  it('passwordStrength scores 0..4', () => {
    expect(passwordStrength('')).toBe(0);
    expect(passwordStrength('Password123!xyz')).toBe(4);
  });

  it('async invitedEmailValidator compares with the invited address (case-insensitive)', async () => {
    const v = invitedEmailValidator(() => of('Invited@Company.test'));
    expect(await firstValueFrom(v(new FormControl('invited@company.test')) as Observable<unknown>)).toBeNull();
    expect(await firstValueFrom(v(new FormControl('other@company.test')) as Observable<unknown>)).toEqual({ invitationEmail: true });
  });
});
