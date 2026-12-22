// k6: run only against a controlled, explicitly authorized staging target.
import http from 'k6/http';
import { check, sleep } from 'k6';
const base = __ENV.STAGEFLOW_BASE_URL;
if (!base) throw new Error('Set STAGEFLOW_BASE_URL to your authorized staging origin');
export const options = {
  stages: [{duration:'20s',target:10},{duration:'45s',target:50},{duration:'45s',target:100},{duration:'20s',target:0}],
  thresholds: {http_req_failed:['rate<0.01'], 'http_req_duration{endpoint:search}':['p(95)<500']},
};
export default function () {
  const r = http.get(`${base}/api/v1/internships?size=10`, {tags:{endpoint:'search'},timeout:'5s'});
  check(r, {'public search HTTP 200':v=>v.status===200});
  sleep(1);
}
