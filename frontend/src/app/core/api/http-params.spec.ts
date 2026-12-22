import { toParams } from './http-params';

describe('toParams', () => {
  it('drops empty filters so the URL stays clean', () => {
    const p = toParams({ q: 'angular', city: '', paid: false, page: 0, skillId: null, level: undefined });
    expect(p.keys().sort()).toEqual(['page', 'q']);
    expect(p.get('page')).toBe('0');
  });
});
