import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { environment } from '../../environments/environment';
import {
  ActionApprovalResponse, ActionRejectionResponse, AiTrace, DraftGenerationResponse,
  EvalRun, EvalRunAccepted, KbDocument, Page, TicketDetail, TicketSummary, TriageResponse
} from './models';

@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly http = inject(HttpClient);
  private readonly base = environment.apiBaseUrl;

  listTickets(filters: Record<string, string>, page: number) {
    let params = new HttpParams().set('page', page).set('size', 20);
    for (const [key, value] of Object.entries(filters)) {
      if (value) params = params.set(key, value);
    }
    return this.http.get<Page<TicketSummary>>(`${this.base}/tickets`, { params });
  }

  ticket(id: string) {
    return this.http.get<TicketDetail>(`${this.base}/tickets/${encodeURIComponent(id)}`);
  }

  triage(id: string) {
    return this.http.post<TriageResponse>(`${this.base}/tickets/${encodeURIComponent(id)}/triage`, {});
  }

  draft(id: string) {
    return this.http.post<DraftGenerationResponse>(`${this.base}/tickets/${encodeURIComponent(id)}/draft`, {});
  }

  document(id: string) {
    return this.http.get<KbDocument>(`${this.base}/kb-documents/${encodeURIComponent(id)}`);
  }

  traces(ticketId: string) {
    const params = new HttpParams().set('ticketId', ticketId).set('size', 20);
    return this.http.get<Page<AiTrace>>(`${this.base}/traces`, { params });
  }

  approve(actionId: string, idempotencyKey: string) {
    return this.http.post<ActionApprovalResponse>(`${this.base}/actions/${actionId}/approve`, {}, {
      headers: { 'Idempotency-Key': idempotencyKey }
    });
  }

  reject(actionId: string, reason: string) {
    return this.http.post<ActionRejectionResponse>(`${this.base}/actions/${actionId}/reject`, { reason });
  }

  startEvaluation() {
    return this.http.post<EvalRunAccepted>(`${this.base}/evals/run`, {});
  }

  evaluation(id: string) {
    return this.http.get<EvalRun>(`${this.base}/evals/${id}`);
  }

  latestEvaluation() {
    return this.http.get<EvalRun>(`${this.base}/evals/latest`);
  }
}
