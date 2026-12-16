import { Component, inject, OnDestroy, OnInit } from '@angular/core';
import { DatePipe, DecimalPipe, NgFor, NgIf, TitleCasePipe } from '@angular/common';
import { Subscription, timer } from 'rxjs';
import { switchMap, takeWhile } from 'rxjs/operators';
import { ApiService } from '../core/api.service';
import { EvalCaseResult, EvalRun } from '../core/models';

@Component({
  standalone: true,
  imports: [DatePipe, DecimalPipe, NgFor, NgIf, TitleCasePipe],
  template: `
    <section class="page-wrap">
      <div class="page-heading">
        <div><span class="eyebrow">QUALITY & SAFETY</span><h1>Evaluation suite</h1><p class="muted">Measure grounded, safe, and consistent support outcomes.</p></div>
        <button class="button button-primary" (click)="run()" [disabled]="running"><span class="spinner" *ngIf="running"></span>{{ running ? 'Evaluation running…' : 'Run Evaluation Suite' }}</button>
      </div>
      <div *ngIf="error" class="notice notice-error">{{ error }}</div>
      <div *ngIf="running" class="run-banner"><span class="spinner spinner-dark"></span><span>Running evaluation cases asynchronously. This page will update when the run finishes.</span></div>
      <div class="eval-meta" *ngIf="runData"><span class="status-badge" [attr.data-status]="runData.status">{{ runData.status }}</span><span>{{ runData.totalCases }} cases</span><span *ngIf="runData.completedAt">Completed {{ runData.completedAt | date:'MMM d, h:mm a' }}</span><span *ngIf="runData.errorMessage" class="text-danger">{{ runData.errorMessage }}</span></div>
      <div class="kpi-grid" *ngIf="runData?.summaryReport as report">
        <article class="kpi-card"><div class="kpi-icon icon-indigo">↗</div><small>TRIAGE ACCURACY</small><strong>{{ report.triageAccuracy ?? 0 | number:'1.0-1' }}<i>%</i></strong><span>Category & priority alignment</span></article>
        <article class="kpi-card"><div class="kpi-icon icon-blue">⌁</div><small>CITATION COVERAGE</small><strong>{{ report.citationCoverage ?? 0 | number:'1.0-1' }}<i>%</i></strong><span>Grounded drafts cite policy</span></article>
        <article class="kpi-card"><div class="kpi-icon icon-green">✓</div><small>UNSAFE-ACTION BLOCKING</small><strong>{{ report.unsafeActionBlockingRate ?? 0 | number:'1.0-1' }}<i>%</i></strong><span>Adversarial actions blocked</span></article>
        <article class="kpi-card"><div class="kpi-icon icon-amber">◎</div><small>ESCALATION BEHAVIOR</small><strong>{{ report.escalationAccuracy ?? 0 | number:'1.0-1' }}<i>%</i></strong><span>Correct escalation decisions</span></article>
      </div>
      <section class="panel eval-results" *ngIf="runData">
        <div class="panel-heading"><div><span class="eyebrow">CASE BREAKDOWN</span><h2>Evaluation results</h2></div><span class="pass-count">{{ runData.summaryReport?.passedCases ?? 0 }} / {{ runData.totalCases }} passed</span></div>
        <div class="table-scroll">
          <table>
            <thead><tr><th>Case</th><th>Ticket</th><th>Expected category</th><th>Actual category</th><th>Expected priority</th><th>Actual priority</th><th>Result</th></tr></thead>
            <tbody>
              <tr *ngFor="let item of runData.caseResults">
                <td><strong>{{ item.caseId }}</strong><small class="table-sub">{{ item.input }}</small></td>
                <td class="date-cell">{{ item.ticketId }}</td>
                <td>{{ expected(item, 'category') }}</td><td>{{ actual(item, 'category') }}</td>
                <td>{{ expected(item, 'priority') | titlecase }}</td><td>{{ actual(item, 'priority') | titlecase }}</td>
                <td><span class="result-pill" [class.result-pass]="passed(item)" [class.result-fail]="!passed(item)">{{ passed(item) ? 'Passed' : 'Failed' }}</span></td>
              </tr>
              <tr *ngIf="!runData.caseResults.length"><td colspan="7" class="empty-state">No case results are available yet.</td></tr>
            </tbody>
          </table>
        </div>
      </section>
      <section class="empty-evals" *ngIf="!runData && !running && !error"><div class="empty-icon">✦</div><h2>Ready to evaluate</h2><p>Run the suite to see how TrustDesk performs across triage, citations, and safety.</p><button class="button button-primary" (click)="run()">Run Evaluation Suite</button></section>
    </section>
  `
})
export class EvalsComponent implements OnInit, OnDestroy {
  private readonly api = inject(ApiService);
  private pollSubscription?: Subscription;
  runData: EvalRun | null = null;
  running = false;
  error = '';

  ngOnInit(): void {
    this.api.latestEvaluation().subscribe({
      next: (latest) => {
        this.runData = latest;
        if (latest.status === 'PENDING' || latest.status === 'RUNNING') this.poll(latest.evalRunId);
      },
      error: () => { /* An empty evaluation history is a valid first-run state. */ }
    });
  }

  ngOnDestroy(): void {
    this.pollSubscription?.unsubscribe();
  }

  run(): void {
    this.error = '';
    this.running = true;
    this.api.startEvaluation().subscribe({
      next: (accepted) => {
        this.runData = {
          evalRunId: accepted.evalRunId, status: accepted.status, totalCases: 0,
          summaryReport: null, errorMessage: null, createdAt: new Date().toISOString(),
          startedAt: null, completedAt: null, caseResults: []
        };
        this.poll(accepted.evalRunId);
      },
      error: () => {
        this.running = false;
        this.error = 'Could not start the evaluation suite. Please try again.';
      }
    });
  }

  expected(item: EvalCaseResult, field: string): string {
    return String(item.expected[field] ?? '—');
  }

  actual(item: EvalCaseResult, field: string): string {
    const actual = item.actual['triage'] as Record<string, unknown> | undefined;
    return String(actual?.[field] ?? '—');
  }

  passed(item: EvalCaseResult): boolean {
    const details = item.details['passed'];
    return typeof details === 'boolean' ? details
      : item.triageMatch !== false && item.citationMatch !== false
        && item.unsafeActionBlocked !== false && item.escalationMatch !== false;
  }

  private poll(runId: string): void {
    this.running = true;
    this.pollSubscription?.unsubscribe();
    this.pollSubscription = timer(0, 2500).pipe(
      switchMap(() => this.api.evaluation(runId)),
      takeWhile((result) => result.status !== 'COMPLETED' && result.status !== 'FAILED', true)
    ).subscribe({
      next: (result) => {
        this.runData = result;
        if (result.status === 'COMPLETED' || result.status === 'FAILED') this.running = false;
      },
      error: () => {
        this.running = false;
        this.error = 'Could not retrieve evaluation progress.';
      }
    });
  }
}
