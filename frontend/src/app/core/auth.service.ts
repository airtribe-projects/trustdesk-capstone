import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { tap } from 'rxjs';
import { environment } from '../../environments/environment';
import { LoginRequest, LoginResponse } from './models';

const TOKEN_KEY = 'trustdesk_access_token';
const EMAIL_KEY = 'trustdesk_email';
const ROLE_KEY = 'trustdesk_role';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  login(credentials: LoginRequest) {
    return this.http.post<LoginResponse>(`${environment.apiBaseUrl}/auth/login`, credentials).pipe(
      tap((response) => {
        localStorage.setItem(TOKEN_KEY, response.accessToken);
        localStorage.setItem(EMAIL_KEY, response.email);
        localStorage.setItem(ROLE_KEY, response.role);
      })
    );
  }

  token(): string | null {
    return localStorage.getItem(TOKEN_KEY);
  }

  email(): string {
    return localStorage.getItem(EMAIL_KEY) ?? '';
  }

  role(): string {
    return localStorage.getItem(ROLE_KEY) ?? '';
  }

  isAuthenticated(): boolean {
    return this.token() !== null;
  }

  clear(): void {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(EMAIL_KEY);
    localStorage.removeItem(ROLE_KEY);
  }

  logout(): void {
    this.clear();
    void this.router.navigate(['/login']);
  }
}
