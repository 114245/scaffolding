---
description: "Servicios Angular con @Injectable, inyección con inject(), HttpClient y manejo de Observables (subscribe, async pipe)."
globs: "src/**/*.service.ts"
alwaysApply: true
---

# rules/01-services-http.md — Servicios, DI y HttpClient

Estas reglas son **no negociables**.

---

## Servicio base

- Anotado `@Injectable({ providedIn: 'root' })` → singleton tree-shakeable. Es la forma recomendada por la cátedra.
- Encapsula el acceso a la API. Los componentes nunca llaman `HttpClient` directo: pasan por el service.
- La URL base sale de `environment.ts`, nunca hardcodeada en el componente.

```ts
// environment.ts
export const environment = {
  production: false,
  apiUrl: 'http://localhost:8080/api/v1',
};
```

```ts
@Injectable({ providedIn: 'root' })
export class PrestamoService {
  private http = inject(HttpClient);              // inyección moderna v20
  private readonly base = `${environment.apiUrl}/prestamos`;

  getPrestamos(): Observable<Prestamo[]> {
    return this.http.get<Prestamo[]>(this.base);
  }

  registrar(dto: PrestamoRequest): Observable<Prestamo> {
    return this.http.post<Prestamo>(this.base, dto);
  }
}
```

---

## Inyección de dependencias — `inject()` por defecto

Usar la función `inject()` (Angular 14+, preferida en v20). Constructor injection es alternativa válida.

```ts
// Preferido — inject()
export class PrestamosComponent {
  private prestamoService = inject(PrestamoService);
  private route = inject(ActivatedRoute);
}

// Alternativa — constructor (igual de válido si el enunciado lo pide así)
export class PrestamosComponent {
  constructor(private prestamoService: PrestamoService) {}
}
```

Ventaja de `inject()`: se usa fuera del constructor (guards, interceptores, funciones). No mezclar ambos estilos en la misma clase sin razón.

> Error "No provider for X": el service no tiene `providedIn: 'root'` ni está en `providers[]`. Fix: agregar `providedIn: 'root'`.

---

## HttpClient — verbos y tipado

```ts
this.http.get<Prestamo[]>(url)                    // GET tipado
this.http.get<Prestamo[]>(url, { params })        // con query params (ver abajo)
this.http.post<Prestamo>(url, body)
this.http.put<Prestamo>(url, body)
this.http.delete<void>(`${url}/${id}`)
```

Query params (filtros opcionales, un criterio a la vez):
```ts
getPrestamos(filtro: FiltroPrestamos): Observable<Prestamo[]> {
  let params = new HttpParams();
  if (filtro.socioId) params = params.set('socio_id', filtro.socioId);
  else if (filtro.libroId) params = params.set('libro_id', filtro.libroId);
  return this.http.get<Prestamo[]>(this.base, { params });
}
```

> Nota snake_case: si el backend espera `socio_id` en la query, el `.set('socio_id', ...)` lo manda literal. El interceptor camel↔snake (si existe) actúa sobre el body JSON, no siempre sobre query params. Ver `04-api-integration.md`.

---

## Observables — consumo

Los Observables son **lazy**: no pasa nada hasta `subscribe()` (o el `async` pipe lo suscribe por vos).

**Opción A — `subscribe()` en el componente** (la que muestran los enunciados; **en este scaffolding zoneless hace
falta `cdr.markForCheck()` en cada rama** — ver el gotcha completo en `rules/02-components-comm.md`):
```ts
ngOnInit() {
  this.prestamoService.getPrestamos().subscribe({
    next: (prestamos) => { this.prestamos = prestamos; this.cdr.markForCheck(); },
    error: (err) => { this.error = 'No se pudieron cargar los préstamos'; this.cdr.markForCheck(); },
  });
}
```

**Opción B — `async` pipe en el template** (evita suscripciones manuales y fugas):
```ts
prestamos$ = this.prestamoService.getPrestamos();
```
```html
@for (p of prestamos$ | async; track p.id) {
  <tr>...</tr>
}
```

Reglas:
- Para mutaciones (POST/PUT) usar `subscribe()` con `next`/`error` para mostrar éxito/error.
- Para listados que solo se muestran, preferir `async` pipe (menos código, sin `unsubscribe`).
- Si suscribís manualmente algo de larga vida (no una request HTTP puntual), desuscribir en `ngOnDestroy` o usar `takeUntilDestroyed()`.
- Las requests de `HttpClient` completan solas tras una emisión → no hace falta desuscribir, pero el `async` pipe es igual la opción más limpia.

---

## Manejo de errores en el service

```ts
agendar(dto: PrestamoRequest): Observable<Prestamo> {
  return this.http.post<Prestamo>(this.base, dto).pipe(
    catchError((err: HttpErrorResponse) => {
      // el backend manda { status, message }
      return throwError(() => new Error(err.error?.message ?? 'Error inesperado'));
    })
  );
}
```

El componente muestra `err.message`. Ver `04-api-integration.md` para el mensaje del backend.

---

## Checklist servicios

- [ ] `@Injectable({ providedIn: 'root' })`
- [ ] URL desde `environment.apiUrl`, no hardcodeada
- [ ] `inject(HttpClient)` (o constructor), nunca `new HttpClient()`
- [ ] Métodos devuelven `Observable<T>` tipado
- [ ] Componentes consumen el service, no `HttpClient` directo
- [ ] Errores HTTP capturados y traducidos a mensaje legible
