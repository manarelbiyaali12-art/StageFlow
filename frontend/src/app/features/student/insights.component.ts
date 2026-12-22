import { Component, computed, DestroyRef, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { forkJoin, finalize } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { TranslatePipe, translate } from '../../i18n/i18n';
import { skillUniverse } from './skill-universe';
import { careerScenario } from './career-scenario';
import { InternshipsApi } from '../../core/api/internships.api';
import { careerPlan } from './career-plan';
import { LucideDynamicIcon } from '@lucide/angular';
import { StudentApi } from '../../core/api/student.api';
import { SkillGapReport, StudentProfile, OfferCard } from '../../core/api/models';
import { TranslationKey, en } from '../../i18n/en';
import { ChartComponent } from '../../shared/chart.component';
import { SkeletonComponent } from '../../shared/skeleton.component';
import { EmptyStateComponent } from '../../shared/empty-state.component';

/**
 * Career insights: Career DNA (self-assessed skill profile by family) + Skill Gap Analyzer
 * (demand counted over open offers). Descriptive statistics, not a psychological or scientific assessment.
 */
@Component({
  selector: 'sf-insights',
  imports: [RouterLink, LucideDynamicIcon, ChartComponent, SkeletonComponent, EmptyStateComponent, TranslatePipe],
  templateUrl: './insights.component.html',
  styleUrl: './insights.component.scss',
})
export class InsightsComponent {
  private readonly api = inject(StudentApi);
  private readonly internships = inject(InternshipsApi);
  protected readonly scenarioOffers = signal<OfferCard[]>([]);
  protected readonly universe = computed(() => skillUniverse(this.profile()?.skills ?? [], this.scenarioOffers()));
  protected readonly universeQuery = signal('');
  protected readonly universeSelection = signal<number | null>(null);
  protected readonly visibleUniverse = computed(() => this.universe().filter(n => n.name.toLocaleLowerCase().includes(this.universeQuery().trim().toLocaleLowerCase())));
  protected readonly selectedSkill = computed(() => this.universe().find(n => n.id === this.universeSelection()) ?? null);
  protected readonly scenarioTotal = signal(0);
  protected readonly scenarioError = signal(false);
  protected readonly scenarioLoading = signal(false);
  protected readonly addedSkills = signal<number[]>([]);
  protected readonly scenario = computed(() => careerScenario(this.scenarioOffers(), (this.profile()?.skills ?? []).map(s => s.skillId), this.addedSkills()));
  protected readonly scenarioNew = computed(() => this.scenario().filter(o => o.newlyCovered).length);
  protected toggleScenario(id: number) {
    this.addedSkills.update(ids => ids.includes(id) ? ids.filter(x => x !== id) : [...ids,id]);
  }
  protected loadScenario() {
    if (this.scenarioLoading()) return;
    this.scenarioLoading.set(true); this.scenarioError.set(false);
    this.internships.search({page:0,size:50}).pipe(takeUntilDestroyed(this.destroyRef),finalize(()=>this.scenarioLoading.set(false))).subscribe({
      next: page => { this.scenarioOffers.set(page.content.filter(o=>o.status==='PUBLISHED')); this.scenarioTotal.set(page.totalElements); },
      error: () => {this.scenarioOffers.set([]); this.scenarioTotal.set(0); this.scenarioError.set(true);}
    });
  }
  protected readonly gap = signal<SkillGapReport | null>(null);
  protected readonly profile = signal<StudentProfile | null>(null);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly loading = signal(false);
  protected familyLabel(family: string) { return this.label('insights.family.' + family, family); }
  protected levelLabel(level: number) { return this.label('insights.level.' + level, String(level)); }
  private label(key: string, fallback: string) { return Object.hasOwn(en, key) ? translate(key as TranslationKey) : fallback; }
  protected readonly loadError = signal(false);
  protected readonly weeks = signal(4);
  protected readonly plan = computed(() => careerPlan(this.gap()?.missing ?? [], this.gap()?.offersAnalyzed ?? 0, this.weeks()));
  protected demandPercent(demand: number, total: number) { return total > 0 ? Math.round(100 * demand / total) : 0; }
  protected setWeeks(weeks: number) { this.weeks.set(weeks); }
  protected reload() {
    if (this.loading()) return;
    this.loading.set(true);
    this.loadError.set(false);
    this.gap.set(null);
    this.profile.set(null);
    forkJoin([this.api.skillGap(), this.api.profile()]).pipe(
      takeUntilDestroyed(this.destroyRef), finalize(() => this.loading.set(false))
    ).subscribe({next: ([g,p]) => { this.gap.set(g); this.profile.set(p); }, error: () => this.loadError.set(true)});
  }

  protected readonly dna = computed(() => {
    const groups = new Map<string, number[]>();
    for (const s of this.profile()?.skills ?? []) groups.set(s.family, [...(groups.get(s.family) ?? []), s.level]);
    return [...groups.entries()].map(([f, l]) => ({ label: this.familyLabel(f), value: Math.round((l.reduce((a, b) => a + b, 0) / l.length) * 10) / 10 }));
  });
  protected readonly strongest = computed(() => [...(this.profile()?.skills ?? [])].sort((a, b) => b.level - a.level).slice(0, 5));
  protected readonly maxDemand = computed(() => Math.max(1, ...(this.gap()?.topDemanded ?? []).map((s) => s.demand)));
  protected readonly coverage = computed(() => Object.entries(this.gap()?.familyCoverage ?? {}).map(([k, v]) => ({ label: this.familyLabel(k), value: v })).sort((a, b) => b.value - a.value));

  constructor() {
    this.reload();
    this.loadScenario();
  }
}
