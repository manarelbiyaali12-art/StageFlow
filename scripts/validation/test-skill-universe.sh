#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
work=$(mktemp -d); trap 'rm -rf "$work"' EXIT
tsc --strict --target es2022 --module commonjs --outDir "$work" frontend/src/app/features/student/skill-universe.ts
node - "$work/skill-universe.js" <<'JS'
const {skillUniverse}=require(process.argv[2]); const a=require('node:assert/strict');
const skills=[{skillId:1,name:'Java',level:3,family:'BACKEND'},{skillId:2,name:'SQL',level:2,family:'DATA'}];
const offers=[{id:8,title:'API',skills:[{skillId:1,name:'Java',required:false},{skillId:1,name:'Java',required:true},{skillId:3,name:'Docker',required:true}]}];
const out=skillUniverse(skills,offers);a.equal(out.length,3);a.equal(out[0].id,1);a.equal(out[0].level,3);a.equal(out[0].offers.length,1);a.equal(out[0].offers[0].required,true);a.equal(out[1].offers.length,0);a.equal(out[2].level,null);a.equal(out[2].family,null);a.equal(out[2].offers[0].id,8);a.equal(skillUniverse([],[]).length,0);a.equal(skills[0].level,3);a.equal(offers[0].skills[0].required,false);
console.log('12 Skill Universe assertions passed (pure TypeScript, not Angular browser integration).');
JS
