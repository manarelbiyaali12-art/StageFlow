/** Counterfactual coverage of explicitly required skills, not Smart Match or hiring odds. */
export interface ScenarioOffer { id: number; title: string; skills: readonly { skillId: number; name: string; required: boolean }[]; }
export function careerScenario(offers: readonly ScenarioOffer[], owned: readonly number[], added: readonly number[]) {
  const before = new Set(owned), after = new Set([...owned, ...added]);
  return offers.flatMap(offer => {
    const required = [...new Map(offer.skills.filter(s => s.required).map(s => [s.skillId,s])).values()];
    if (!required.length) return []; // no denominator; never treat unknown requirements as perfect fit
    const missingBefore = required.filter(s => !before.has(s.skillId));
    const missingAfter = required.filter(s => !after.has(s.skillId));
    return [{id:offer.id,title:offer.title, total:required.length, before:required.length-missingBefore.length,
      after:required.length-missingAfter.length, missing:missingAfter.map(s=>s.name), newlyCovered:missingBefore.length>0 && missingAfter.length===0}];
  }).sort((a,b)=>Number(b.newlyCovered)-Number(a.newlyCovered) || (b.after-b.before)-(a.after-a.before) || a.id-b.id);
}
