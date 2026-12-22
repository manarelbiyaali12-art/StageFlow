import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { toParams } from './http-params';
import { AdminCompany, AdminDashboard, MatchingEvaluation, AdminOffer, AuditDto, Category, Page, ReportDto, Skill, UserSummary } from './models';

@Injectable({ providedIn: 'root' })
export class AdminApi {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/v1/admin';

  dashboard(): Observable<AdminDashboard> { return this.http.get<AdminDashboard>(`${this.base}/dashboard`); }
  matchingEvaluation(): Observable<MatchingEvaluation> { return this.http.get<MatchingEvaluation>(`${this.base}/matching/evaluation`); }
  users(q: string, role: string, status: string, page: number): Observable<Page<UserSummary>> {
    return this.http.get<Page<UserSummary>>(`${this.base}/users`, { params: toParams({ q, role, status, page, size: 20 }) });
  }
  suspend(id: number, reason: string): Observable<UserSummary> { return this.http.post<UserSummary>(`${this.base}/users/${id}/suspend`, { reason }); }
  reactivate(id: number): Observable<UserSummary> { return this.http.post<UserSummary>(`${this.base}/users/${id}/reactivate`, {}); }
  companies(): Observable<AdminCompany[]> { return this.http.get<AdminCompany[]>(`${this.base}/companies`); }
  verify(id: number) { return this.http.post<void>(`${this.base}/companies/${id}/verify`, {}); }
  offers(): Observable<AdminOffer[]> { return this.http.get<AdminOffer[]>(`${this.base}/offers`); }
  moderate(id: number, action: 'PAUSE' | 'ARCHIVE', reason: string) { return this.http.post<void>(`${this.base}/offers/${id}/moderate`, { action, reason }); }
  reports(): Observable<ReportDto[]> { return this.http.get<ReportDto[]>(`${this.base}/reports`); }
  resolve(id: number, status: 'RESOLVED' | 'DISMISSED', resolution: string) { return this.http.post<void>(`${this.base}/reports/${id}/resolve`, { status, resolution }); }
  addSkill(name: string, family: string): Observable<Skill> { return this.http.post<Skill>(`${this.base}/skills`, { name, family }); }
  addCategory(name: string): Observable<Category> { return this.http.post<Category>(`${this.base}/categories`, { name }); }
  audit(page: number): Observable<Page<AuditDto>> { return this.http.get<Page<AuditDto>>(`${this.base}/audit-logs`, { params: { page, size: 30 } }); }
}
