import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideLucideIcons } from '@lucide/angular';
import { ICONS } from '../../icons';
import { AccountSession } from '../../core/api/models';
import { AuthStore } from '../../core/auth/auth.store';
import { DialogService } from '../../shared/dialog.service';
import { SecuritySettingsComponent } from './security-settings.component';

const SESSIONS: AccountSession[] = [
  { id: 'sid-current', device: 'Chrome · Windows', createdAt: '2026-11-01T10:00:00Z', lastActiveAt: '2026-11-27T09:00:00Z', current: true },
  { id: 'sid-phone', device: 'Unknown device', createdAt: '2026-11-10T10:00:00Z', lastActiveAt: '2026-11-20T09:00:00Z', current: false },
];

describe('SecuritySettingsComponent', () => {
  let ctrl: HttpTestingController;
  const logout = vi.fn();
  const confirm = vi.fn().mockResolvedValue(true);

  function setup() {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(), provideHttpClientTesting(), provideLucideIcons(...ICONS),
        { provide: AuthStore, useValue: { logout } },
        { provide: DialogService, useValue: { confirm } },
      ],
    });
    ctrl = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(SecuritySettingsComponent);
    fixture.detectChanges();
    ctrl.expectOne('/api/v1/account/sessions').flush(SESSIONS);
    ctrl.expectOne('/api/v1/account/deletion').flush({ requested: false, requestedAt: null, scheduledAt: null });
    fixture.detectChanges();
    return fixture;
  }

  afterEach(() => { ctrl.verify(); logout.mockClear(); confirm.mockClear(); });

  it('lists sessions, marks the current device and offers "sign out" only for the others', () => {
    const el: HTMLElement = setup().nativeElement;
    const items = el.querySelectorAll('.sessions li');
    expect(items.length).toBe(2);
    expect(items[0].textContent).toContain('Chrome · Windows');
    expect(items[0].querySelector('button')).toBeNull();
    expect(items[1].querySelector('button')).not.toBeNull();
  });

  it('never shows an IP address or a raw user agent', () => {
    const text = (setup().nativeElement as HTMLElement).textContent ?? '';
    expect(text).not.toMatch(/\b\d{1,3}\.\d{1,3}\.\d{1,3}\.\d{1,3}\b/);
    expect(text).not.toContain('Mozilla');
  });

  it('revokes one session with DELETE then reloads the list', () => {
    const fixture = setup();
    (fixture.nativeElement as HTMLElement).querySelectorAll<HTMLButtonElement>('.sessions li')[1].querySelector('button')!.click();
    ctrl.expectOne((r) => r.method === 'DELETE' && r.url === '/api/v1/account/sessions/sid-phone').flush(null, { status: 204, statusText: 'No Content' });
    ctrl.expectOne('/api/v1/account/sessions').flush([SESSIONS[0]]);
  });

  it('"sign out everywhere" asks for confirmation, calls the API, then logs out locally', async () => {
    const fixture = setup();
    const buttons = (fixture.nativeElement as HTMLElement).querySelectorAll<HTMLButtonElement>('.actions button');
    buttons[1].click();
    await Promise.resolve(); await Promise.resolve();
    expect(confirm).toHaveBeenCalledOnce();
    ctrl.expectOne((r) => r.method === 'POST' && r.url === '/api/v1/account/sessions/revoke-all').flush(null, { status: 204, statusText: 'No Content' });
    expect(logout).toHaveBeenCalledOnce();
  });

  it('does not call the API when the confirmation is declined', async () => {
    confirm.mockResolvedValueOnce(false);
    const fixture = setup();
    (fixture.nativeElement as HTMLElement).querySelectorAll<HTMLButtonElement>('.actions button')[0].click();
    await Promise.resolve(); await Promise.resolve();
    ctrl.expectNone('/api/v1/account/sessions/revoke-others');
  });

  it('change password: mismatching fields never reach the server', () => {
    const fixture = setup();
    const c = fixture.componentInstance as unknown as { form: SecuritySettingsComponent['form' & keyof SecuritySettingsComponent]; changePassword(): void };
    const form = (c as any).form;
    form.setValue({ currentPassword: 'Password123', newPassword: 'NewPassword456', confirm: 'Different789' });
    c.changePassword();
    ctrl.expectNone('/api/v1/account/change-password');
  });

  it('change password: a wrong current password is shown as a field error, not as a session expiry', () => {
    const fixture = setup();
    const c = fixture.componentInstance as any;
    c.form.setValue({ currentPassword: 'WrongPassword1', newPassword: 'NewPassword456', confirm: 'NewPassword456' });
    c.changePassword();
    ctrl.expectOne('/api/v1/account/change-password').flush({ code: 'wrong-current-password', detail: 'x' }, { status: 400, statusText: 'Bad Request' });
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).querySelector('#sec-current-err')?.textContent?.trim()).not.toBe('');
    expect(logout).not.toHaveBeenCalled();
  });

  it('deletion: asks for the password, then shows the scheduled date and lets the user cancel', () => {
    const fixture = setup();
    const c = fixture.componentInstance as any;
    c.deleteForm.setValue({ password: 'Password123' });
    c.requestDeletion();
    ctrl.expectOne((r) => r.method === 'POST' && r.url === '/api/v1/account/deletion').flush({ requested: true, requestedAt: '2026-11-28T10:00:00Z', scheduledAt: '2026-12-12T10:00:00Z' });
    ctrl.expectOne('/api/v1/account/deletion').flush({ requested: true, requestedAt: '2026-11-28T10:00:00Z', scheduledAt: '2026-12-12T10:00:00Z' });
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('#delete-title')!.parentElement!.textContent).toContain('2026');
    c.cancelDeletion();
    ctrl.expectOne((r) => r.method === 'DELETE' && r.url === '/api/v1/account/deletion').flush(null, { status: 204, statusText: 'No Content' });
    ctrl.expectOne('/api/v1/account/deletion').flush({ requested: false, requestedAt: null, scheduledAt: null });
  });

  it('deletion: a wrong password is a field error, never a logout', () => {
    const fixture = setup();
    const c = fixture.componentInstance as any;
    c.deleteForm.setValue({ password: 'nope' });
    c.requestDeletion();
    ctrl.expectOne('/api/v1/account/deletion').flush({ code: 'wrong-current-password' }, { status: 400, statusText: 'Bad Request' });
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).querySelector('#del-password-err')?.textContent?.trim()).not.toBe('');
    expect(logout).not.toHaveBeenCalled();
  });

  it('export: downloads the JSON through a blob request', () => {
    const fixture = setup();
    const create = vi.fn().mockReturnValue('blob:x'); const revoke = vi.fn();
    (URL as any).createObjectURL = create; (URL as any).revokeObjectURL = revoke;
    (fixture.componentInstance as any).downloadData();
    const req = ctrl.expectOne('/api/v1/account/data-export');
    expect(req.request.responseType).toBe('blob');
    req.flush(new Blob(['{}'], { type: 'application/json' }));
    expect(create).toHaveBeenCalledOnce();
    expect(revoke).toHaveBeenCalledOnce();
  });
});
