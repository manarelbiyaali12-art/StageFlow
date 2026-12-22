import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { AccountSession, DeletionStatus, InvitationDto, InvitationPreview, NotificationPreferences, TeamDto, TeamMemberDto } from './models';

@Injectable({ providedIn: 'root' })
export class AccountApi {
  private readonly http = inject(HttpClient);

  preferences(): Observable<NotificationPreferences> { return this.http.get<NotificationPreferences>('/api/v1/notification-preferences'); }
  savePreferences(p: NotificationPreferences): Observable<NotificationPreferences> { return this.http.put<NotificationPreferences>('/api/v1/notification-preferences', p); }

  // --- account security (any role)
  sessions(): Observable<AccountSession[]> { return this.http.get<AccountSession[]>('/api/v1/account/sessions'); }
  revokeSession(id: string): Observable<void> { return this.http.delete<void>(`/api/v1/account/sessions/${encodeURIComponent(id)}`); }
  revokeOtherSessions(): Observable<void> { return this.http.post<void>('/api/v1/account/sessions/revoke-others', {}); }
  revokeAllSessions(): Observable<void> { return this.http.post<void>('/api/v1/account/sessions/revoke-all', {}); }
  changePassword(currentPassword: string, newPassword: string): Observable<void> {
    return this.http.post<void>('/api/v1/account/change-password', { currentPassword, newPassword });
  }

  // --- personal data (any role)
  exportData(): Observable<Blob> { return this.http.get('/api/v1/account/data-export', { responseType: 'blob' }); }
  deletionStatus(): Observable<DeletionStatus> { return this.http.get<DeletionStatus>('/api/v1/account/deletion'); }
  requestDeletion(password: string): Observable<DeletionStatus> { return this.http.post<DeletionStatus>('/api/v1/account/deletion', { password }); }
  cancelDeletion(): Observable<void> { return this.http.delete<void>('/api/v1/account/deletion'); }

  team(): Observable<TeamDto> { return this.http.get<TeamDto>('/api/v1/recruiter/team'); }
  invite(email: string, role: 'OWNER' | 'MEMBER'): Observable<InvitationDto> { return this.http.post<InvitationDto>('/api/v1/recruiter/team/invitations', { email, role }); }
  revokeInvitation(id: number): Observable<void> { return this.http.delete<void>(`/api/v1/recruiter/team/invitations/${id}`); }
  changeRole(memberId: number, role: 'OWNER' | 'MEMBER'): Observable<TeamMemberDto> { return this.http.patch<TeamMemberDto>(`/api/v1/recruiter/team/members/${memberId}`, { role }); }
  removeMember(memberId: number): Observable<void> { return this.http.delete<void>(`/api/v1/recruiter/team/members/${memberId}`); }

  previewInvitation(token: string): Observable<InvitationPreview> { return this.http.get<InvitationPreview>('/api/v1/invitations/preview', { params: { token } }); }
  acceptInvitation(token: string): Observable<void> { return this.http.post<void>('/api/v1/invitations/accept', { token }); }
}
