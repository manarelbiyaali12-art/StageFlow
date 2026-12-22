import { TestBed } from '@angular/core/testing';
import { provideLucideIcons } from '@lucide/angular';
import { ErrorStateComponent } from './error-state.component';
import { ICONS } from '../icons';

describe('ErrorStateComponent', () => {
  beforeEach(() => TestBed.configureTestingModule({ providers: [provideLucideIcons(...ICONS)] }));

  it('announces the error and emits retry', async () => {
    const fixture = TestBed.createComponent(ErrorStateComponent);
    fixture.componentRef.setInput('message', 'Server down');
    let retried = false;
    fixture.componentInstance.retry.subscribe(() => (retried = true));
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;
    expect(el.querySelector('[role=alert]')?.textContent).toContain('Server down');
    (el.querySelector('button') as HTMLButtonElement).click();
    expect(retried).toBe(true);
  });
});
