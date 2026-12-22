#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
work=$(mktemp -d); trap 'rm -rf "$work"' EXIT
compiler=tsc; [[ ! -x frontend/node_modules/.bin/tsc ]] || compiler=frontend/node_modules/.bin/tsc
"$compiler" --strict --target es2022 --module commonjs --outDir "$work" frontend/src/app/features/student/career-scenario.ts
node - "$work/career-scenario.js" <<'JS'
const {careerScenario}=require(process.argv[2]); const a=require('node:assert/strict');
const skill=(skillId,required=true)=>({skillId,name:String(skillId),required});
const offers=[{id:1,title:'A',skills:[skill(1),skill(2),skill(2),skill(3,false)]},{id:2,title:'B',skills:[skill(4,false)]},{id:3,title:'C',skills:[skill(1)]}];
const owned=[1], added=[2,2]; const result=careerScenario(offers,owned,added);
a.equal(result.length,2);a.equal(result[0].id,1);a.equal(result[0].total,2);a.equal(result[0].before,1);a.equal(result[0].after,2);a.equal(result[0].newlyCovered,true);a.equal(result[1].newlyCovered,false);a.deepEqual(careerScenario(offers,owned,[])[0].missing,['2']);a.deepEqual(owned,[1]);a.deepEqual(added,[2,2]);
console.log('10 Career Time Machine assertions passed (pure TypeScript, not browser integration).');
JS
