/** URL areas that require a session. Used to decide whether losing the session must redirect to /login. */
export const PROTECTED_PREFIXES = ['/student', '/recruiter', '/admin', '/settings'] as const;

export function isProtectedUrl(url: string): boolean {
  const path = url.split('?')[0];
  return PROTECTED_PREFIXES.some((p) => path === p || path.startsWith(p + '/'));
}

/** Only same-app relative paths are accepted as post-login destinations (prevents open redirects). */
export function safeReturnUrl(url: string | null | undefined): string | null {
  if (!url || !url.startsWith('/') || url.startsWith('//') || url.startsWith('/\\')) return null;
  if (url.startsWith('/login') || url.startsWith('/register')) return null;
  return url;
}
