import { Component, inject, OnInit } from '@angular/core';
import { DatePipe, DecimalPipe, NgFor, NgIf, TitleCasePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { CustomerWithOrders, TicketCreateRequest, TicketSummary } from '../core/models';

@Component({
  standalone: true,
  imports: [DatePipe, DecimalPipe, NgFor, NgIf, TitleCasePipe, FormsModule, RouterLink],
  template: `
    <section class="page-wrap">
      <div class="page-heading">
        <div><span class="eyebrow">SUPPORT WORKSPACE</span><h1>Inbox</h1><p class="muted">A focused view of every customer conversation.</p></div>
        <div class="inbox-heading-actions">
          <div class="heading-stat"><strong>{{ total }}</strong><span>tickets in queue</span></div>
          <button class="button button-primary" type="button" (click)="openNewTicket()">+ New Ticket</button>
        </div>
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
      <div class="modal-backdrop" *ngIf="newTicketOpen" (click)="closeNewTicket()">
        <section class="document-modal new-ticket-modal" role="dialog" aria-modal="true"
                 aria-labelledby="new-ticket-title" (click)="$event.stopPropagation()">
          <div class="modal-heading">
            <div><span class="eyebrow">INBOX</span><h2 id="new-ticket-title">Create a new ticket</h2></div>
            <button type="button" class="button button-quiet close-button" aria-label="Close" (click)="closeNewTicket()">×</button>
          </div>
          <p class="muted">Create a customer conversation to test triage, redaction, replies, and approvals.</p>
          <div *ngIf="customerLoading" class="empty-state"><span class="spinner spinner-dark"></span> Loading customers…</div>
          <p *ngIf="createError" class="notice notice-error">{{ createError }}</p>
          <form *ngIf="!customerLoading" (ngSubmit)="createTicket()">
            <label class="new-ticket-field">Customer
              <select name="customerId" required [(ngModel)]="newTicket.customerId" (ngModelChange)="customerChanged()">
                <option value="">Select a customer</option>
                <option *ngFor="let customer of customers" [value]="customer.customerId">
                  {{ customer.name }} · {{ customer.tier | titlecase }} · {{ customer.verified ? 'Verified' : 'Unverified' }}
                </option>
              </select>
            </label>
            <label class="new-ticket-field">Linked order (optional)
              <select name="orderId" [(ngModel)]="newTicket.orderId" [disabled]="!selectedCustomer">
                <option value="">No linked order</option>
                <option *ngFor="let order of selectedCustomer?.orders" [value]="order.orderId">
                  {{ order.orderId }} · {{ order.status | titlecase }} · {{ order.total | number:'1.0-2' }} {{ order.currency }}
                </option>
              </select>
            </label>
            <label class="new-ticket-field">Channel
              <select name="channel" required [(ngModel)]="newTicket.channel">
                <option value="email">Email</option><option value="chat">Chat</option><option value="web">Web</option>
              </select>
            </label>
            <label class="new-ticket-field">Subject
              <input name="subject" required maxlength="500" [(ngModel)]="newTicket.subject" placeholder="Briefly describe the issue">
            </label>
            <label class="new-ticket-field">Customer message
              <textarea name="body" required maxlength="10000" rows="5" [(ngModel)]="newTicket.body" placeholder="Enter the customer's message"></textarea>
            </label>
            <div class="new-ticket-actions">
              <button type="button" class="button button-outline" (click)="closeNewTicket()">Cancel</button>
              <button type="submit" class="button button-primary" [disabled]="creating || !newTicket.customerId || !newTicket.subject.trim() || !newTicket.body.trim()">
                {{ creating ? 'Creating…' : 'Create Ticket' }}
              </button>
            </div>
          </form>
        </section>
      </div>
    </section>
  `
})
export class TicketsComponent implements OnInit {
  private readonly api = inject(ApiService);
  private readonly router = inject(Router);
  tickets: TicketSummary[] = [];
  customers: CustomerWithOrders[] = [];
  filters: Record<string, string> = { status: '', category: '', priority: '', escalated: '' };
  newTicketOpen = false;
  customerLoading = false;
  creating = false;
  createError = '';
  newTicket: TicketCreateRequest = this.emptyTicket();
  total = 0;
  pages = 0;
  page = 0;
  loading = false;
  error = '';

  get selectedCustomer(): CustomerWithOrders | undefined {
    return this.customers.find(customer => customer.customerId === this.newTicket.customerId);
  }

  ngOnInit(): void { this.load(0); }

  openNewTicket(): void {
    this.newTicketOpen = true;
    this.createError = '';
    this.customerLoading = true;
    this.api.customers().subscribe({
      next: (customers) => {
        this.customers = customers;
        this.customerLoading = false;
      },
      error: () => {
        this.customerLoading = false;
        this.createError = 'Customers could not be loaded. Please close and try again.';
      }
    });
  }

  closeNewTicket(): void {
    if (this.creating) return;
    this.newTicketOpen = false;
    this.newTicket = this.emptyTicket();
    this.createError = '';
  }

  customerChanged(): void {
    this.newTicket.orderId = null;
  }

  createTicket(): void {
    if (this.creating || !this.newTicket.customerId || !this.newTicket.subject.trim()
      || !this.newTicket.body.trim()) return;
    this.creating = true;
    this.createError = '';
    this.api.createTicket({
      ...this.newTicket,
      customerId: this.newTicket.customerId,
      orderId: this.newTicket.orderId || null,
      subject: this.newTicket.subject.trim(),
      body: this.newTicket.body.trim()
    }).subscribe({
      next: (ticket) => {
        this.newTicketOpen = false;
        this.creating = false;
        this.router.navigate(['/tickets', ticket.ticketId]);
        this.load(0);
      },
      error: () => {
        this.creating = false;
        this.createError = 'Ticket could not be created. Check the customer and order, then try again.';
      }
    });
  }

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

  private emptyTicket(): TicketCreateRequest {
    return { customerId: '', orderId: null, channel: 'email', subject: '', body: '' };
  }
}
