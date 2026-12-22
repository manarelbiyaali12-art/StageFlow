import { ApplicationConfig, inject, provideAppInitializer, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideRouter, withComponentInputBinding, withInMemoryScrolling, withViewTransitions } from '@angular/router';
import { provideHttpClient, withInterceptors, withXsrfConfiguration } from '@angular/common/http';
import { provideLucideIcons } from '@lucide/angular';
import { provideEchartsCore } from 'ngx-echarts';
import { routes } from './app.routes';
import { authInterceptor } from './core/auth/auth.interceptor';
import { csrfInterceptor } from './core/auth/csrf.interceptor';
import { AuthStore } from './core/auth/auth.store';
import { MetaStore } from './core/ui/meta.store';
import { ICONS } from './icons';
import { provideI18n } from './i18n/i18n';

/**
 * Application-wide providers (the root injector).
 * Zoneless change detection is Angular's default since v21: signals drive rendering.
 */
export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    ...provideI18n(),
    provideRouter(
      routes,
      withComponentInputBinding(), // route params & query params -> component inputs
      withInMemoryScrolling({ scrollPositionRestoration: 'top', anchorScrolling: 'enabled' }),
      withViewTransitions(),
    ),
    provideHttpClient(
      withInterceptors([csrfInterceptor, authInterceptor]),
      // Matches Spring Security's CookieCsrfTokenRepository defaults.
      withXsrfConfiguration({ cookieName: 'XSRF-TOKEN', headerName: 'X-XSRF-TOKEN' }),
    ),
    provideLucideIcons(...ICONS),
    provideEchartsCore({ echarts: () => import('echarts') }),
    provideAppInitializer(() => {
      inject(MetaStore).load();
      return inject(AuthStore).init();
    }),
  ],
};
