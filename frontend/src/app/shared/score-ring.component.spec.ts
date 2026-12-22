import { TestBed } from '@angular/core/testing';
import { ScoreRingComponent } from './score-ring.component';

describe('ScoreRingComponent', () => {
  it('renders the score with an accessible label', async () => {
    const fixture = TestBed.createComponent(ScoreRingComponent);
    fixture.componentRef.setInput('score', 82);
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;
    expect(el.textContent?.trim()).toBe('82');
    expect(el.querySelector('[role=img]')?.getAttribute('aria-label')).toBe('Match score 82 out of 100');
    expect(el.querySelector('.value')?.getAttribute('data-band')).toBe('high');
  });
});
