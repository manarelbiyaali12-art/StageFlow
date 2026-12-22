import { Component, inject, signal } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { LucideDynamicIcon } from '@lucide/angular';
import { AuthStore } from '../core/auth/auth.store';
import { ThemeService } from '../core/ui/theme.service';
import { PaletteService } from '../core/ui/palette.service';
import { MetaStore } from '../core/ui/meta.store';
import { LogoComponent } from '../shared/logo.component';
import { I18nService, TranslatePipe } from '../i18n/i18n';

@Component({
  selector: 'sf-public-layout',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, LucideDynamicIcon, LogoComponent, TranslatePipe],
  templateUrl: './public-layout.component.html',
  styleUrl: './public-layout.component.scss',
})
export class PublicLayoutComponent {
  protected readonly auth = inject(AuthStore);
  protected readonly theme = inject(ThemeService);
  protected readonly palette = inject(PaletteService);
  protected readonly meta = inject(MetaStore);
  protected readonly menu = signal(false);
  protected readonly i18n = inject(I18nService);
}
