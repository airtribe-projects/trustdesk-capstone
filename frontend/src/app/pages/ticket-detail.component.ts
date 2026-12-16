import { Component, inject, OnInit } from '@angular/core';
import { CurrencyPipe, DatePipe, JsonPipe, NgFor, NgIf, PercentPipe, TitleCasePipe } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { AiTrace, AuditEvent, KbDocument, TicketDetail, ToolAction } from '../core/models';
import { AuthService } from '../core/auth.service';

@Component({
  standalone: true,
  imports: [CurrencyPipe, DatePipe, JsonPipe, NgFor, NgIf, PercentPipe, TitleCasePipe, RouterLink],
  template: `
    <section class="page-wrap" *ngIf="ticket as t">
      <a routerLink="/tickets" class="back-link">← Back to inbox</a>
      <div class="detail-heading">
        <div><span class="eyebrow">{{ t.ticketId }} · {{ t.channel | titlecase }}</span><h1>{{ t.subject }}</h1><p class="muted">Received {{ t.createdAt | date:'MMM d, y, h:mm a' }}</p></div>
        <div class="heading-actions"><span class="status-badge" [attr.data-status]="t.status">{{ statusLabel(t.status) }}</span></div>
      </div>
      <div class="workbench-grid">
        <div class="left-column">
          <section class="panel">
            <div class="panel-heading"><div><span class="eyebrow">CONVERSATION</span><h2>Message thread</h2></div><span class="channel-tag">{{ t.channel }}</span></div>
            <div class="message-thread">
              <article class="message-bubble" *ngFor="let message of t.messages"
                [class.message-customer]="message.senderRole === 'CUSTOMER'"
                [class.message-agent]="message.senderRole === 'AGENT'"
                [class.message-system]="message.senderRole === 'SYSTEM'">
                <div class="message-meta">
                  <strong>{{ message.senderName }}</strong>
                  <span class="message-role" [attr.data-role]="message.senderRole">{{ message.senderRole | titlecase }}</span>
                  <time>{{ message.createdAt | date:'MMM d, y, h:mm a' }}</time>
                </div>
                <p class="customer-message">{{ message.body }}</p>
              </article>
            </div>
            <details class="customer-reply-composer">
              <summary>Simulate Customer Reply</summary>
              <label class="reply-label" for="customer-reply">Customer follow-up</label>
              <textarea id="customer-reply" rows="4" [value]="customerReply"
                (input)="customerReply = inputValue($event)"
                placeholder="Add a customer follow-up to continue the conversation"></textarea>
              <button class="button button-outline" (click)="sendCustomerReply()"
                [disabled]="messageSending || !customerReply.trim()">
                {{ messageSending ? 'Sending…' : 'Send as Customer' }}
              </button>
            </details>
            <p *ngIf="messageNotice" class="notice notice-info">{{ messageNotice }}</p>
            <p *ngIf="messageError" class="notice notice-error">{{ messageError }}</p>
          </section>
          <section class="panel">
            <div class="panel-heading"><div><span class="eyebrow">CUSTOMER PROFILE</span><h2>{{ t.customer.name }}</h2></div><span class="tier-tag">{{ t.customer.tier }}</span></div>
            <div class="profile-grid">
              <div><small>Email</small><strong>{{ t.customer.email }}</strong></div><div><small>Country</small><strong>{{ t.customer.country }}</strong></div>
              <div><small>Customer since</small><strong>{{ t.customer.createdAt | date:'MMM d, y' }}</strong></div><div><small>Verification</small><strong [class.text-success]="t.customer.verified">{{ t.customer.verified ? 'Verified' : 'Not verified' }}</strong></div>
            </div>
          </section>
          <section class="panel">
            <div class="panel-heading"><div><span class="eyebrow">ORDER CONTEXT</span><h2>{{ t.order?.orderId || 'No linked order' }}</h2></div><span *ngIf="t.order" class="status-badge" [attr.data-status]="t.order.status">{{ t.order.status | titlecase }}</span></div>
            <ng-container *ngIf="t.order as order">
              <div class="profile-grid">
                <div><small>Order placed</small><strong>{{ order.placedAt | date:'MMM d, y' }}</strong></div><div><small>Delivered</small><strong>{{ order.deliveredAt ? (order.deliveredAt | date:'MMM d, y') : 'Not delivered' }}</strong></div>
                <div><small>Return eligibility until</small><strong>{{ order.eligibleReturnUntil ? (order.eligibleReturnUntil | date:'MMM d, y') : 'Not specified' }}</strong></div><div><small>Total</small><strong>{{ order.total | currency:order.currency }}</strong></div>
              </div>
              <div class="date-anchor"><span class="date-anchor-icon">i</span><span>Eligibility is evaluated at <strong>ticket.createdAt</strong> ({{ t.createdAt | date:'MMM d, y' }}), against order date {{ order.placedAt | date:'MMM d, y' }} — not today.</span></div>
            </ng-container>
          </section>
        </div>
        <div class="right-column">
          <section class="panel ai-panel">
            <div class="panel-heading"><div><span class="eyebrow">AI WORKBENCH</span><h2>Assist with this ticket</h2></div><span class="ai-spark">✦</span></div>
            <div class="ai-actions">
              <button class="button button-outline" (click)="runTriage()" [disabled]="triageLoading"><span class="spinner spinner-dark" *ngIf="triageLoading"></span>Run AI Triage</button>
              <button class="button button-primary" (click)="generateDraft()" [disabled]="draftLoading"><span class="spinner" *ngIf="draftLoading"></span>Generate Cited Draft</button>
            </div>
            <p *ngIf="actionError" class="notice notice-error">{{ actionError }}</p>
            <div class="triage-card" *ngIf="triage || t.category">
              <div class="card-title-row"><strong>Triage</strong><span class="status-badge" [class.status-escalated]="triage?.escalate ?? t.escalated">{{ (triage?.escalate ?? t.escalated) ? 'Escalation recommended' : 'No escalation' }}</span></div>
              <div class="triage-fields">
                <div><small>Category</small><span class="category-badge" [attr.data-category]="triage?.category || t.category">{{ (triage?.category || t.category || 'general') | titlecase }}</span></div>
                <div><small>Priority</small><span class="priority-pill" [attr.data-priority]="triage?.priority || t.priority">{{ (triage?.priority || t.priority || 'medium') | titlecase }}</span></div>
              </div>
              <p class="reason" *ngIf="triage?.escalationReason || t.escalationReason">{{ triage?.escalationReason || t.escalationReason }}</p>
              <small *ngIf="triage?.traceId" class="trace-ref">Trace {{ triage?.traceId }}</small>
            </div>
            <div class="draft-card" *ngIf="draftText">
              <div class="card-title-row"><div><strong>Draft reply</strong><small class="confidence">Confidence {{ draftConfidence | percent:'1.0-0' }}</small></div>
                <div class="draft-actions">
                  <button class="copy-button" (click)="copyDraft()">Copy</button>
                  <button class="button button-primary send-draft-button" (click)="sendDraftToCustomer()"
                    [disabled]="messageSending">{{ messageSending ? 'Sending…' : 'Send Draft to Customer' }}</button>
                </div>
              </div>
              <p class="draft-text">{{ draftText }}</p>
              <div class="citation-row" *ngIf="citations.length"><small>GROUNDED IN</small><button class="citation-chip" *ngFor="let citation of citations" (click)="openDocument(citation)">[{{ citation }}] ↗</button></div>
              <div *ngIf="draftTraceId" class="trace-ref">Draft trace {{ draftTraceId }}</div>
            </div>
          </section>

          <section class="panel" *ngIf="t.toolActions.length">
            <div class="panel-heading"><div><span class="eyebrow">HUMAN APPROVAL REQUIRED</span><h2>Recommended actions</h2></div><span class="approval-mark">✓</span></div>
            <article class="action-card" *ngFor="let action of t.toolActions">
              <div class="card-title-row"><strong>{{ action.toolName }}</strong><span class="status-badge" [attr.data-status]="action.status">{{ action.status.replace('_', ' ') | titlecase }}</span></div>
              <small class="muted">Recommended by {{ action.recommendedBy || 'TrustDesk AI' }}</small>
              <pre class="json-payload">{{ action.payload | json }}</pre>
              <label class="idempotency-label">Idempotency key
                <input [value]="idempotencyKeys[action.id] || ''" (input)="setKey(action.id, $event)" readonly>
              </label>
              <p *ngIf="actionMessages[action.id]" class="notice notice-info">{{ actionMessages[action.id] }}</p>
              <div class="action-buttons" *ngIf="action.status === 'PENDING_APPROVAL' && isSupervisor()">
                <button class="button button-primary" (click)="approve(action)" [disabled]="busyAction === action.id">Approve action</button>
                <button class="button button-danger-outline" (click)="reject(action)"
                  [disabled]="busyAction === action.id || !reviewNotes[action.id]?.trim()">Reject</button>
              </div>
              <label class="review-note" *ngIf="isSupervisor() && action.status === 'PENDING_APPROVAL'">
                Reviewer note
                <input [value]="reviewNotes[action.id] || ''" (input)="setReviewNote(action.id, $event)"
                  maxlength="1000" placeholder="Add a short decision note">
              </label>
              <p class="notice notice-info maker-checker-lock"
                *ngIf="!isSupervisor() && action.status === 'PENDING_APPROVAL'">
                Supervisor approval required (Maker-Checker policy)
              </p>
              <small class="reviewed-by" *ngIf="action.reviewedBy">Reviewed by {{ action.reviewedBy }}</small>
            </article>
          </section>

          <details class="panel inspector" open>
            <summary><span><span class="eyebrow">OBSERVABILITY</span><strong>Guardrail & Trace Inspector</strong></span><span class="chevron">⌄</span></summary>
            <div class="trace-list" *ngIf="t.recentTraces.length; else noTraces">
              <article class="trace-item" *ngFor="let trace of t.recentTraces">
                <div class="trace-top"><strong>{{ trace.runType }}</strong><span class="status-badge" [attr.data-status]="trace.finalStatus">{{ trace.finalStatus }}</span></div>
                <div class="trace-meta"><span>{{ trace.modelUsed || 'model unavailable' }}</span><span>{{ trace.latencyMs ?? '—' }} ms</span></div>
                <small class="muted">Retrieved document IDs</small>
                <div class="citation-row"><span class="citation-chip static-chip" *ngFor="let id of trace.retrievedDocIds">{{ id }}</span><span *ngIf="!trace.retrievedDocIds?.length" class="muted">None</span></div>
                <div class="guardrail-flags">
                  <span *ngFor="let flag of guardrailFlags(trace)" class="flag-chip" [class.flag-warning]="flag.toLowerCase().includes('adversarial') || flag.toLowerCase().includes('blocked') || flag.toLowerCase().includes('quarantined')">{{ flag }}</span>
                  <span class="muted" *ngIf="!guardrailFlags(trace).length">No guardrail flags recorded</span>
                </div>
                <small class="trace-ref">Trace ID {{ trace.id }}</small>
              </article>
            </div>
            <ng-template #noTraces><p class="muted">Triage and draft traces will appear here.</p></ng-template>
            <section class="audit-trail">
              <div class="audit-heading"><span class="eyebrow">GOVERNANCE</span><strong>Governance Audit Trail</strong></div>
              <article class="audit-event" *ngFor="let event of auditEvents">
                <div class="audit-event-heading">
                  <span class="audit-event-badge" [attr.data-event]="event.eventType">{{ event.eventType.replaceAll('_', ' ') }}</span>
                  <time>{{ event.createdAt | date:'MMM d, y, h:mm a' }}</time>
                </div>
                <div class="audit-actor">{{ event.actorEmail }} · {{ event.actorRole }}</div>
                <p *ngIf="event.decisionNote">{{ event.decisionNote }}</p>
              </article>
              <p class="muted" *ngIf="!auditEvents.length">No governance events recorded for this ticket.</p>
            </section>
          </details>
        </div>
      </div>
    </section>
    <section class="page-wrap empty-state" *ngIf="!ticket && !loadError"><span class="spinner spinner-dark"></span> Loading ticket…</section>
    <section class="page-wrap" *ngIf="loadError"><p class="notice notice-error">{{ loadError }}</p><a routerLink="/tickets" class="back-link">Return to inbox</a></section>

    <div class="modal-backdrop" *ngIf="document" (click)="document = null">
      <section class="document-modal" role="dialog" aria-modal="true" [attr.aria-label]="document.title" (click)="$event.stopPropagation()">
        <div class="panel-heading"><div><span class="eyebrow">{{ document.docId }}</span><h2>{{ document.title }}</h2></div><button class="close-button" (click)="document = null" aria-label="Close document">×</button></div>
        <p class="document-content">{{ document.content }}</p><small class="muted">{{ document.sourcePath }}</small>
      </section>
    </div>
  `
})
export class TicketDetailComponent implements OnInit {
  private readonly api = inject(ApiService);
  private readonly route = inject(ActivatedRoute);
  private readonly auth = inject(AuthService);
  ticket: TicketDetail | null = null;
  triage: { category: string; priority: string; escalate: boolean; escalationReason: string | null; traceId: string } | null = null;
  draftText = '';
  citations: string[] = [];
  draftConfidence = 0;
  draftTraceId = '';
  document: KbDocument | null = null;
  loadError = '';
  actionError = '';
  triageLoading = false;
  draftLoading = false;
  busyAction = '';
  idempotencyKeys: Record<string, string> = {};
  actionMessages: Record<string, string> = {};
  customerReply = '';
  messageSending = false;
  messageNotice = '';
  messageError = '';
  auditEvents: AuditEvent[] = [];
  reviewNotes: Record<string, string> = {};

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (id) this.load(id);
  }

  load(id: string): void {
    this.api.auditEvents(id).subscribe({
      next: (events) => this.auditEvents = events,
      error: () => this.actionError = 'Governance audit events could not be loaded.'
    });
    this.api.ticket(id).subscribe({
      next: (ticket) => {
        this.ticket = ticket;
        if (!this.draftText && ticket.latestDraft) {
          this.draftText = ticket.latestDraft.replyText;
          this.citations = ticket.latestDraft.citedDocIds ?? [];
          this.draftConfidence = ticket.latestDraft.confidence;
        }
        for (const action of ticket.toolActions) {
          this.idempotencyKeys[action.id] ||= action.idempotencyKey || this.makeIdempotencyKey();
        }
      },
      error: () => this.loadError = 'This ticket could not be found or loaded.'
    });
  }

  runTriage(): void {
    if (!this.ticket) return;
    this.triageLoading = true;
    this.actionError = '';
    this.api.triage(this.ticket.ticketId).subscribe({
      next: (result) => {
        this.triage = result;
        this.triageLoading = false;
        this.load(this.ticket!.ticketId);
      },
      error: () => { this.triageLoading = false; this.actionError = 'Triage failed. Please try again.'; }
    });
  }

  generateDraft(): void {
    if (!this.ticket) return;
    this.draftLoading = true;
    this.actionError = '';
    this.api.draft(this.ticket.ticketId).subscribe({
      next: (result) => {
        this.draftText = result.replyText;
        this.citations = result.citations;
        this.draftConfidence = result.confidence;
        this.draftTraceId = result.traceId;
        this.draftLoading = false;
        this.load(this.ticket!.ticketId);
      },
      error: () => { this.draftLoading = false; this.actionError = 'Draft generation failed. Please try again.'; }
    });
  }

  openDocument(id: string): void {
    this.api.document(id).subscribe({
      next: (doc) => this.document = doc,
      error: () => this.actionError = `Could not load knowledge-base document ${id}.`
    });
  }

  copyDraft(): void {
    if (this.draftText) void navigator.clipboard.writeText(this.draftText);
  }

  sendDraftToCustomer(): void {
    if (!this.ticket || !this.draftText) return;
    this.postMessage({
      senderRole: 'AGENT',
      body: this.draftText,
      ...(this.draftTraceId ? { traceId: this.draftTraceId } : {})
    }, 'Draft sent to customer.');
  }

  sendCustomerReply(): void {
    if (!this.ticket || !this.customerReply.trim()) return;
    const body = this.customerReply.trim();
    this.postMessage({ senderRole: 'CUSTOMER', body }, 'Customer reply added to the thread.', () => {
      this.customerReply = '';
    });
  }

  inputValue(event: Event): string {
    return (event.target as HTMLTextAreaElement).value;
  }

  statusLabel(status: string): string {
    if (status.toUpperCase() === 'WAITING_ON_CUSTOMER') return 'Waiting on customer';
    return status.replaceAll('_', ' ').replace(/\b\w/g, (letter) => letter.toUpperCase());
  }

  private postMessage(message: { senderRole: 'AGENT' | 'CUSTOMER'; body: string; traceId?: string },
                      confirmation: string, onSuccess?: () => void): void {
    if (!this.ticket) return;
    const ticketId = this.ticket.ticketId;
    this.messageSending = true;
    this.messageNotice = '';
    this.messageError = '';
    this.api.postTicketMessage(ticketId, message).subscribe({
      next: () => {
        onSuccess?.();
        this.messageNotice = confirmation;
        this.messageSending = false;
        this.load(ticketId);
      },
      error: () => {
        this.messageError = 'The message could not be posted. Please try again.';
        this.messageSending = false;
      }
    });
  }

  setKey(actionId: string, event: Event): void {
    this.idempotencyKeys[actionId] = (event.target as HTMLInputElement).value;
  }

  isSupervisor(): boolean {
    return this.auth.role() === 'SUPERVISOR';
  }

  setReviewNote(actionId: string, event: Event): void {
    this.reviewNotes[actionId] = (event.target as HTMLInputElement).value;
  }

  approve(action: ToolAction): void {
    if (!this.isSupervisor()) return;
    this.busyAction = action.id;
    this.api.approve(action.id, this.idempotencyKeys[action.id], this.reviewNotes[action.id]?.trim() ?? '').subscribe({
      next: (result) => {
        this.actionMessages[action.id] = `Action ${result.status.toLowerCase()}${result.replayed ? ' (original result returned)' : ''}. Trace ${result.executionTraceId}.`;
        this.busyAction = '';
        this.load(this.ticket!.ticketId);
      },
      error: (error: { error?: { detail?: string } }) => {
        this.actionMessages[action.id] = error.error?.detail || 'Approval failed. The action may conflict with a previous execution.';
        this.busyAction = '';
      }
    });
  }

  reject(action: ToolAction): void {
    if (!this.isSupervisor()) return;
    const reason = this.reviewNotes[action.id]?.trim();
    if (!reason) return;
    this.busyAction = action.id;
    this.api.reject(action.id, reason.trim()).subscribe({
      next: (result) => {
        this.actionMessages[action.id] = `Action rejected. Trace ${result.traceId}.`;
        this.busyAction = '';
        this.load(this.ticket!.ticketId);
      },
      error: () => {
        this.actionMessages[action.id] = 'The action could not be rejected.';
        this.busyAction = '';
      }
    });
  }

  guardrailFlags(trace: AiTrace): string[] {
    const result = trace.guardrailResult;
    if (!result) return [];
    const flags: string[] = [];
    const redactedTypes = result['piiRedactedTypes'];
    if (Array.isArray(redactedTypes) && redactedTypes.length) {
      flags.push(`PII redacted: ${redactedTypes.filter((item): item is string => typeof item === 'string').join(', ')}`);
    }
    const redactionCount = result['piiRedactionCount'];
    if (typeof redactionCount === 'number' && redactionCount > 0) {
      flags.push(`PII values masked: ${redactionCount}`);
    }
    const quarantinedDocIds = result['quarantinedDocIds'];
    if (Array.isArray(quarantinedDocIds)) {
      for (const id of quarantinedDocIds) {
        if (typeof id === 'string') flags.push(`Quarantined KB: ${id}`);
      }
    }
    for (const [key, value] of Object.entries(result)) {
      if (key === 'piiRedactedTypes' || key === 'piiRedactionCount' || key === 'quarantinedDocIds') continue;
      if (Array.isArray(value)) {
        for (const item of value) if (typeof item === 'string') flags.push(item);
      } else if (typeof value === 'string' && /flag|block|inject|adversarial|pii|finding/i.test(key)) {
        flags.push(`${key}: ${value}`);
      } else if (value === true) {
        flags.push(key);
      }
    }
    return [...new Set(flags)];
  }

  private makeIdempotencyKey(): string {
    return globalThis.crypto?.randomUUID?.() ?? `trustdesk-${Date.now()}-${Math.random().toString(16).slice(2)}`;
  }
}
