import { isProtectedUrl, safeReturnUrl } from './session-policy';

describe('session policy', () => {
  it('knows which areas require a session', () => {
    expect(isProtectedUrl('/student/applications?x=1')).toBe(true);
    expect(isProtectedUrl('/settings')).toBe(true);
    expect(isProtectedUrl('/internships/4')).toBe(false);
    expect(isProtectedUrl('/students-guide')).toBe(false);
  });

  it('rejects open redirects', () => {
    expect(safeReturnUrl('/student')).toBe('/student');
    expect(safeReturnUrl('//evil.example')).toBeNull();
    expect(safeReturnUrl('/\\evil.example')).toBeNull();
    expect(safeReturnUrl('https://evil.example')).toBeNull();
    expect(safeReturnUrl('/login')).toBeNull();
    expect(safeReturnUrl(undefined)).toBeNull();
  });
});
