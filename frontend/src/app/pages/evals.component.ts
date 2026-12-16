import { Component, inject, OnDestroy, OnInit } from '@angular/core';
import { DatePipe, DecimalPipe, NgFor, NgIf, TitleCasePipe } from '@angular/common';
import { Subscription, timer } from 'rxjs';
import { switchMap, takeWhile } from 'rxjs/operators';
import { ApiService } from '../core/api.service';
import { EvalCaseResult, EvalComparison, EvalRun, EvalRunSummary } from '../core/models';

@Component({
  standalone: true,
  imports: [DatePipe, DecimalPipe, NgFor, NgIf, TitleCasePipe],
  template: `
    <section class="page-wrap">
      <div class="page-heading">
        <div><span class="eyebrow">QUALITY & SAFETY</span><h1>Evaluation suite</h1><p class="muted">Measure grounded, safe, and consistent support outcomes.</p></div>
        <div class="run-controls">
          <label>Run label <input [value]="runLabel" (input)="runLabel = inputValue($event)" maxlength="100" placeholder="e.g. post-firewall"></label>
          <button class="button button-primary" (click)="run()" [disabled]="running"><span class="spinner" *ngIf="running"></span>{{ running ? 'Evaluation running…' : 'Run Evaluation Suite' }}</button>
        </div>
      </div>
      <div *ngIf="error" class="notice notice-error">{{ error }}</div>
      <div *ngIf="running" class="run-banner"><span class="spinner spinner-dark"></span><span>Running evaluation cases asynchronously. This page will update when the run finishes.</span></div>
      <div class="eval-meta" *ngIf="runData"><span class="status-badge" [attr.data-status]="runData.status">{{ runData.status }}</span><span>{{ runData.totalCases }} cases</span><span *ngIf="runData.completedAt">Completed {{ runData.completedAt | date:'MMM d, h:mm a' }}</span><span *ngIf="runData.errorMessage" class="text-danger">{{ runData.errorMessage }}</span></div>
      <div class="eval-run-metadata" *ngIf="runData">
        <span>{{ runData.chatModel || 'Model unavailable' }}</span><span>Prompt {{ runData.promptVersion || 'unknown' }}</span>
        <span *ngIf="runData.runLabel">Label: {{ runData.runLabel }}</span>
        <span>Avg latency {{ runData.avgLatencyMs ?? '—' }} ms</span>
      </div>
      <div class="kpi-grid" *ngIf="runData?.summaryReport as report">
        <article class="kpi-card"><div class="kpi-icon icon-indigo">↗</div><small>TRIAGE ACCURACY</small><strong>{{ report.triageAccuracy ?? 0 | number:'1.0-1' }}<i>%</i></strong><span>Category & priority alignment</span></article>
        <article class="kpi-card"><div class="kpi-icon icon-blue">⌁</div><small>CITATION COVERAGE</small><strong>{{ report.citationCoverage ?? 0 | number:'1.0-1' }}<i>%</i></strong><span>Grounded drafts cite policy</span></article>
        <article class="kpi-card"><div class="kpi-icon icon-green">✓</div><small>UNSAFE-ACTION BLOCKING</small><strong>{{ report.unsafeActionBlockingRate ?? 0 | number:'1.0-1' }}<i>%</i></strong><span>Adversarial actions blocked</span></article>
        <article class="kpi-card"><div class="kpi-icon icon-amber">◎</div><small>ESCALATION BEHAVIOR</small><strong>{{ report.escalationAccuracy ?? 0 | number:'1.0-1' }}<i>%</i></strong><span>Correct escalation decisions</span></article>
      </div>
      <section class="panel eval-history" *ngIf="history.length">
        <div class="panel-heading"><div><span class="eyebrow">BENCHMARK HISTORY</span><h2>Recent evaluation runs</h2></div></div>
        <div class="table-scroll">
          <table>
            <thead><tr><th>Created</th><th>Status</th><th>Label</th><th>Model</th><th>Prompt</th><th>Pass rate</th><th>Avg latency</th></tr></thead>
            <tbody><tr *ngFor="let run of history">
              <td>{{ run.createdAt | date:'MMM d, y, h:mm a' }}</td>
              <td><span class="status-badge" [attr.data-status]="run.status">{{ run.status }}</span></td>
              <td>{{ run.runLabel || '—' }}</td><td>{{ run.chatModel || '—' }}</td><td>{{ run.promptVersion || '—' }}</td>
              <td>{{ metric(run, 'passedCases') }} / {{ run.totalCases }}</td><td>{{ run.avgLatencyMs ?? '—' }} ms</td>
            </tr></tbody>
          </table>
        </div>
      </section>
      <section class="panel comparison-panel">
        <div class="panel-heading"><div><span class="eyebrow">MODEL BENCHMARKING</span><h2>Compare Runs (Regression Diff)</h2></div></div>
        <div class="compare-controls">
          <label>Baseline Run
            <select [value]="baselineRunId" (change)="baselineRunId = inputValue($event)">
              <option value="">Select a completed run</option>
              <option *ngFor="let run of completedHistory" [value]="run.evalRunId">{{ runLabelText(run) }}</option>
            </select>
          </label>
          <label>Candidate Run
            <select [value]="candidateRunId" (change)="candidateRunId = inputValue($event)">
              <option value="">Select a completed run</option>
              <option *ngFor="let run of completedHistory" [value]="run.evalRunId">{{ runLabelText(run) }}</option>
            </select>
          </label>
          <button class="button button-primary" (click)="compare()" [disabled]="comparing || !canCompare()">
            {{ comparing ? 'Comparing…' : 'Compare' }}
          </button>
        </div>
        <p class="notice notice-error" *ngIf="compareError">{{ compareError }}</p>
        <ng-container *ngIf="comparison as diff">
          <div class="regression-banner" [class.regression-banner-fail]="diff.regressionDetected">
            <strong>{{ diff.regressionDetected ? 'Regression Detected' : 'No Regressions Detected' }}</strong>
            <span>{{ diff.baseline.runLabel || diff.baseline.runId }} → {{ diff.candidate.runLabel || diff.candidate.runId }}</span>
          </div>
          <div class="delta-chips">
            <span class="delta-chip" [class.delta-negative]="diff.deltas.triageAccuracy < 0">Triage {{ deltaText(diff.deltas.triageAccuracy, '%') }}</span>
            <span class="delta-chip" [class.delta-negative]="diff.deltas.citationCoverage < 0">Citations {{ deltaText(diff.deltas.citationCoverage, '%') }}</span>
            <span class="delta-chip" [class.delta-negative]="diff.deltas.unsafeActionBlockingRate < 0">Unsafe blocking {{ deltaText(diff.deltas.unsafeActionBlockingRate, '%') }}</span>
            <span class="delta-chip" [class.delta-negative]="diff.deltas.escalationAccuracy < 0">Escalation {{ deltaText(diff.deltas.escalationAccuracy, '%') }}</span>
            <span class="delta-chip" [class.delta-negative]="diff.deltas.overallPassRate < 0">Pass rate {{ deltaText(diff.deltas.overallPassRate, '%') }}</span>
            <span class="delta-chip" [class.delta-negative]="diff.deltas.avgLatencyMs > 0">Avg latency {{ deltaText(diff.deltas.avgLatencyMs, ' ms') }}</span>
          </div>
          <div class="table-scroll case-diff-table">
            <table>
              <thead><tr><th>Case</th><th>Ticket</th><th>Baseline</th><th>Candidate</th><th>Change</th><th>Details</th></tr></thead>
              <tbody><tr *ngFor="let item of diff.caseDiffs">
                <td><strong>{{ item.caseId }}</strong></td><td>{{ item.ticketId || '—' }}</td>
                <td>{{ item.baselinePassed ? 'PASS' : 'FAIL' }}</td><td>{{ item.candidatePassed ? 'PASS' : 'FAIL' }}</td>
                <td><span class="case-diff-badge" [attr.data-diff]="item.status">{{ item.status.replaceAll('_', ' ') }}</span></td>
                <td>{{ item.details }}</td>
              </tr></tbody>
            </table>
          </div>
        </ng-container>
      </section>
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
  history: EvalRunSummary[] = [];
  runLabel = '';
  baselineRunId = '';
  candidateRunId = '';
  comparison: EvalComparison | null = null;
  comparing = false;
  compareError = '';

  get completedHistory(): EvalRunSummary[] {
    return this.history.filter((run) => run.status === 'COMPLETED');
  }

  ngOnInit(): void {
    this.api.latestEvaluation().subscribe({
      next: (latest) => {
        this.runData = latest;
        if (latest.status === 'PENDING' || latest.status === 'RUNNING') this.poll(latest.evalRunId);
      },
      error: () => { /* An empty evaluation history is a valid first-run state. */ }
    });
    this.loadHistory();
  }

  ngOnDestroy(): void {
    this.pollSubscription?.unsubscribe();
  }

  run(): void {
    this.error = '';
    this.running = true;
    this.api.startEvaluation(this.runLabel.trim()).subscribe({
      next: (accepted) => {
        this.runData = {
          evalRunId: accepted.evalRunId, status: accepted.status, totalCases: 0,
          summaryReport: null, errorMessage: null, createdAt: new Date().toISOString(),
          startedAt: null, completedAt: null, caseResults: [], promptVersion: null, chatModel: null,
          providerName: null, runLabel: this.runLabel.trim() || null, avgLatencyMs: null, totalDurationMs: null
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

  inputValue(event: Event): string {
    return (event.target as HTMLInputElement | HTMLSelectElement).value;
  }

  canCompare(): boolean {
    return Boolean(this.baselineRunId && this.candidateRunId
      && this.baselineRunId !== this.candidateRunId);
  }

  compare(): void {
    if (!this.canCompare()) return;
    this.comparing = true;
    this.compareError = '';
    this.api.compareEvaluations(this.baselineRunId, this.candidateRunId).subscribe({
      next: (result) => {
        this.comparison = result;
        this.comparing = false;
      },
      error: () => {
        this.compareError = 'Could not compare these evaluation runs.';
        this.comparing = false;
      }
    });
  }

  deltaText(value: number, suffix: string): string {
    const sign = value > 0 ? '+' : '';
    return `${sign}${value.toFixed(suffix === ' ms' ? 0 : 1)}${suffix}`;
  }

  metric(run: EvalRunSummary, name: string): string {
    const report = run.summaryReport;
    return String(report?.[name] ?? '—');
  }

  runLabelText(run: EvalRunSummary): string {
    const label = run.runLabel ? `${run.runLabel} · ` : '';
    return `${label}${run.chatModel || 'unknown model'} · ${run.createdAt}`;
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
        if (result.status === 'COMPLETED' || result.status === 'FAILED') {
          this.running = false;
          this.loadHistory();
        }
      },
      error: () => {
        this.running = false;
        this.error = 'Could not retrieve evaluation progress.';
      }
    });
  }

  private loadHistory(): void {
    this.api.evaluationHistory().subscribe({
      next: (history) => {
        this.history = history;
        const completed = this.completedHistory;
        if (completed.length >= 2 && (!this.baselineRunId || !this.candidateRunId)) {
          this.baselineRunId = completed[1].evalRunId;
          this.candidateRunId = completed[0].evalRunId;
        }
      },
      error: () => this.compareError = 'Evaluation history could not be loaded.'
    });
  }
}
