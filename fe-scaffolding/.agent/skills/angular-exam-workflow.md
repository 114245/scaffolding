---
name: angular-exam-workflow
description: "Flujo paso a paso para resolver el frontend de un examen en Angular v20: leer requisitos, modelar, scaffolding, servicios, componentes, forms e integración. Usar ante cualquier enunciado de frontend Angular que consuma una API REST."
---

# skills/angular-exam-workflow.md — Flujo de resolución frontend Angular v20

Workflow que el agente ejecuta ante el frontend de un examen. Aplica las reglas de `angular/rules/00..04`.
Asume que el backend ya existe (o se hace en paralelo) y expone los endpoints del enunciado.

---

## Paso 0 — Extraer requisitos del enunciado

Listar (en taquigrafía, como en el backend — ver `skills/exam-intake.md`):

- **Rutas** exactas (`/prestamos`, `/alta-prestamo`, `/:id`...) y qué componente/página va en cada una.
- **Componentes** pedidos y su jerarquía (quién es padre, quién hijo).
- **Comunicación** requerida: qué dato pasa por `@Input`, qué evento por `@Output`. Los enunciados lo dicen explícito y lo evalúan fuerte.
- **Tipo de form**: ¿template-driven (lo piden casi siempre) o reactive? Ver `rules/03`.
- **Endpoints** que consume y su forma JSON (para tipar modelos).
- **Tabla de puntos** para priorizar. El bloque de comunicación `@Input`/`@Output` y la lógica del form suelen concentrar el puntaje.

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

**Build**
- [ ] `ng build` sin errores; `ng serve` + backend → flujo completo funciona en el navegador
