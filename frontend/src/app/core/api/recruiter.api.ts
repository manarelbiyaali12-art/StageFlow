import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  ApplicationStatus, CompanyProfile, InterviewDto, NoteDto, OfferStatus, OfferUpsert, Pipeline, PipelineCard,
  RecruiterApplicationDetail, RecruiterDashboard, RecruiterOffer,
} from './models';

export interface ScheduleBody {
  scheduledAt: string; durationMinutes: number; mode: string; location?: string | null; meetingUrl?: string | null;
  instructions?: string | null; internalNotes?: string | null;
}

@Injectable({ providedIn: 'root' })
export class RecruiterApi {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/v1/recruiter';

  dashboard(): Observable<RecruiterDashboard> { return this.http.get<RecruiterDashboard>(`${this.base}/dashboard`); }
  company(): Observable<CompanyProfile> { return this.http.get<CompanyProfile>(`${this.base}/company`); }
  updateCompany(body: Record<string, unknown>): Observable<CompanyProfile> { return this.http.put<CompanyProfile>(`${this.base}/company`, body); }

  offers(): Observable<RecruiterOffer[]> { return this.http.get<RecruiterOffer[]>(`${this.base}/offers`); }
  offer(id: number): Observable<RecruiterOffer> { return this.http.get<RecruiterOffer>(`${this.base}/offers/${id}`); }
  createOffer(body: OfferUpsert): Observable<RecruiterOffer> { return this.http.post<RecruiterOffer>(`${this.base}/offers`, body); }
  updateOffer(id: number, body: OfferUpsert): Observable<RecruiterOffer> { return this.http.put<RecruiterOffer>(`${this.base}/offers/${id}`, body); }
  transition(id: number, target: OfferStatus): Observable<RecruiterOffer> {
    return this.http.post<RecruiterOffer>(`${this.base}/offers/${id}/transition`, { target });
  }
  duplicate(id: number): Observable<RecruiterOffer> { return this.http.post<RecruiterOffer>(`${this.base}/offers/${id}/duplicate`, {}); }

  pipeline(offerId: number): Observable<Pipeline> { return this.http.get<Pipeline>(`${this.base}/offers/${offerId}/pipeline`); }
  candidate(applicationId: number): Observable<RecruiterApplicationDetail> {
    return this.http.get<RecruiterApplicationDetail>(`${this.base}/applications/${applicationId}`);
  }
  changeStatus(applicationId: number, status: ApplicationStatus, note?: string): Observable<PipelineCard> {
    return this.http.patch<PipelineCard>(`${this.base}/applications/${applicationId}/status`, { status, note });
  }
  addNote(applicationId: number, body: string): Observable<NoteDto> { return this.http.post<NoteDto>(`${this.base}/applications/${applicationId}/notes`, { body }); }
  resumeUrl(applicationId: number): string { return `${this.base}/applications/${applicationId}/resume`; }

  interviews(): Observable<InterviewDto[]> { return this.http.get<InterviewDto[]>(`${this.base}/interviews`); }
  schedule(applicationId: number, body: ScheduleBody): Observable<InterviewDto> {
    return this.http.post<InterviewDto>(`${this.base}/applications/${applicationId}/interviews`, body);
  }
  updateInterview(id: number, body: ScheduleBody): Observable<InterviewDto> { return this.http.put<InterviewDto>(`${this.base}/interviews/${id}`, body); }
  cancelInterview(id: number, message: string): Observable<InterviewDto> { return this.http.post<InterviewDto>(`${this.base}/interviews/${id}/cancel`, { message }); }
  completeInterview(id: number): Observable<InterviewDto> { return this.http.post<InterviewDto>(`${this.base}/interviews/${id}/complete`, {}); }
}
