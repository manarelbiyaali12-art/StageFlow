import { TranslatePipe, currentLang } from '../../i18n/i18n';
import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { LucideDynamicIcon } from '@lucide/angular';
import { EmptyStateComponent } from '../../shared/empty-state.component';

@Component({
  selector: 'sf-how-it-works',
  imports: [TranslatePipe, RouterLink, LucideDynamicIcon],
  template: `
    <div class="container prose">
      <span class="eyebrow">{{ 'landing.how.eyebrow' | t }}</span>
      <h1>{{ 'ui.790765df3e82' | t }}</h1>
      <p class="lead muted">{{ 'ui.21319f580029' | t }}</p>
      <div class="grid grid-2" style="margin-top:28px">
        <section class="card stack"><h3><svg lucideIcon="graduation-cap" [size]="20"></svg>{{ 'ui.fcfac3efb6ae' | t }}</h3>
          <ol><li>{{ 'ui.d4d7cc8404ba' | t }}</li>
            <li>{{ 'ui.0ec1b799cd2c' | t }}</li>
            <li>{{ 'ui.0980087c31a4' | t }}</li>
            <li>{{ 'ui.d3010a5f4ed7' | t }}</li>
            <li>{{ 'ui.3e499be39662' | t }}</li></ol>
          <a class="btn primary" routerLink="/register" [queryParams]="{ as: 'student' }">{{ 'ui.609f1ff09dac' | t }}</a></section>
        <section class="card stack"><h3><svg lucideIcon="building" [size]="20"></svg>{{ 'nav.companies' | t }}</h3>
          <ol><li>{{ 'ui.b415cc5ec86c' | t }}</li>
            <li>{{ 'ui.56ccb4ab3827' | t }}</li>
            <li>{{ 'ui.58a6b693f383' | t }}</li>
            <li>{{ 'ui.acac39a868be' | t }}</li>
            <li>{{ 'ui.4db1e203ca8d' | t }}</li></ol>
          <a class="btn" routerLink="/register" [queryParams]="{ as: 'recruiter' }">{{ 'ui.343470837ab2' | t }}</a></section>
      </div>
      <section class="card" style="margin-top:20px"><h3>{{ 'ui.d258f330a343' | t }}</h3>
        <p class="muted" style="margin-top:8px">{{ 'ui.647360385f54' | t }}</p></section>
    </div>
  `,
  styles: `.prose { max-width: 1000px; padding-top: 40px; } .lead { font-size: 1.1rem; margin-top: 10px; } ol { padding-left: 20px; display: flex; flex-direction: column; gap: 8px; color: var(--sf-ink-2); }
    h3 { display: flex; gap: 8px; align-items: center; } h3 svg { color: var(--sf-primary); } .btn { align-self: flex-start; }`,
})
export class HowItWorksComponent {}

@Component({
  imports: [TranslatePipe],
  selector: 'sf-legal',
  template: `
    <div class="container prose">
      @if (kind === 'privacy') {
        <h1>{{ 'footer.privacy' | t }}</h1>
        <p class="muted">{{ 'ui.f52767eee809' | t }} {{ updated }}</p>
        <h3>{{ 'ui.8ac3aac93ad2' | t }}</h3><p>{{ 'ui.aa428cf2d4f7' | t }}</p>
        <h3>{{ 'ui.21e2caea4476' | t }}</h3><p>{{ 'ui.253e2ec1355b' | t }}</p>
        <h3>{{ 'ui.3e3bc2162f7c' | t }}</h3><p>{{ 'ui.ec13e783d49c' | t }}</p>
        <h3>{{ 'insights.family.SECURITY' | t }}</h3><p>{{ 'ui.ab81d3e6ed72' | t }}</p>
        <h3>{{ 'ui.e71102d544b3' | t }}</h3><p>{{ 'ui.49e3affd85bd' | t }}</p>
        <h3>{{ 'match.eyebrow' | t }}</h3><p>{{ 'ui.b31da6ad0d8d' | t }}</p>
      } @else {
        <h1>{{ 'footer.terms' | t }}</h1>
        <p class="muted">{{ 'ui.f52767eee809' | t }} {{ updated }}</p>
        <h3>{{ 'ui.36bae31694f8' | t }}</h3><p>{{ 'ui.e4a9b8624dea' | t }}</p>
        <h3>{{ 'nav.offers' | t }}</h3><p>{{ 'ui.d8f13285620c' | t }}</p>
        <h3>{{ 'sd.applications' | t }}</h3><p>{{ 'ui.7dda09990b86' | t }}</p>
        <h3>{{ 'ui.009a7b91ce1d' | t }}</h3><p>{{ 'ui.5fc2d27b1f96' | t }}</p>
      }
    </div>
  `,
  styles: `.prose { max-width: 760px; padding-top: 40px; display: flex; flex-direction: column; gap: 12px; } h3 { margin-top: 14px; } p { color: var(--sf-ink-2); }`,
})
export class LegalComponent {
  kind: 'privacy' | 'terms' = location.pathname.includes('privacy') ? 'privacy' : 'terms';
  updated = new Intl.DateTimeFormat(currentLang, { month: 'long', year: 'numeric', timeZone: 'UTC' }).format(new Date('2026-11-01T00:00:00Z'));
}

@Component({
  selector: 'sf-not-found',
  imports: [TranslatePipe, RouterLink, EmptyStateComponent],
  template: `<div class="container" style="padding-top:60px; max-width:640px"><sf-empty icon="map" [title]="'ui.de86e13f418d' | t" [text]="'ui.92f5804e9824' | t">
    <a class="btn primary" routerLink="/">{{ 'ui.5c53da3e9181' | t }}</a><a class="btn" routerLink="/internships">{{ 'landing.cta.browse' | t }}</a></sf-empty></div>`,
})
export class NotFoundComponent {}

@Component({
  selector: 'sf-forbidden',
  imports: [TranslatePipe, RouterLink, EmptyStateComponent],
  template: `<div class="container" style="padding-top:60px; max-width:640px"><sf-empty icon="shield-x" [title]="'ui.64343a83ad8c' | t" [text]="'ui.2c9fa1dcb939' | t">
    <a class="btn primary" routerLink="/">{{ 'ui.5c53da3e9181' | t }}</a></sf-empty></div>`,
})
export class ForbiddenComponent {}
