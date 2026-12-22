import { HttpParams } from '@angular/common/http';

/** Builds HttpParams skipping null/undefined/empty values (so filters stay clean in the URL). */
export function toParams(obj: Record<string, unknown>): HttpParams {
  let params = new HttpParams();
  for (const [k, v] of Object.entries(obj)) {
    if (v === null || v === undefined || v === '' || v === false) continue;
    params = params.set(k, String(v));
  }
  return params;
}
