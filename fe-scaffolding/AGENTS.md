# AGENTS.md — Frontend (Angular v20)

Punto de entrada para cualquier agente de IA (Claude, Gemini, GPT, Cursor, Copilot…) que trabaje en este repo.
Define las **reglas obligatorias** y las **skills** para resolver el frontend de exámenes en
**Angular v20 + Tailwind CSS** que consume la API REST del backend Spring Boot.

> Las reglas de `.agent/rules/` son **no negociables**: el agente las respeta en todo el código y corrige su propio
> output antes de entregar. Las skills de `.agent/skills/` describen el flujo a seguir según la tarea.

---

## Principio que gobierna todo

**El enunciado manda siempre.** Este harness tiene defaults (Reactive Forms, `inject()`), pero si el enunciado concreto
pide otra cosa (p. ej. template-driven), se hace lo que pide el enunciado — eso es lo que se evalúa. Ante un dato que, si
se inventa mal, cuesta puntos (qué cruza por `@Input`/`@Output`, tipo de form, rutas), **el agente pregunta antes de inventar**.

---

## Orden de trabajo en un examen

1. **Requisitos** (rutas, árbol de componentes, comunicación, tipo de form) → `.agent/skills/angular-exam-workflow.md` (Paso 0).
2. **Scaffolding y código**: models → environment → app.config → rutas → servicios → componentes → forms.
3. **Comunicación entre componentes** (el bloque de más puntos) → `.agent/skills/component-communication.md`.
4. Verificación: `ng build` limpio y flujo probado en el navegador con el backend corriendo.

---

## Reglas (siempre activas)

| Archivo                                   | Cubre                                                                                                                                                                                                              |
| ----------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `.agent/rules/00-angular-architecture.md` | **Artefactos generados con Angular CLI (`ng generate`), nunca a mano**; standalone (sin NgModule); `bootstrapApplication`; `provideRouter`/`provideHttpClient`; control flow `@if`/`@for`/`@switch`; rutas exactas |
| `.agent/rules/01-services-http.md`        | `@Injectable({providedIn:'root'})`; `inject()` por defecto; `HttpClient` tipado; Observables (`subscribe()` / `async` pipe); URL desde `environment`                                                               |
| `.agent/rules/02-components-comm.md`      | `@Input`/`@Output` con decorador clásico; **estado con Observables/RxJS, NO signals**; control flow nuevo; lifecycle (`ngOnInit`, `ngOnChanges`)                                                                   |
| `.agent/rules/03-forms.md`                | **Reactive Forms por defecto, Template-driven cuando el enunciado lo pide**; combos dinámicos; prellenado por `@Input`; validación visible                                                                         |
| `.agent/rules/04-api-integration.md`      | snake↔camel (interceptor o nombres alineados); manejo de errores HTTP (mostrar `message` del backend); CORS (se resuelve en el backend)                                                                            |

## Skills (según la tarea)

| Archivo                                    | Cuándo                                                                                                                  |
| ------------------------------------------ | ----------------------------------------------------------------------------------------------------------------------- |
| `.agent/skills/angular-exam-workflow.md`   | Flujo paso a paso del frontend (Paso 0 = rutas, árbol de componentes, comunicación, tipo de form)                       |
| `.agent/skills/component-communication.md` | Patrones de comunicación con `@Input`/`@Output`: filtro→grilla y lista→form→redirección; cuándo NO usar servicio global |

---

## Stack y convenciones

- Angular v20 (standalone, control flow nuevo), Tailwind CSS para todo el estilado.
- **Sin signals**: estado reactivo con Observables + RxJS (`subscribe()` / `async` pipe).
- Todos los artefactos vía `ng generate`. Si el agente no ejecuta comandos, lista los `ng g` exactos y luego completa los archivos.
- `inject()` por defecto para DI; constructor como alternativa válida.
- Datos puntuales entre componentes por `@Input`/`@Output`, nunca servicio global cuando el enunciado lo prohíbe.
- URL del backend desde `environment.ts` (ej. `http://localhost:8080/api/v1`).

---

## Cómo cargar este harness según el agente

- **Claude Code / agentes que leen `AGENTS.md`**: este archivo se lee automáticamente; las rules/skills se referencian desde acá.
- **Gemini / GPT (chat web)**: pegar el contenido de las `rules/` relevantes al inicio, o subir los `.md` como contexto; sumar la skill puntual de la tarea.

---

## Checklist mínimo antes de entregar

- [ ] Artefactos generados con `ng generate`; standalone; control flow nuevo
- [ ] Estado con Observables/RxJS (sin signals); `inject()`; URL desde `environment`
- [ ] Tipo de form = el que pide el enunciado; comunicación por `@Input`/`@Output`
- [ ] Error manejado en cada mutación; `ng build` limpio; flujo probado con el backend
