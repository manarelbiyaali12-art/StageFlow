/** A graph of declared profile skills and explicitly listed offer skills. No inferred credentials. */
export interface UniverseSkill { skillId:number; name:string; level:number; family:string; }
export interface UniverseOffer { id:number; title:string; skills:readonly {skillId:number;name:string;required:boolean}[]; }
export function skillUniverse(profile:readonly UniverseSkill[], offers:readonly UniverseOffer[]) {
  const nodes = new Map<number,{id:number;name:string;level:number|null;family:string|null;offers:{id:number;title:string;required:boolean}[]}>();
  for(const s of profile) nodes.set(s.skillId,{id:s.skillId,name:s.name,level:s.level,family:s.family,offers:[]});
  for(const o of offers) for(const s of o.skills) {
    let n=nodes.get(s.skillId);
    if(!n) { n={id:s.skillId,name:s.name,level:null,family:null,offers:[]}; nodes.set(s.skillId,n); }
    const edge=n.offers.find(x=>x.id===o.id);
    if(edge) edge.required ||= s.required;
    else n.offers.push({id:o.id,title:o.title,required:s.required});
  }
  return [...nodes.values()].sort((a,b)=>Number(b.level!==null)-Number(a.level!==null)||b.offers.length-a.offers.length||a.name.localeCompare(b.name)||a.id-b.id);
}
