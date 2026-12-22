import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { toParams } from './http-params';
import { CompanyCard, CompanyProfile, OfferCard, OfferDetail, Page, PublicStats } from './models';

export interface OfferSearch {
  q?: string; city?: string; workMode?: string; type?: string; level?: string; categoryId?: number | null;
  skillId?: number | null; paid?: boolean; maxDuration?: number | null; postedWithinDays?: number | null;
  companyId?: number | null; sort?: string; page?: number; size?: number;
}

/** Public, unauthenticated endpoints. */
@Injectable({ providedIn: 'root' })
export class InternshipsApi {
  private readonly http = inject(HttpClient);

  search(s: OfferSearch): Observable<Page<OfferCard>> {
    return this.http.get<Page<OfferCard>>('/api/v1/internships', { params: toParams({ ...s }) });
  }
  detail(id: number): Observable<OfferDetail> { return this.http.get<OfferDetail>(`/api/v1/internships/${id}`); }
  similar(id: number): Observable<OfferCard[]> { return this.http.get<OfferCard[]>(`/api/v1/internships/${id}/similar`); }
  report(id: number, reason: string, details: string) { return this.http.post<void>(`/api/v1/internships/${id}/reports`, { reason, details }); }
  companies(q?: string, page = 0): Observable<Page<CompanyCard>> {
    return this.http.get<Page<CompanyCard>>('/api/v1/companies', { params: toParams({ q, page, size: 24 }) });
  }
  company(slug: string): Observable<CompanyProfile> { return this.http.get<CompanyProfile>(`/api/v1/companies/${slug}`); }
  stats(): Observable<PublicStats> { return this.http.get<PublicStats>('/api/v1/stats/public'); }
}
