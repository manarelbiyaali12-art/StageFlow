import { displayLanguage } from '../i18n/i18n';
import { SfTextPipe, TranslateDynamicPipe } from '../i18n/i18n';
import { Component, computed, input } from '@angular/core';
import { DatePipe } from '@angular/common';
import { LucideDynamicIcon } from '@lucide/angular';
import { HistoryEntry, InterviewDto } from '../core/api/models';
import { APPLICATION_STATUS, INTERVIEW_STATUS } from '../core/api/labels';

interface TimelineItem { at: string; icon: string; title: string; detail?: string; tone: string; future: boolean; }

/** The "flow line": every status change and interview of an application, in chronological order. */
@Component({
  selector: 'sf-timeline',
  imports: [DatePipe, LucideDynamicIcon],
  template: `
    <ol class="timeline">
      @for (item of items(); track $index; let last = $last) {
        <li [class.future]="item.future" [attr.data-tone]="item.tone" class="enter" [style.animation-delay.ms]="$index * 60">
          <span class="node"><svg [lucideIcon]="item.icon" [size]="14" aria-hidden="true"></svg></span>
          @if (!last) { <span class="line"></span> }
          <div class="content">
            <div class="row between nowrap"><strong>{{ item.title }}</strong><time class="xsmall muted tnum">{{ item.at | date: 'd MMM y · HH:mm' : undefined : displayLanguage() }}</time></div>
            @if (item.detail) { <p class="small muted">{{ item.detail }}</p> }
          </div>
        </li>
      }
    </ol>
  `,
  styles: `
    .timeline { list-style: none; margin: 0; padding: 0; }
    li { position: relative; display: grid; grid-template-columns: 30px 1fr; gap: 12px; padding-bottom: 18px; }
    .node { width: 30px; height: 30px; border-radius: 50%; display: grid; place-items: center; background: var(--sf-surface-2); color: var(--sf-ink-2); border: 2px solid var(--sf-surface); box-shadow: 0 0 0 1px var(--sf-border); z-index: 1; }
    .line { position: absolute; left: 14px; top: 30px; bottom: 0; width: 2px; background: var(--sf-border); }
    [data-tone='primary'] .node { background: var(--sf-primary-soft); color: var(--sf-primary); }
    [data-tone='accent'] .node { background: var(--sf-accent-soft); color: var(--sf-accent); }
    [data-tone='success'] .node { background: var(--sf-success-soft); color: var(--sf-success); }
    [data-tone='danger'] .node { background: var(--sf-danger-soft); color: var(--sf-danger); }
    [data-tone='info'] .node { background: var(--sf-info-soft); color: var(--sf-info); }
    [data-tone='warning'] .node { background: var(--sf-warning-soft); color: var(--sf-warning); }
    .future .node { border-style: dashed; }
    .content { padding-top: 4px; min-width: 0; }
    strong { font-size: 0.9rem; }
  `,
})
export class TimelineComponent {
  protected readonly displayLanguage = displayLanguage;
  readonly history = input<HistoryEntry[]>([]);
  readonly interviews = input<InterviewDto[]>([]);

  protected readonly items = computed<TimelineItem[]>(() => {
    const now = Date.now();
    const labels = new TranslateDynamicPipe();
    const text = new SfTextPipe();
    const fromHistory = this.history().map((h) => {
      const meta = APPLICATION_STATUS[h.to];
      return { at: h.at, icon: meta.icon, tone: meta.tone, future: false,
        title: h.from ? labels.transform('status.' + h.to) : text.transform('Application submitted'), detail: [h.changedBy !== 'StageFlow' ? `${text.transform("by")} ${h.changedBy}` : '', h.note].filter(Boolean).join(' — ') };
    });
    const fromInterviews = this.interviews().map((i) => ({
      at: i.scheduledAt, icon: 'video', tone: INTERVIEW_STATUS[i.status].tone, future: new Date(i.scheduledAt).getTime() > now,
      title: `${text.transform('Interview')} · ${labels.transform('interview.' + i.status)}`,
      detail: `${i.mode === 'ONLINE' ? text.transform('Online') : i.mode === 'PHONE' ? text.transform('Phone') : i.location ?? text.transform('On-site')} · ${i.durationMinutes} min`,
    }));
    return [...fromHistory, ...fromInterviews].sort((a, b) => new Date(a.at).getTime() - new Date(b.at).getTime());
  });
}
