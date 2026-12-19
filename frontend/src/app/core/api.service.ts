import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { environment } from '../../environments/environment';
import {
  ActionApprovalResponse, ActionRejectionResponse, AiTrace, AuditEvent, DraftGenerationResponse,
  EvalRun, EvalRunAccepted, KbDocument, Page, TicketDetail, TicketMessage, TicketMessageRequest,
  TicketSummary, TicketCreateRequest, TriageResponse, EvalRunSummary, EvalComparison,
  CustomerWithOrders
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

  customers() {
    return this.http.get<CustomerWithOrders[]>(`${this.base}/customers`);
  }

  createTicket(request: TicketCreateRequest) {
    return this.http.post<TicketSummary>(`${this.base}/tickets`, request);
  }

  ticket(id: string) {
    return this.http.get<TicketDetail>(`${this.base}/tickets/${encodeURIComponent(id)}`);
  }

  postTicketMessage(id: string, message: TicketMessageRequest) {
    return this.http.post<TicketMessage>(`${this.base}/tickets/${encodeURIComponent(id)}/messages`, message);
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

  auditEvents(ticketId: string) {
    return this.http.get<AuditEvent[]>(`${this.base}/tickets/${encodeURIComponent(ticketId)}/audit-events`);
  }

  approve(actionId: string, idempotencyKey: string, reviewNote: string) {
    return this.http.post<ActionApprovalResponse>(`${this.base}/actions/${actionId}/approve`, { reviewNote }, {
      headers: { 'Idempotency-Key': idempotencyKey }
    });
  }

  reject(actionId: string, reviewNote: string) {
    return this.http.post<ActionRejectionResponse>(`${this.base}/actions/${actionId}/reject`, { reason: reviewNote });
  }

  startEvaluation(runLabel?: string) {
    return this.http.post<EvalRunAccepted>(`${this.base}/evals/run`, { runLabel: runLabel || null });
  }

  evaluationHistory() {
    return this.http.get<EvalRunSummary[]>(`${this.base}/evals`);
  }

  compareEvaluations(baselineRunId: string, candidateRunId: string) {
    const params = new HttpParams().set('baselineRunId', baselineRunId).set('candidateRunId', candidateRunId);
    return this.http.get<EvalComparison>(`${this.base}/evals/compare`, { params });
  }

  evaluation(id: string) {
    return this.http.get<EvalRun>(`${this.base}/evals/${id}`);
  }

  latestEvaluation() {
    return this.http.get<EvalRun>(`${this.base}/evals/latest`);
  }
}
