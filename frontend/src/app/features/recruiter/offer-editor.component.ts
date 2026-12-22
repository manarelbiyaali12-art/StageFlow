import { displayLanguage } from '../../i18n/i18n';
import { SfTextPipe, TranslatePipe } from '../../i18n/i18n';
import { Component, computed, inject, input, signal, OnInit } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { FormsModule, NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { switchMap } from 'rxjs';
import { LucideDynamicIcon } from '@lucide/angular';
import { RecruiterApi } from '../../core/api/recruiter.api';
import { CatalogStore } from '../../core/api/catalog.store';
import { OfferUpsert, RecruiterOffer } from '../../core/api/models';
import { INTERNSHIP_TYPE, LEVEL, WORK_MODE } from '../../core/api/labels';
import { ToastService } from '../../core/ui/toast.service';
import { StatusBadgeComponent } from '../../shared/status-badge.component';

interface SkillReq { skillId: number; name: string; required: boolean; }

/** Multi-step offer editor (typed Reactive Form). Step validation gates "Continue"; preview before publishing. */
@Component({
  selector: 'sf-offer-editor',
  imports: [SfTextPipe, TranslatePipe, ReactiveFormsModule, FormsModule, RouterLink, DatePipe, DecimalPipe, LucideDynamicIcon, StatusBadgeComponent],
  templateUrl: './offer-editor.component.html',
  styleUrl: './offer-editor.component.scss',
})
export class OfferEditorComponent implements OnInit {
  protected readonly displayLanguage = displayLanguage;
  readonly id = input<string>();
  private readonly api = inject(RecruiterApi);
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);
  protected readonly catalog = inject(CatalogStore);
  protected readonly steps = ['Basics', 'Description', 'Skills & level', 'Conditions', 'Preview'];
  protected readonly step = signal(0);
  protected readonly saving = signal(false);
  protected readonly existing = signal<RecruiterOffer | null>(null);
  protected readonly skills = signal<SkillReq[]>([]);
  protected readonly skillQ = signal('');
  protected readonly types = ['PFE', 'PFA', 'INITIATION', 'SUMMER'];
  protected readonly modes = ['ONSITE', 'HYBRID', 'REMOTE'];
  protected readonly levels = ['ANY', 'BAC_2', 'BAC_3', 'BAC_4', 'BAC_5'];
  protected readonly typeLabel = INTERNSHIP_TYPE;
  protected readonly modeLabel = WORK_MODE;
  protected readonly levelLabel = LEVEL;
  protected readonly today = new Date().toISOString().slice(0, 10);

  protected readonly form = this.fb.group({
    title: ['', [Validators.required, Validators.maxLength(140)]],
    summary: ['', [Validators.required, Validators.maxLength(280)]],
    categoryId: [''],
    type: ['PFE'],
    description: ['', [Validators.required, Validators.maxLength(10000)]],
    missions: [''],
    requirements: [''],
    level: ['ANY'],
    city: ['', [Validators.required, Validators.maxLength(80)]],
    workMode: ['HYBRID'],
    durationMonths: [6, [Validators.required, Validators.min(1), Validators.max(12)]],
    stipendMad: [null as number | null, Validators.min(0)],
    positions: [1, [Validators.min(1), Validators.max(50)]],
    startDate: [''],
    deadline: [new Date(Date.now() + 30 * 864e5).toISOString().slice(0, 10), Validators.required],
  });
  private readonly stepFields: (keyof typeof this.form.controls)[][] = [['title', 'summary'], ['description'], [], ['city', 'durationMonths', 'deadline', 'positions', 'stipendMad'], []];

  protected readonly suggestions = computed(() => {
    const q = this.skillQ().toLowerCase();
    const have = new Set(this.skills().map((s) => s.skillId));
    return this.catalog.skills().filter((s) => !have.has(s.id) && s.name.toLowerCase().includes(q)).slice(0, 10);
  });
  private readonly status = computed(() => this.existing()?.offer.status ?? 'DRAFT');
  protected readonly canPublish = computed(() => ['DRAFT', 'PAUSED', 'EXPIRED'].includes(this.status()));

  ngOnInit(): void {
    this.catalog.load();
    const id = this.id();
    if (id) this.api.offer(Number(id)).subscribe({ next: (r) => this.patch(r), error: (e) => { this.toast.fromHttp(e); this.router.navigate(['/recruiter/offers']); } });
  }

  protected bad(name: keyof typeof this.form.controls): boolean { const c = this.form.controls[name]; return c.touched && c.invalid; }

  goTo(i: number): void {
    if (i < 0 || i >= this.steps.length) return;
    if (i > this.step()) {
      for (let s = this.step(); s < i; s++) {
        const fields = this.stepFields[s];
        fields.forEach((f) => this.form.controls[f].markAsTouched());
        if (fields.some((f) => this.form.controls[f].invalid)) { this.step.set(s); return; }
      }
    }
    this.step.set(i);
  }

  addSkill(id: number, name: string): void { this.skills.update((l) => [...l, { skillId: id, name, required: true }]); this.skillQ.set(''); }
  removeSkill(id: number): void { this.skills.update((l) => l.filter((s) => s.skillId !== id)); }
  toggleReq(id: number, required: boolean): void { this.skills.update((l) => l.map((s) => (s.skillId === id ? { ...s, required } : s))); }

  save(publish: boolean): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      const firstBad = this.stepFields.findIndex((f) => f.some((n) => this.form.controls[n].invalid));
      if (firstBad >= 0) this.step.set(firstBad);
      this.toast.error('Some fields need attention');
      return;
    }
    const v = this.form.getRawValue();
    const body: OfferUpsert = {
      ...v, categoryId: v.categoryId ? Number(v.categoryId) : null, missions: v.missions || null, requirements: v.requirements || null,
      stipendMad: v.stipendMad === null || (v.stipendMad as unknown) === '' ? null : Number(v.stipendMad), startDate: v.startDate || null,
      durationMonths: Number(v.durationMonths), positions: Number(v.positions),
      type: v.type as OfferUpsert['type'], workMode: v.workMode as OfferUpsert['workMode'], level: v.level as OfferUpsert['level'],
      skills: this.skills().map((s) => ({ skillId: s.skillId, required: s.required })),
    };
    this.saving.set(true);
    const id = this.id();
    const save$ = id ? this.api.updateOffer(Number(id), body) : this.api.createOffer(body);
    const flow$ = publish ? save$.pipe(switchMap((r) => this.api.transition(r.offer.id, 'PUBLISHED'))) : save$;
    flow$.subscribe({
      next: (r) => { this.saving.set(false); this.toast.success(publish ? 'Offer published 🚀' : 'Offer saved'); this.router.navigate(['/recruiter/offers']); },
      error: (e) => { this.saving.set(false); this.toast.fromHttp(e, 'Could not save the offer'); },
    });
  }

  private patch(r: RecruiterOffer): void {
    this.existing.set(r);
    const o = r.offer;
    this.form.patchValue({ title: o.title, summary: o.summary, categoryId: o.category ? String(o.category.id) : '', type: o.type, description: o.description,
      missions: o.missions ?? '', requirements: o.requirements ?? '', level: o.level, city: o.city, workMode: o.workMode, durationMonths: o.durationMonths,
      stipendMad: o.stipendMad ?? null, positions: o.positions, startDate: o.startDate ?? '', deadline: o.deadline });
    this.skills.set(o.skills.map((s) => ({ skillId: s.skillId, name: s.name, required: s.required })));
  }
}
