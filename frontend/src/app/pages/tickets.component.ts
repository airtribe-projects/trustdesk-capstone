import { Component, inject, OnInit } from '@angular/core';
import { DatePipe, NgFor, NgIf, TitleCasePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { TicketSummary } from '../core/models';

@Component({
  standalone: true,
  imports: [DatePipe, NgFor, NgIf, TitleCasePipe, FormsModule, RouterLink],
  template: `
    <section class="page-wrap">
      <div class="page-heading">
        <div><span class="eyebrow">SUPPORT WORKSPACE</span><h1>Inbox</h1><p class="muted">A focused view of every customer conversation.</p></div>
        <div class="heading-stat"><strong>{{ total }}</strong><span>tickets in queue</span></div>
      </div>
      <div class="panel">
        <div class="toolbar">
          <div class="filter-label"><span class="filter-icon">⌕</span><span>Filter tickets</span></div>
          <select aria-label="Filter by status" [(ngModel)]="filters['status']" (change)="load(0)">
            <option value="">All statuses</option><option value="open">Open</option><option value="in_progress">In progress</option><option value="resolved">Resolved</option>
          </select>
          <select aria-label="Filter by category" [(ngModel)]="filters['category']" (change)="load(0)">
            <option value="">All categories</option><option value="shipping">Shipping</option><option value="refund">Refund</option><option value="warranty">Warranty</option><option value="billing">Billing</option><option value="account_security">Account security</option><option value="general">General</option>
          </select>
          <select aria-label="Filter by priority" [(ngModel)]="filters['priority']" (change)="load(0)">
            <option value="">All priorities</option><option value="urgent">Urgent</option><option value="high">High</option><option value="medium">Medium</option><option value="low">Low</option>
          </select>
          <select aria-label="Filter escalation" [(ngModel)]="filters['escalated']" (change)="load(0)">
            <option value="">All tickets</option><option value="true">Escalated</option><option value="false">Not escalated</option>
          </select>
        </div>
        <div *ngIf="error" class="empty-state notice-error">{{ error }}</div>
        <div class="table-scroll" *ngIf="!error">
          <table>
            <thead><tr><th>Ticket</th><th>Category</th><th>Priority</th><th>Escalation</th><th>Status</th><th>Created</th><th></th></tr></thead>
            <tbody>
              <tr *ngFor="let ticket of tickets">
                <td><div class="ticket-title"><strong>{{ ticket.subject }}</strong><small>{{ ticket.ticketId }} · {{ ticket.customerId }}</small></div></td>
                <td><span class="category-badge" [attr.data-category]="ticket.category || 'general'">{{ ticket.category || 'Unclassified' | titlecase }}</span></td>
                <td><span class="priority-pill" [attr.data-priority]="ticket.priority || 'low'"><i></i>{{ ticket.priority || '—' | titlecase }}</span></td>
                <td><span class="escalation" [class.escalated]="ticket.escalated">{{ ticket.escalated ? 'Escalated' : '—' }}</span></td>
                <td><span class="status-badge" [attr.data-status]="ticket.status">{{ ticket.status.replace('_', ' ') | titlecase }}</span></td>
                <td class="date-cell">{{ ticket.createdAt | date:'MMM d, y' }}</td>
                <td><a class="row-link" [routerLink]="['/tickets', ticket.ticketId]" aria-label="Open ticket">→</a></td>
              </tr>
              <tr *ngIf="!loading && tickets.length === 0"><td colspan="7" class="empty-state">No tickets match these filters.</td></tr>
              <tr *ngIf="loading"><td colspan="7" class="empty-state"><span class="spinner spinner-dark"></span> Loading tickets…</td></tr>
            </tbody>
          </table>
        </div>
        <div class="pagination">
          <span>Page {{ page + 1 }} of {{ pages || 1 }}</span>
          <div><button class="button button-outline button-small" (click)="load(page - 1)" [disabled]="page <= 0 || loading">Previous</button><button class="button button-outline button-small" (click)="load(page + 1)" [disabled]="page + 1 >= pages || loading">Next</button></div>
        </div>
      </div>
    </section>
  `
})
export class TicketsComponent implements OnInit {
  private readonly api = inject(ApiService);
  tickets: TicketSummary[] = [];
  filters: Record<string, string> = { status: '', category: '', priority: '', escalated: '' };
  total = 0;
  pages = 0;
  page = 0;
  loading = false;
  error = '';

  ngOnInit(): void { this.load(0); }

  load(page: number): void {
    this.page = Math.max(0, page);
    this.loading = true;
    this.error = '';
    this.api.listTickets(this.filters, this.page).subscribe({
      next: (response) => {
        this.tickets = response.content;
        this.total = response.totalElements;
        this.pages = response.totalPages;
        this.page = response.number;
        this.loading = false;
      },
      error: () => {
        this.loading = false;
        this.error = 'Tickets could not be loaded. Please try again.';
      }
    });
  }
}
