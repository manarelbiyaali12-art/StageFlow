import { ar } from './ar';
import { en } from './en';
import { fr } from './fr';
import { es } from './es';
import { translate } from './i18n';

describe('i18n', () => {
  it('every language defines exactly the English keys (also enforced at compile time)', () => {
    expect(Object.keys(fr).sort()).toEqual(Object.keys(en).sort());
    expect(Object.keys(ar).sort()).toEqual(Object.keys(en).sort());
    expect(Object.keys(es).sort()).toEqual(Object.keys(en).sort());
  });

  it('no translation is empty', () => {
    for (const d of [en, fr, ar, es]) for (const v of Object.values(d)) expect(v.trim().length).toBeGreaterThan(0);
  });

  it('replaces {placeholders}', () => {
    expect(translate('team.inviteSent', { email: 'x@y.z' })).toContain('x@y.z');
  });

  it('keeps placeholders in every language', () => {
    for (const [k, v] of Object.entries(en)) {
      const ph = (v.match(/\{\w+\}/g) ?? []).sort();
      expect((fr[k as keyof typeof en].match(/\{\w+\}/g) ?? []).sort()).toEqual(ph);
      expect((ar[k as keyof typeof en].match(/\{\w+\}/g) ?? []).sort()).toEqual(ph);
      expect((es[k as keyof typeof en].match(/\{\w+\}/g) ?? []).sort()).toEqual(ph);
    }
  });
});
