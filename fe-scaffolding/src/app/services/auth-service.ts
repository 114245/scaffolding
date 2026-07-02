import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { BehaviorSubject, map, Observable, tap } from 'rxjs';
import { environment } from '../../environments/environment';
import { LoginRequest, RegistroRequest, TokenResponse, UsuarioResponse } from '../models/auth';

/**
 * Autenticación contra el backend (JWT). Guarda el token en localStorage (persiste al refresh),
 * lo agrega el authInterceptor en cada request, y expone el estado de sesión como Observable.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/api/v1/auth`;
  private readonly tokenKey = 'token';

  private loggedIn$ = new BehaviorSubject<boolean>(this.hasToken());
  isLoggedIn$ = this.loggedIn$.asObservable();

  login(dto: LoginRequest): Observable<void> {
    return this.http.post<TokenResponse>(`${this.base}/login`, dto).pipe(
      tap((res) => this.storeToken(res.token)),
      map(() => void 0),
    );
  }

  register(dto: RegistroRequest): Observable<UsuarioResponse> {
    return this.http.post<UsuarioResponse>(`${this.base}/register`, dto);
  }

  logout(): void {
    localStorage.removeItem(this.tokenKey);
    this.loggedIn$.next(false);
  }

  getToken(): string | null {
    return localStorage.getItem(this.tokenKey);
  }

  isAuthenticated(): boolean {
    return this.hasToken();
  }

  private hasToken(): boolean {
    return !!this.getToken();
  }

  private storeToken(token: string): void {
    localStorage.setItem(this.tokenKey, token);
    this.loggedIn$.next(true);
  }
}
