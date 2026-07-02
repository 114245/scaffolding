# AGENTS.md — Frontend (Angular v21)

Punto de entrada para cualquier agente de IA (Claude, Gemini, GPT, Cursor, Copilot…) que trabaje en este repo.
Define las **reglas obligatorias** y las **skills** para resolver el frontend del **recuperatorio integrador de
Programación III** en **Angular v21 + Tailwind CSS**, que consume la API REST del backend Spring Boot (**juego con
autenticación**).

> El recuperatorio es un **JUEGO con login**: el front deja registrarse/loguearse, crear/listar partidas y **jugar**
> (ver tablero y estado, tirar/mover) contra datos reales del backend. No es un CRUD.

> Las reglas de `.agent/rules/` son **no negociables**: el agente las respeta en todo el código y corrige su propio
> output antes de entregar. Las skills de `.agent/skills/` describen el flujo a seguir según la tarea.

---

## Principio que gobierna todo

**El enunciado manda siempre.** Este harness tiene defaults (Reactive Forms, `inject()`, Observables/RxJS sin signals),
pero si el enunciado pide otra cosa (p. ej. template-driven), se hace lo que pide — eso es lo que se evalúa. Ante un
dato que, si se inventa mal, cuesta puntos (qué cruza por `@Input`/`@Output`, tipo de form, rutas, forma del estado del
juego que devuelve la API), **el agente pregunta antes de inventar**.

---

## Orden de trabajo en un examen

1. **El usuario transcribe los requisitos** (rutas, árbol de componentes, comunicación, tipo de form, pantallas del
   juego); el agente los **traduce a un plan**, pregunta lo ambiguo y confirma → `.agent/skills/angular-exam-workflow.md` (Paso 0).
2. **UI del juego** (crear/listar/jugar partida, tablero, estado, acciones) → `.agent/skills/game-ui.md`.
3. **Comunicación entre componentes** (`@Input`/`@Output`) → `.agent/skills/component-communication.md`.
4. Verificación: `npm run build` limpio y **flujo jugable end-to-end** probado en el navegador con el backend corriendo.

> **Auth JWT ya implementada en el scaffolding** (no hay que rehacerla): `services/auth-service.ts`,
> `interceptors/auth-interceptor.ts` (agrega el token y maneja 401), `guards/auth-guard.ts`, y las pantallas
> `pages/login` y `pages/register`, con las rutas cableadas en `app.routes.ts` y el interceptor registrado en
> `app.config.ts`. Para el examen: proteger las rutas nuevas del juego con `authGuard`. Ver `.agent/rules/05-auth-session.md`.

> ⚠️ **Este scaffolding es Angular ZONELESS (sin `zone.js`)**: mutar el estado de un componente dentro de un
> `subscribe()` no re-renderiza solo. Bug real ya vivido en un examen ("se queda cargando para siempre" al iniciar
> partida) — la solución es `inject(ChangeDetectorRef)` + `markForCheck()` en cada rama del `subscribe` que toque
> estado visible, o preferir el `async` pipe cuando no hace falta lógica extra. Detalle completo y ejemplos en
> `.agent/rules/02-components-comm.md`. Ya está aplicado en `pages/login`, `pages/register` y en `skills/game-ui.md`.

---

## Reglas (siempre activas)

| Archivo | Cubre |
| --- | --- |
| `.agent/rules/00-angular-architecture.md` | Artefactos con Angular CLI (`ng generate`); standalone (sin NgModule); `bootstrapApplication`; `provideRouter`/`provideHttpClient`; control flow `@if`/`@for`/`@switch`; rutas exactas |
| `.agent/rules/01-services-http.md` | `@Injectable({providedIn:'root'})`; `inject()`; `HttpClient` tipado; Observables (`subscribe`/`async`); URL desde `environment` |
| `.agent/rules/02-components-comm.md` | `@Input`/`@Output` con decorador clásico; **estado con Observables/RxJS, NO signals**; control flow nuevo; lifecycle |
| `.agent/rules/03-forms.md` | Reactive Forms por defecto, Template-driven cuando el enunciado lo pide; combos dinámicos; validación visible |
| `.agent/rules/04-api-integration.md` | snake↔camel; **token JWT vía interceptor**; manejo de errores HTTP (mostrar `message`); 401/403; CORS (se resuelve en el backend) |
| `.agent/rules/05-auth-session.md` | **Estándares de sesión** (la auth ya viene implementada): `AuthService`, token en `localStorage`, interceptor `Authorization`, `authGuard`, 401→login |
| `.agent/rules/06-semantic-html.md` | HTML semántico y accesibilidad: sin div-itis, un `<h1>`, labels, `alt`, ARIA solo si hace falta, `:focus-visible` |

## Skills (según la tarea)

| Archivo | Cuándo |
| --- | --- |
| `.agent/skills/angular-exam-workflow.md` | Flujo paso a paso del frontend (Paso 0 = entender requisitos, preguntar, plan; auth ya implementada) |
| `.agent/skills/game-ui.md` | **UI del juego**: crear/listar partida, renderizar tablero y estado, ejecutar acciones y reflejar el nuevo estado |
| `.agent/skills/component-communication.md` | Patrones `@Input`/`@Output`: filtro→grilla y lista→form→redirección; cuándo NO usar servicio global |

---

## Stack y convenciones

- Angular v21 (standalone, control flow nuevo, **zoneless — sin `zone.js`**), Tailwind CSS para todo el estilado.
- **Sin signals**: estado reactivo con Observables + RxJS (`subscribe()` / `async` pipe). En zoneless, todo `subscribe()`
  que mute estado visible necesita `cdr.markForCheck()` (ver `rules/02-components-comm.md`) — o preferir `async` pipe.
- Todos los artefactos vía `ng generate` (componentes, servicios, guards, interceptores).
- `inject()` por defecto para DI; constructor como alternativa válida.
- **Auth con JWT**: token en `localStorage`, interceptor que agrega `Authorization`, guard en rutas privadas.
- El front **no reimplementa las reglas del juego**: muestra el estado que devuelve la API y dispara acciones.
- URL del backend desde `environment.ts` (ej. `http://localhost:8080/api/v1`).

---

## Cómo cargar este harness según el agente

- **Claude Code / agentes que leen `AGENTS.md`**: este archivo se lee automáticamente; las rules/skills se referencian desde acá.
- **Gemini / GPT (chat web)**: pegar el contenido de las `rules/` relevantes al inicio, o subir los `.md` como contexto; sumar la skill puntual de la tarea.

---

## Checklist mínimo antes de entregar

- [ ] Artefactos generados con `ng generate`; standalone; control flow nuevo; rutas exactas
- [ ] Estado con Observables/RxJS (sin signals); `inject()`; URL desde `environment`
- [ ] Auth: login/registro, token persistido, interceptor registrado, guard en rutas privadas, 401→login
- [ ] Juego: crear/listar/jugar partida; tablero y estado desde la API; acciones reflejan el nuevo estado; estados del sistema visibles
- [ ] Tipo de form = el que pide el enunciado; comunicación por `@Input`/`@Output`
- [ ] Error manejado en cada mutación; `ng build` limpio; **flujo jugable probado con el backend**
- [ ] Todo `subscribe()` que mute estado visible llama `cdr.markForCheck()` (zoneless) o usa `async` pipe
- [ ] HTML semántico: sin div-itis, un `<h1>`, `<label>` en inputs, `alt` en imágenes (`rules/06-semantic-html.md`)
- [ ] Sin interceptor de conversión snake/camel salvo pedido explícito; nombres alineados contra el JSON real
