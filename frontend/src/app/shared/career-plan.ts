/** Local, deterministic assistance from declared skill gaps. No generative model or CV transmission. */
export interface CareerEvidence {
  missingRequiredSkills: readonly string[];
  missingNiceToHaveSkills: readonly string[];
  matchedSkills: readonly string[];
}
export interface CareerPlan { required: string[]; optional: string[]; strengths: string[]; }
export function careerPlan(evidence: CareerEvidence): CareerPlan {
  const clean = (xs: readonly string[]) => [...new Set(xs.map(x => x.trim()).filter(Boolean))];
  const required = clean(evidence.missingRequiredSkills);
  const optional = clean(evidence.missingNiceToHaveSkills).filter(x => !required.includes(x));
  const strengths = clean(evidence.matchedSkills).filter(x => !required.includes(x) && !optional.includes(x));
  return {required: required.slice(0, 5), optional: optional.slice(0, 5), strengths: strengths.slice(0, 5)};
}
