import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { CdkDrag, CdkDragDrop, CdkDragPlaceholder, CdkDropList, CdkDropListGroup } from '@angular/cdk/drag-drop';
import { Dialog } from '@angular/cdk/dialog';
import { Overlay } from '@angular/cdk/overlay';
import { CdkMenu, CdkMenuItem, CdkMenuTrigger } from '@angular/cdk/menu';
import { TranslatePipe } from '../../i18n/i18n';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { LucideDynamicIcon } from '@lucide/angular';
import { RecruiterApi } from '../../core/api/recruiter.api';
import { ApplicationStatus, InterviewDto, PipelineCard } from '../../core/api/models';
import { APPLICATION_STATUS, PIPELINE_ORDER } from '../../core/api/labels';
import { ToastService } from '../../core/ui/toast.service';
import { DialogService } from '../../shared/dialog.service';
import { AvatarComponent } from '../../shared/avatar.component';
import { SkeletonComponent } from '../../shared/skeleton.component';
import { TimeAgoPipe } from '../../shared/time-ago.pipe';
import { CandidateDrawerComponent, DrawerResult } from './candidate-drawer.component';
import { ScheduleDialogComponent } from './schedule-dialog.component';

/**
 * Recruitment Pipeline — Kanban with CDK drag & drop.
 * A drop is (1) validated against the transitions the API returned, (2) confirmed if it's a decision,
 * (3) applied optimistically, (4) PATCHed to the API, and (5) rolled back if the server refuses.
 */
@Component({
  selector: 'sf-pipeline',
  imports: [CdkDropListGroup, CdkDropList, CdkDrag, CdkDragPlaceholder, CdkMenu, CdkMenuItem, CdkMenuTrigger, FormsModule, RouterLink, LucideDynamicIcon, AvatarComponent, SkeletonComponent, TimeAgoPipe, TranslatePipe],
  templateUrl: './pipeline.component.html',
  styleUrl: './pipeline.component.scss',
})
export class PipelineComponent {
  readonly id = input.required<string>();
  readonly application = input<string>();
  private readonly api = inject(RecruiterApi);
  private readonly dialog = inject(Dialog);
  private readonly overlay = inject(Overlay);
  private readonly dialogs = inject(DialogService);
  private readonly toast = inject(ToastService);
  protected readonly meta = APPLICATION_STATUS;
  protected readonly columns = PIPELINE_ORDER;
  protected readonly cards = signal<PipelineCard[]>([]);
  protected readonly title = signal('');
  protected readonly loading = signal(true);
  protected readonly q = signal('');
  protected readonly sort = signal<'recent' | 'score' | 'name'>('recent');
  protected readonly flash = signal<number | null>(null);

  protected readonly grouped = computed(() => {
    const q = this.q().toLowerCase();
    const list = this.cards().filter((c) => !q || c.candidateName.toLowerCase().includes(q) || c.topSkills.some((s) => s.toLowerCase().includes(q)));
    const sorted = [...list].sort((a, b) => this.sort() === 'score' ? (b.matchScore ?? 0) - (a.matchScore ?? 0)
      : this.sort() === 'name' ? a.candidateName.localeCompare(b.candidateName) : b.submittedAt.localeCompare(a.submittedAt));
    const m = new Map<ApplicationStatus, PipelineCard[]>();
    for (const c of sorted) m.set(c.status, [...(m.get(c.status) ?? []), c]);
    return m;
  });
  protected readonly withdrawn = computed(() => this.cards().filter((c) => c.status === 'WITHDRAWN'));

  /** CDK predicate: only highlight columns that are legal targets for the dragged card. */
  protected readonly canEnter = (drag: CdkDrag<PipelineCard>, drop: CdkDropList<ApplicationStatus>) =>
    drag.data.status === drop.data || drag.data.allowedTargets.includes(drop.data);

  constructor() {
    effect(() => {
      this.api.pipeline(Number(this.id())).subscribe({
        next: (p) => { this.cards.set(p.cards); this.title.set(p.offerTitle); this.loading.set(false);
          const deep = Number(this.application()); if (deep) { const c = p.cards.find((x) => x.id === deep); if (c) this.open(c); } },
        error: (e) => { this.loading.set(false); this.toast.fromHttp(e); },
      });
    });
  }

  async drop(e: CdkDragDrop<ApplicationStatus, ApplicationStatus, PipelineCard>): Promise<void> {
    const card = e.item.data;
    const target = e.container.data;
    if (card.status === target) return;
    await this.moveCard(card, target);
  }

  /** Returns true if the move succeeded. Also used by the candidate drawer buttons. */
  async moveCard(card: PipelineCard, target: ApplicationStatus): Promise<boolean> {
    if (!card.allowedTargets.includes(target)) { this.reject(card, `Can't move from ${this.meta[card.status].label} to ${this.meta[target].label}.`); return false; }

    if (target === 'INTERVIEW_SCHEDULED') {
      const ref = this.dialog.open<InterviewDto>(ScheduleDialogComponent, { data: { applicationId: card.id, candidateName: card.candidateName }, panelClass: 'sf-dialog-panel', backdropClass: 'cdk-overlay-dark-backdrop' });
      const i = await firstValueFrom(ref.closed);
      if (!i) return false;
      this.replace({ ...card, status: 'INTERVIEW_SCHEDULED', allowedTargets: ['SHORTLISTED', 'ACCEPTED', 'REJECTED'] });
      return true;
    }

    let note: string | null = '';
    if (target === 'ACCEPTED' || target === 'REJECTED') {
      note = await this.dialogs.prompt({
        title: target === 'ACCEPTED' ? `Accept ${card.candidateName}?` : `Reject ${card.candidateName}?`,
        message: target === 'ACCEPTED' ? 'The candidate will be notified that their application is accepted. This decision is final.'
          : 'The candidate will be notified. This decision is final. A short, respectful message is optional.',
        inputLabel: 'Message to the candidate (optional)', confirmLabel: target === 'ACCEPTED' ? 'Accept' : 'Reject', danger: target === 'REJECTED' });
      if (note === null) return false;
    }

    const previous = card;
    this.replace({ ...card, status: target, allowedTargets: [] }); // optimistic UI
    try {
      const updated = await firstValueFrom(this.api.changeStatus(card.id, target, note || undefined));
      this.replace(updated);
      this.toast.success(`${card.candidateName} → ${this.meta[target].label}`);
      return true;
    } catch (err) {
      this.replace(previous); // rollback
      this.toast.fromHttp(err, 'Move refused');
      this.flash.set(card.id);
      setTimeout(() => this.flash.set(null), 900);
      return false;
    }
  }

  /** Keyboard/screen-reader alternative to drag & drop (WCAG 2.5.7): same rules, same moveCard(). */
  targetsOf(card: PipelineCard): { status: ApplicationStatus; label: string; icon: string }[] {
    return card.allowedTargets.map((status) => ({ status, label: this.meta[status].label, icon: this.meta[status].icon }));
  }

  open(card: PipelineCard): void {
    const ref = this.dialog.open<DrawerResult, unknown, CandidateDrawerComponent>(CandidateDrawerComponent, {
      data: { applicationId: card.id }, backdropClass: 'cdk-overlay-dark-backdrop',
      positionStrategy: this.overlay.position().global().right('0').top('0'), height: '100vh',
    });
    ref.componentInstance!.onMove = (t) => this.moveCard(this.cards().find((c) => c.id === card.id) ?? card, t);
    ref.closed.subscribe((r) => { if (r?.changed) this.reload(); });
  }

  private reload(): void { this.api.pipeline(Number(this.id())).subscribe((p) => this.cards.set(p.cards)); }
  private replace(c: PipelineCard): void { this.cards.update((l) => l.map((x) => (x.id === c.id ? c : x))); }
  private reject(card: PipelineCard, msg: string): void { this.toast.error('Move not allowed', msg); this.flash.set(card.id); setTimeout(() => this.flash.set(null), 900); }
}
