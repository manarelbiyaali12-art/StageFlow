import { careerPlan } from './career-plan';
describe('careerPlan', () => {
  it('prioritizes required skills without duplicates or conflicting strengths', () => {
    expect(careerPlan({missingRequiredSkills:[' Java ', 'Java'], missingNiceToHaveSkills:['Java','Docker'], matchedSkills:['SQL','Java','Docker']})).toEqual({required:['Java'],optional:['Docker'],strengths:['SQL']});
  });
  it('bounds the plan and does not invent skills', () => {
    expect(careerPlan({missingRequiredSkills:[],missingNiceToHaveSkills:[],matchedSkills:[]})).toEqual({required:[],optional:[],strengths:[]});
    expect(careerPlan({missingRequiredSkills:['1','2','3','4','5','6'],missingNiceToHaveSkills:[],matchedSkills:[]} ).required).toHaveLength(5);
  });
});
