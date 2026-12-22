import { displayLanguage } from '../i18n/i18n';
import { TranslatePipe } from '../i18n/i18n';
import { Component, computed, input, output, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { LucideDynamicIcon } from '@lucide/angular';
import { InterviewDto } from '../core/api/models';

interface Day { date: Date; inMonth: boolean; today: boolean; events: InterviewDto[]; }

/** Lightweight month calendar (no extra dependency): 6x7 grid, keyboard-reachable events. */
@Component({
  selector: 'sf-calendar',
  imports: [TranslatePipe, DatePipe, LucideDynamicIcon],
  templateUrl: './calendar.component.html',
  styleUrl: './calendar.component.scss',
})
export class CalendarComponent {
  protected readonly displayLanguage = displayLanguage;
  readonly events = input<InterviewDto[]>([]);
  readonly select = output<InterviewDto>();
  protected readonly weekdays = Array.from({length: 7}, (_, i) => new Date(2024, 0, 1 + i));
  protected readonly cursor = signal(new Date(new Date().getFullYear(), new Date().getMonth(), 1));

  protected readonly days = computed<Day[]>(() => {
    const first = this.cursor();
    const offset = (first.getDay() + 6) % 7; // Monday-based
    const start = new Date(first.getFullYear(), first.getMonth(), 1 - offset);
    const todayKey = new Date().toDateString();
    return Array.from({ length: 42 }, (_, i) => {
      const date = new Date(start.getFullYear(), start.getMonth(), start.getDate() + i);
      return {
        date, inMonth: date.getMonth() === first.getMonth(), today: date.toDateString() === todayKey,
        events: this.events().filter((e) => new Date(e.scheduledAt).toDateString() === date.toDateString())
          .sort((a, b) => a.scheduledAt.localeCompare(b.scheduledAt)),
      };
    });
  });

  shift(months: number): void {
    const c = this.cursor();
    this.cursor.set(new Date(c.getFullYear(), c.getMonth() + months, 1));
  }

  goToday(): void {
    const n = new Date();
    this.cursor.set(new Date(n.getFullYear(), n.getMonth(), 1));
  }
}
