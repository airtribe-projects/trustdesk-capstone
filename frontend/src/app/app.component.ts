import { Component, inject } from '@angular/core';
import { NgIf } from '@angular/common';
import { NavigationEnd, Router, RouterLink, RouterOutlet } from '@angular/router';
import { filter } from 'rxjs';
import { AuthService } from './core/auth.service';

@Component({
  selector: 'td-root',
  standalone: true,
  imports: [NgIf, RouterLink, RouterOutlet],
  template: `
    <div class="app-frame">
      <header class="topbar" *ngIf="showShell">
        <a class="brand" routerLink="/tickets" aria-label="TrustDesk home">
          <span class="brand-mark">T</span>
          <span>trustdesk<span class="brand-period">.</span></span>
        </a>
        <nav class="main-nav">
          <a routerLink="/tickets" routerLinkActive="active">Inbox</a>
          <a routerLink="/evals" routerLinkActive="active">Evaluations</a>
        </nav>
        <div class="profile-area">
          <span class="avatar">{{ initials }}</span>
          <span class="profile-copy"><strong>{{ auth.email() }}</strong><small>{{ auth.role() }}</small></span>
          <button class="button button-quiet button-small" (click)="auth.logout()">Sign out</button>
        </div>
      </header>
      <main [class.auth-main]="!showShell"><router-outlet /></main>
    </div>
  `
})
export class AppComponent {
  readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  showShell = this.auth.isAuthenticated() && !this.router.url.startsWith('/login');

  constructor() {
    this.router.events.pipe(filter((event) => event instanceof NavigationEnd))
      .subscribe((event) => {
        const url = (event as NavigationEnd).urlAfterRedirects;
        this.showShell = this.auth.isAuthenticated() && !url.startsWith('/login');
      });
  }

  get initials(): string {
    return this.auth.email().slice(0, 1).toUpperCase() || 'A';
  }
}
