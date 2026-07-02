---
description: "Autenticación en el frontend Angular: login/registro, guardado del token JWT, interceptor que agrega Authorization, guard de rutas y persistencia de sesión. Obligatorio cuando el backend expone auth."
globs: "src/**/*.ts"
alwaysApply: true
---

# rules/05-auth-session.md — Autenticación y sesión (JWT)

Estas reglas son **no negociables** cuando el backend tiene auth (registro/login/JWT). El examen evalúa el manejo de
**sesión/token**, **guards** y la **persistencia mínima de la autenticación**. El front guarda el token, lo manda en
cada request protegida y bloquea las rutas privadas si no hay sesión.

> **El flujo de auth ya viene implementado en el scaffolding**: `AuthService` (login/registro/logout/token),
> `authInterceptor`, `authGuard`, pantallas de **login** y **registro**, y las rutas cableadas. Esta regla documenta
> **cómo está hecho y los estándares a respetar** al extenderlo (proteger rutas nuevas con `authGuard`, mostrar el
> `message` de error del backend, no loguear el token). Los ejemplos de abajo reflejan el código ya presente.

---

## 1. AuthService — login, registro, token y estado de sesión

```ts
@Injectable({ providedIn: 'root' })
export class AuthService {
  private http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/auth`;
  private readonly TOKEN_KEY = 'token';

  // estado reactivo de sesión con RxJS (NO signals — ver rules/02)
  private logueado$ = new BehaviorSubject<boolean>(this.hayToken());
  isLogueado$ = this.logueado$.asObservable();

  login(dto: LoginRequest): Observable<void> {
    return this.http.post<TokenResponse>(`${this.base}/login`, dto).pipe(
      tap(res => this.guardarToken(res.token)),
      map(() => void 0),
    );
  }

  registrar(dto: RegistroRequest): Observable<void> {
    return this.http.post<void>(`${this.base}/register`, dto);
  }

  logout() { localStorage.removeItem(this.TOKEN_KEY); this.logueado$.next(false); }

  getToken(): string | null { return localStorage.getItem(this.TOKEN_KEY); }
  private hayToken(): boolean { return !!this.getToken(); }
  private guardarToken(t: string) { localStorage.setItem(this.TOKEN_KEY, t); this.logueado$.next(true); }
}
```

- El token se persiste en `localStorage` (sobrevive al refresh → "persistencia mínima de la sesión" que el examen pide).
- El estado logueado/deslogueado se expone como Observable (`BehaviorSubject`), no signal.

---

## 2. Interceptor — agregar `Authorization: Bearer` a cada request

```ts
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const token = inject(AuthService).getToken();
  if (token) {
    req = req.clone({ setHeaders: { Authorization: `Bearer ${token}` } });
  }
  return next(req);
};
```

Registrarlo en `app.config.ts`:
```ts
provideHttpClient(withInterceptors([authInterceptor /*, caseInterceptor si aplica */]))
```

> Sin el interceptor, las requests a endpoints protegidos vuelven **401** aunque estés logueado. Es el olvido más común.

---

## 3. Manejo de 401 — sesión expirada

Un interceptor (o el `catchError` del service) detecta `401` y redirige al login:

```ts
export const errorInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService); const router = inject(Router);
  return next(req).pipe(catchError((err: HttpErrorResponse) => {
    if (err.status === 401) { auth.logout(); router.navigate(['/login']); }
    return throwError(() => err);
  }));
};
```

---

## 4. Guard — proteger rutas privadas

```ts
export const authGuard: CanActivateFn = () => {
  const auth = inject(AuthService); const router = inject(Router);
  if (auth.getToken()) return true;
  router.navigate(['/login']);
  return false;
};
```
```ts
// app.routes.ts
{ path: 'partidas', component: PartidasPageComponent, canActivate: [authGuard] },
{ path: 'login', component: LoginComponent },
{ path: 'registro', component: RegistroComponent },
```

- Rutas del juego → `canActivate: [authGuard]`. `login`/`registro` públicas.
- El guard usa `inject()` (funciona fuera de constructor). Generarlo con `ng g guard guards/auth`.

---

## Checklist auth/sesión

- [ ] `AuthService` con login/registro/logout; token en `localStorage` (persiste al refresh)
- [ ] Estado de sesión como Observable (`BehaviorSubject`), sin signals
- [ ] `authInterceptor` agrega `Authorization: Bearer` y está registrado en `app.config.ts`
- [ ] `401` redirige al login (interceptor de error o `catchError`)
- [ ] `authGuard` protege las rutas privadas; `login`/`registro` públicas
- [ ] El token NO se hardcodea ni se loguea en consola
