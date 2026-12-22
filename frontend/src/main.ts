import { bootstrapApplication } from '@angular/platform-browser';
import { appConfig } from './app/app.config';
import { App } from './app/app';
import { applyDocumentLanguage } from './app/i18n/i18n';

applyDocumentLanguage(); // <html lang="ar" dir="rtl"> before the first paint
bootstrapApplication(App, appConfig).catch((err) => console.error(err));
