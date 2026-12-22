#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
work=$(mktemp -d); trap 'rm -rf "$work"' EXIT
# Use installed local TypeScript compiler; no implicit npm install.
if [[ -x frontend/node_modules/.bin/tsc ]]; then compiler=frontend/node_modules/.bin/tsc; else compiler=tsc; fi
"$compiler" --strict --target es2022 --module commonjs --outDir "$work" frontend/src/app/features/student/career-plan.ts frontend/src/app/shared/career-plan.ts
node - "$work/features/student/career-plan.js" <<'JS'
const {careerPlan}=require(process.argv[2]);
const a=require('node:assert/strict');
const rows=[{skillId:1,name:'SQL',demand:3,owned:false},{skillId:2,name:'Java',demand:9,owned:false},{skillId:3,name:'Python',demand:10,owned:true},{skillId:2,name:'Java',demand:9,owned:false},{skillId:4,name:'Docker',demand:5,owned:false}];
a.deepEqual(careerPlan(rows,10,2).map(x=>x.skillId),[2,4]);
a.deepEqual(careerPlan(rows,10,8).map(x=>x.week),[1,2,3]);
a.deepEqual(careerPlan(rows,0,4),[]);
a.deepEqual(careerPlan(rows,2,4),[]);
a.equal(careerPlan(rows,10,0).length,1);
a.equal(rows.length,5);
a.equal(careerPlan(Array.from({length:15},(_,i)=>({skillId:i,name:'S'+i,demand:i+1,owned:false})),20,12).length,12);
console.log('7 career planning assertions passed (pure TypeScript; no Angular rendering).');
JS

node - "$work/shared/career-plan.js" <<'JS'
const {careerPlan}=require(process.argv[2]);
const a=require('node:assert/strict');
a.deepEqual(careerPlan({missingRequiredSkills:[' Java ', 'Java'],missingNiceToHaveSkills:['Java','Docker'],matchedSkills:['SQL','Java','Docker']}),{required:['Java'],optional:['Docker'],strengths:['SQL']});
a.deepEqual(careerPlan({missingRequiredSkills:[],missingNiceToHaveSkills:[],matchedSkills:[]}),{required:[],optional:[],strengths:[]});
a.equal(careerPlan({missingRequiredSkills:['1','2','3','4','5','6'],missingNiceToHaveSkills:[],matchedSkills:[]}).required.length,5);
console.log('3 offer-specific career planning assertions passed (pure TypeScript).');
JS
