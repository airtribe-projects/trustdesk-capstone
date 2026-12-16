import { Component, inject } from '@angular/core';
import { NgIf } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { AuthService } from '../core/auth.service';

@Component({
  standalone: true,
  imports: [NgIf, FormsModule],
  template: `
    <section class="login-layout">
      <div class="login-brand-panel">
        <a class="brand brand-light" href="/login"><span class="brand-mark">T</span><span>trustdesk<span class="brand-period">.</span></span></a>
        <div class="login-message">
          <span class="eyebrow eyebrow-light">SUPPORT OPERATIONS</span>
          <h1>Better support starts with a clearer picture.</h1>
          <p>Bring every conversation, policy, and next step into one thoughtful workspace.</p>
        </div>
        <div class="login-decoration"><span></span><span></span><span></span></div>
        <small class="panel-footnote">A calm, confident way to care for customers.</small>
      </div>
      <div class="login-form-panel">
        <form class="login-card" (ngSubmit)="submit()">
          <span class="eyebrow">WELCOME BACK</span>
          <h2>Sign in to TrustDesk</h2>
          <p class="muted">Use your agent or supervisor account to continue.</p>
          <div class="demo-buttons">
            <button type="button" class="button button-outline" (click)="fill('agent')">Fill demo agent</button>
            <button type="button" class="button button-outline" (click)="fill('supervisor')">Fill supervisor</button>
          </div>
          <label>Email address
            <input name="email" type="email" [(ngModel)]="email" autocomplete="username" required>
          </label>
          <label>Password
            <input name="password" type="password" [(ngModel)]="password" autocomplete="current-password" required>
          </label>
          <p class="notice notice-error" *ngIf="error">{{ error }}</p>
          <p class="notice notice-info" *ngIf="expired">Your session expired. Please sign in again.</p>
          <button class="button button-primary button-wide" [disabled]="loading">
            <span class="spinner" *ngIf="loading"></span>{{ loading ? 'Signing in…' : 'Sign in' }}
          </button>
          <p class="login-foot">Demo credentials are available through the quick-fill buttons above.</p>
        </form>
      </div>
    </section>
  `
})
export class LoginComponent {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  email = '';
  password = '';
  error = '';
  loading = false;
  expired = this.route.snapshot.queryParamMap.has('expired');

  fill(role: 'agent' | 'supervisor'): void {
    if (role === 'agent') {
      this.email = 'agent@trustdesk.ai';
      this.password = 'agent123';
    } else {
      this.email = 'supervisor@trustdesk.ai';
      this.password = 'admin123';
    }
    this.error = '';
  }

  submit(): void {
    this.loading = true;
    this.error = '';
    this.auth.login({ email: this.email, password: this.password }).subscribe({
      next: () => {
        this.loading = false;
        void this.router.navigate(['/tickets']);
      },
      error: () => {
        this.loading = false;
        this.error = 'We could not sign you in. Check your credentials and try again.';
      }
    });
  }
}
