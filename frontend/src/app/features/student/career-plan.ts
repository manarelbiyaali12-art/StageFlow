/** Transparent, local planning assistant; no invented skills or hiring probabilities. */
export interface Demand { skillId: number; name: string; demand: number; owned: boolean; }
export interface PlanStep { skillId: number; name: string; demand: number; week: number; }
export function careerPlan(missing: readonly Demand[], offersAnalyzed: number, weeks: number): PlanStep[] {
  if (!Number.isFinite(offersAnalyzed) || offersAnalyzed <= 0) return [];
  const horizon = Math.max(1, Math.min(12, Math.trunc(Number.isFinite(weeks) ? weeks : 4)));
  const sorted = [...missing].filter(s => !s.owned && Number.isFinite(s.demand) && s.demand > 0 && s.demand <= offersAnalyzed && s.name.trim()).sort((a,b) => b.demand-a.demand || a.skillId-b.skillId);
  const seen = new Set<number>();
  return sorted.filter(s => { if (seen.has(s.skillId)) return false; seen.add(s.skillId); return true; }).slice(0,horizon).map((s,i)=>({skillId:s.skillId,name:s.name,demand:s.demand,week:i+1}));
}
