---
name: angular-exam-workflow
description: "Flujo paso a paso para resolver el frontend de un examen en Angular v20: leer requisitos, modelar, scaffolding, servicios, componentes, forms e integración. Usar ante cualquier enunciado de frontend Angular que consuma una API REST."
---

# skills/angular-exam-workflow.md — Flujo de resolución frontend Angular v20

Workflow que el agente ejecuta ante el frontend de un examen. Aplica las reglas de `angular/rules/00..05`.
Asume que el backend ya existe (o se hace en paralelo) y expone los endpoints del enunciado.

> **¿Es un juego con login?** El recuperatorio consume un backend de **juego con autenticación**. La **auth ya viene
> implementada en el scaffolding** (login/registro/guard/interceptor — ver `rules/05-auth-session.md`): partís de una
> app que ya loguea. Este workflow se enfoca en la **UI del juego** (`game-ui.md`), reusando el guard para proteger
> las rutas nuevas.

---

## Paso 0 — Entender los requisitos y armar el plan

**El usuario transcribe los requisitos** del enunciado y se los pasa al agente. El agente los **traduce a un plan**,
pregunta lo ambiguo (ver nota al final del paso) y confirma con el usuario antes de codificar. Reconstruir:

- **Rutas** exactas y qué componente/página va en cada una (las privadas van con `authGuard`, ya disponible).
- **Componentes** pedidos y su jerarquía (quién es padre, quién hijo).
- **Comunicación** requerida: qué dato pasa por `@Input`, qué evento por `@Output`. Los enunciados lo dicen explícito y lo evalúan fuerte.
- **Tipo de form**: ¿template-driven (lo piden casi siempre) o reactive? Ver `rules/03`.
- **Endpoints** que consume y su forma JSON (para tipar modelos). El token lo agrega el `authInterceptor` (ya presente).
- **Juego** (si aplica): pantallas de crear/listar partida y de jugar (tablero, estado, acción). Ver `game-ui.md`.
- **Tabla de puntos** para priorizar. Comunicación `@Input`/`@Output`, forms, y el flujo jugable end-to-end concentran puntaje.

> Preguntar antes de inventar: si no está claro qué dato cruza por `@Input`/`@Output`, o si el form es TD vs reactive, preguntar — es lo que más se penaliza si se hace mal.

---

## Paso 1 — Plan de componentes

Dibujar el árbol antes de codificar. Ejemplo (alta de préstamo desde un listado):
```
PrestamosPage (padre)
├── [filtro] + lista de libros DISPONIBLES        ← estado: prestamoSeleccionado
└── AltaPrestamoComponent (hijo)
      @Input()  prestamoSeleccionado
      @Output() guardado  → padre redirige a /prestamos
```
Declarar por cada componente: inputs, outputs, qué servicios inyecta, qué muestra.

---

## Paso 2 — Scaffolding v20

> Todo artefacto se genera con **Angular CLI** (`ng generate ...`), nunca a mano. Si el agente no ejecuta comandos,
> lista los `ng g` exactos a correr y después completa los archivos. Ver `rules/00`.

Orden:
1. **models/** — interfaces TypeScript desde el JSON del enunciado (`ng g interface models/prestamo`).
2. **environment.ts** — `apiUrl`.
3. **app.config.ts** — `provideRouter`, `provideHttpClient` (+ interceptor si aplica).
4. **app.routes.ts** — rutas exactas + fallback.
5. **app.component** — solo `<router-outlet>`.

Ver `rules/00`.

---

## Paso 2.5 — Auth (ya implementada) (`rules/05`)

La auth **ya viene en el scaffolding**: `AuthService`, `authInterceptor` (registrado en `app.config.ts`), `authGuard`
y las pantallas de login/registro. Acá solo se: proteger las rutas nuevas del juego con `authGuard`, y confirmar que
`environment.apiUrl` apunta al backend. No hay que reimplementar login. Ver `rules/05-auth-session.md`.

## Paso 3 — Servicios (`rules/01`)

Un service por recurso (`PrestamoService`, `SocioService`...) o uno agrupado si el enunciado lo estructura así.
- `@Injectable({ providedIn: 'root' })`, `inject(HttpClient)`, URL desde environment.
- Un método por endpoint, devolviendo `Observable<T>` tipado.
- Filtros con `HttpParams` (un criterio a la vez).

---

## Paso 4 — Componentes (`rules/02`)

De afuera hacia adentro o de adentro hacia afuera, pero compilando a cada paso:
1. Páginas ruteadas (contenedores).
2. Componentes hijos (form, grilla, filtro).
3. Cablear `@Input`/`@Output` entre ellos.
4. Cargar datos en `ngOnInit`; reaccionar a inputs en `ngOnChanges`.
5. Control flow `@if`/`@for` (con `track`) en los templates.

---

## Paso 5 — Forms (`rules/03`)

- Tipo según enunciado (TD por defecto en estos exámenes; reactive si no especifica).
- Combos poblados desde la API.
- Prellenado por `@Input`.
- Validación visible + submit deshabilitado si inválido.
- Al guardar: `subscribe` con `next` (emitir `@Output`, mostrar éxito) y `error` (mostrar mensaje).

---

## Paso 5.5 — UI del juego (`game-ui.md`)

Pantallas de crear/listar partida y de jugar: renderizar tablero + estado (jugadores, vidas, turno) desde la respuesta
del backend, disparar acciones (tirar/jugar) y reemplazar el estado con la partida actualizada. Mostrar estados del
sistema (cargando, error, resultado, fin de partida). El front NO reimplementa las reglas: muestra lo que devuelve la API.

## Paso 6 — Integración y estilos (`rules/04`)

- Estrategia snake/camel (interceptor o nombres alineados).
- Manejo de error en cada `subscribe` de mutación.
- CORS en el backend si hace falta.
- **Tailwind** para todo el estilado si el enunciado lo pide: clases utilitarias, nada de CSS suelto.

---

## Paso 7 — Checklist de cierre

**Arquitectura (`rules/00`)**
- [ ] Artefactos generados con `ng generate`; standalone, `bootstrapApplication`, `provideHttpClient`, rutas exactas, control flow nuevo

**Servicios (`rules/01`)**
- [ ] `providedIn: 'root'`, `inject()`, Observables tipados, URL desde environment

**Componentes (`rules/02`)**
- [ ] Datos puntuales por `@Input`/`@Output`, NO servicio global; `@for` con `track`; estado con Observables/RxJS, sin signals

**Forms (`rules/03`)**
- [ ] Tipo correcto según enunciado; combos dinámicos; prellenado; validación visible

**Integración (`rules/04`)**
- [ ] snake/camel resuelto; error manejado en cada mutación; CORS ok; Tailwind si se pide

**Auth (`rules/05`)** — ya implementada en el scaffolding
- [ ] Rutas nuevas del juego protegidas con `authGuard`; `environment.apiUrl` apunta al backend

**Juego (`game-ui.md`)** — si aplica
- [ ] Crear/listar/jugar partida; tablero y estado desde la API; acciones reflejan el nuevo estado; estados del sistema visibles

**Build**
- [ ] `ng build` sin errores; `ng serve` + backend → flujo jugable completo funciona en el navegador
