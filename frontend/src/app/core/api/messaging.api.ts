import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ConversationSummary, MessageDto, ThreadDto } from './models';

@Injectable({ providedIn: 'root' })
export class MessagingApi {
  private readonly http = inject(HttpClient);

  list(): Observable<ConversationSummary[]> { return this.http.get<ConversationSummary[]>('/api/v1/conversations'); }
  open(applicationId: number): Observable<ConversationSummary> {
    return this.http.post<ConversationSummary>(`/api/v1/applications/${applicationId}/conversation`, {});
  }
  thread(id: number): Observable<ThreadDto> { return this.http.get<ThreadDto>(`/api/v1/conversations/${id}`); }
  send(id: number, body: string): Observable<MessageDto> { return this.http.post<MessageDto>(`/api/v1/conversations/${id}/messages`, { body }); }
}
