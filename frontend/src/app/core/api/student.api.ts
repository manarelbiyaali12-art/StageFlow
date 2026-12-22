import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  FavoriteDto, InterviewDto, MatchResult, Recommendation, ResumeDto, SkillGapReport, StudentApplication,
  StudentApplicationDetail, StudentDashboard, StudentProfile,
} from './models';

@Injectable({ providedIn: 'root' })
export class StudentApi {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/v1/me';

  dashboard(): Observable<StudentDashboard> { return this.http.get<StudentDashboard>(`${this.base}/dashboard`); }
  profile(): Observable<StudentProfile> { return this.http.get<StudentProfile>(`${this.base}/profile`); }
  updateProfile(body: Partial<Record<string, unknown>>): Observable<StudentProfile> { return this.http.put<StudentProfile>(`${this.base}/profile`, body); }
  updateSkills(skills: { skillId: number; level: number }[]): Observable<StudentProfile> {
    return this.http.put<StudentProfile>(`${this.base}/profile/skills`, { skills });
  }
  uploadResume(file: File, label: string): Observable<ResumeDto> {
    const form = new FormData();
    form.append('file', file);
    form.append('label', label);
    return this.http.post<ResumeDto>(`${this.base}/resumes`, form);
  }
  deleteResume(id: number) { return this.http.delete<void>(`${this.base}/resumes/${id}`); }
  resumeUrl(id: number): string { return `${this.base}/resumes/${id}/file`; }

  match(offerId: number): Observable<MatchResult> { return this.http.get<MatchResult>(`${this.base}/matches/${offerId}`); }
  recommendations(limit = 6): Observable<Recommendation[]> { return this.http.get<Recommendation[]>(`${this.base}/recommendations`, { params: { limit } }); }
  skillGap(): Observable<SkillGapReport> { return this.http.get<SkillGapReport>(`${this.base}/skill-gap`); }

  apply(offerId: number, resumeId: number | null, coverLetter: string): Observable<StudentApplicationDetail> {
    return this.http.post<StudentApplicationDetail>(`/api/v1/internships/${offerId}/applications`, { resumeId, coverLetter });
  }
  applications(): Observable<StudentApplication[]> { return this.http.get<StudentApplication[]>(`${this.base}/applications`); }
  application(id: number): Observable<StudentApplicationDetail> { return this.http.get<StudentApplicationDetail>(`${this.base}/applications/${id}`); }
  withdraw(id: number, reason: string): Observable<StudentApplicationDetail> {
    return this.http.post<StudentApplicationDetail>(`${this.base}/applications/${id}/withdraw`, { reason });
  }
  applicationResumeUrl(id: number): string { return `${this.base}/applications/${id}/resume`; }

  interviews(): Observable<InterviewDto[]> { return this.http.get<InterviewDto[]>(`${this.base}/interviews`); }
  confirmInterview(id: number): Observable<InterviewDto> { return this.http.post<InterviewDto>(`${this.base}/interviews/${id}/confirm`, {}); }
  requestReschedule(id: number, message: string): Observable<InterviewDto> {
    return this.http.post<InterviewDto>(`${this.base}/interviews/${id}/reschedule-request`, { message });
  }

  favorites(): Observable<FavoriteDto[]> { return this.http.get<FavoriteDto[]>(`${this.base}/favorites`); }
  favoriteIds(): Observable<number[]> { return this.http.get<number[]>(`${this.base}/favorites/ids`); }
  addFavorite(offerId: number) { return this.http.put<void>(`${this.base}/favorites/${offerId}`, {}); }
  removeFavorite(offerId: number) { return this.http.delete<void>(`${this.base}/favorites/${offerId}`); }
}
