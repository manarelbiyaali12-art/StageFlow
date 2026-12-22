import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { ToasterComponent } from './shared/toaster.component';
import { CommandPaletteComponent } from './shared/command-palette.component';
import { TranslatePipe } from './i18n/i18n';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, ToasterComponent, CommandPaletteComponent, TranslatePipe],
  template: `
    <a class="skip" href="#main">{{ 'common.skip' | t }}</a>
    <router-outlet />
    <sf-toaster />
    <sf-command-palette />
  `,
  styles: `.skip { position: absolute; inset-inline-start: -999px; top: 8px; z-index: 3000; background: var(--sf-surface); padding: 8px 12px; border-radius: 8px; }
    .skip:focus { inset-inline-start: 8px; }`,
})
export class App {}
