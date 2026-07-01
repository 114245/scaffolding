---
description: "Arquitectura Angular v20: standalone components, app.config, bootstrapApplication, estructura de carpetas y rutas."
globs: "src/**/*.ts"
alwaysApply: true
---

# rules/00-angular-architecture.md — Arquitectura Angular v20

Estas reglas son **no negociables** para Angular v20. El agente las respeta en todo el código del front.

---

## Generación de artefactos — SIEMPRE con Angular CLI

Componentes, servicios, directivas, pipes, guards e interfaces se crean **con el Angular CLI**, nunca escribiendo
los archivos a mano. El CLI genera la estructura correcta, registra lo necesario y mantiene consistencia.

```bash
ng generate component components/grilla-prestamos  # abrev: ng g c
ng generate service services/prestamo              # abrev: ng g s
ng generate directive directives/resaltar          # abrev: ng g d
ng generate pipe pipes/estado-prestamo             # abrev: ng g p
ng generate guard guards/auth                       # abrev: ng g guard
ng generate interface models/prestamo               # interfaz TS
```

- El agente, si ejecuta comandos, corre el `ng generate` correspondiente **antes** de editar el archivo generado.
- Si el agente no puede ejecutar comandos, **lista los comandos `ng generate` exactos** que el usuario debe correr,
  y recién después escribe el contenido dentro de esos archivos.
- En v20 los componentes se generan `standalone` por defecto (no hace falta flag).
- Respetar la ruta/carpeta del enunciado si la especifica (`components/`, `pages/`, `services/`...).

> Regla: nada de crear un `.component.ts` desde cero a mano. Primero `ng g c`, después se completa.

---

## Base v20 — standalone por defecto, sin NgModule

- **Standalone components** en todo. NO usar `NgModule` (`@NgModule`, `declarations`, `imports` de módulo) salvo que el enunciado lo exija explícitamente.
- Cada componente declara sus propias dependencias en `imports: [...]` del `@Component`.
- Bootstrap con `bootstrapApplication(AppComponent, appConfig)` en `main.ts`, no `platformBrowserDynamic().bootstrapModule(...)`.
- Control flow nuevo: `@if`, `@for`, `@switch` (no `*ngIf`/`*ngFor`).

```ts
// main.ts
import { bootstrapApplication } from '@angular/platform-browser';
import { AppComponent } from './app/app.component';
import { appConfig } from './app/app.config';

bootstrapApplication(AppComponent, appConfig)
  .catch(err => console.error(err));
```

```ts
// app.config.ts — proveedores globales
import { ApplicationConfig } from '@angular/core';
import { provideRouter } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { routes } from './app.routes';

export const appConfig: ApplicationConfig = {
  providers: [
    provideRouter(routes),
    provideHttpClient(),            // habilita HttpClient (+ interceptors si hay)
  ],
};
```

> ⚠️ Si el front consume la API y NO está `provideHttpClient()` en `app.config.ts`, toda inyección de `HttpClient` falla. Es el olvido más común.

---

## Estructura de carpetas

Seguir la estructura que pida el enunciado si la da (algunos traen `modules/`, `pages/`, `routes/`). Si no, usar:

```
src/app/
├── components/        // componentes reutilizables (grilla, filtro, form)
├── pages/             // componentes ruteados (una por ruta)
├── services/          // @Injectable con providedIn: 'root'
├── models/            // interfaces TypeScript (Prestamo, Socio...)
├── app.component.ts   // raíz, normalmente solo <router-outlet>
├── app.config.ts      // proveedores globales
└── app.routes.ts      // array Routes
```

Modelos como **interfaces** (no clases) salvo que necesites lógica:
```ts
export interface Prestamo {
  id: number;
  socio: Socio;
  libro: Libro;
  fechaPrestamo: string;
  status?: string;
}
```

---

## Rutas

```ts
// app.routes.ts
import { Routes } from '@angular/router';

export const routes: Routes = [
  { path: '', redirectTo: 'prestamos', pathMatch: 'full' },
  { path: 'prestamos', component: PrestamosPageComponent },
  { path: 'alta-prestamo', component: AltaPrestamoPageComponent },
  // detalle con parámetro:
  { path: 'libros/:id', component: LibroDetailComponent },
  { path: '**', redirectTo: 'prestamos' },   // fallback
];
```

- Leer parámetros con `ActivatedRoute` + `inject()`:
  ```ts
  private route = inject(ActivatedRoute);
  id = this.route.snapshot.paramMap.get('id');
  ```
- `loadComponent: () => import('...').then(m => m.X)` para lazy loading si el enunciado lo pide (rara vez en examen).
- El `<router-outlet>` va en `app.component.html`.

> ⚠️ Respetar las rutas EXACTAS del enunciado. Son evaluadas.

---

## App component raíz

```ts
@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet],
  template: `<router-outlet></router-outlet>`,
})
export class AppComponent {}
```

---

## Checklist arquitectura

- [ ] Artefactos (componentes/servicios/directivas/pipes) generados con `ng generate`, no a mano
- [ ] Todos los componentes son `standalone: true`, sin `NgModule`
- [ ] `bootstrapApplication` en `main.ts`
- [ ] `provideRouter` y `provideHttpClient` en `app.config.ts`
- [ ] Control flow `@if`/`@for`/`@switch`, no `*ngIf`/`*ngFor`
- [ ] Rutas idénticas a las del enunciado, con fallback `**`
- [ ] Cada componente importa lo que usa en su `imports: [...]`
