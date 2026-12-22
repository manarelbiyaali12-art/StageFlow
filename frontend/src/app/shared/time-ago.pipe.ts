import { currentLang, translate } from '../i18n/i18n';
import { Pipe, PipeTransform } from '@angular/core';

/** "3 h ago", "in 2 days" — a pure pipe: Angular re-runs it only when the input changes. */
@Pipe({ name: 'timeAgo', pure: false })
export class TimeAgoPipe implements PipeTransform {
  
  private locale = '';
  private formatter!: Intl.RelativeTimeFormat;
  private get rtf(): Intl.RelativeTimeFormat {
    const lang = currentLang;
    if (this.locale !== lang) {
      this.locale = lang;
      this.formatter = new Intl.RelativeTimeFormat(lang, { numeric: 'auto' });
    }
    return this.formatter;
  }

  transform(value: string | Date | null | undefined): string {
    if (!value) return '';
    const diff = (new Date(value).getTime() - Date.now()) / 1000;
    const abs = Math.abs(diff);
    const units: [Intl.RelativeTimeFormatUnit, number][] = [['year', 31536000], ['month', 2592000], ['week', 604800], ['day', 86400], ['hour', 3600], ['minute', 60]];
    for (const [unit, sec] of units) {
      if (abs >= sec) return this.rtf.format(Math.round(diff / sec), unit);
    }
    return translate('time.now');
  }
}
