import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { Subject, of, throwError } from 'rxjs';
import { loadState, messageOf } from './async-state';

describe('loadState', () => {
  it('goes loading -> data', () => {
    const subject = new Subject<number>();
    const s = TestBed.runInInjectionContext(() => loadState(() => subject));
    expect(s.loading()).toBe(true);
    subject.next(42);
    expect(s.loading()).toBe(false);
    expect(s.data()).toBe(42);
  });

  it('exposes the server message on error and can retry', () => {
    let fail = true;
    const s = TestBed.runInInjectionContext(() =>
      loadState(() => (fail ? throwError(() => new HttpErrorResponse({ status: 500, error: { detail: 'Boom' } })) : of('ok'))));
    expect(s.error()).toBe('Boom');
    fail = false;
    s.reload();
    expect(s.error()).toBeNull();
    expect(s.data()).toBe('ok');
  });

  it('maps network errors (status 0) to a friendly message', () => {
    expect(messageOf(new HttpErrorResponse({ status: 0 }))).toContain('server');
  });
});
