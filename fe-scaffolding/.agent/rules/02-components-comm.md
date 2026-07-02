---
description: "Componentes Angular v20: @Input/@Output, comunicación padre-hijo, estado con Observables/RxJS (sin signals), control flow @if/@for/@switch y lifecycle."
globs: "src/**/*.component.ts"
alwaysApply: true
---

# rules/02-components-comm.md — Componentes y comunicación

Estas reglas son **no negociables**.

---

## Componente estándar v20

```ts
@Component({
  selector: 'app-grilla-prestamos',
  standalone: true,
  imports: [CommonModule],            // lo que use el template (pipes, etc.)
  templateUrl: './grilla-prestamos.component.html',
})
export class GrillaPrestamosComponent {
  // estado, inputs/outputs, métodos
}
```

- `selector` con prefijo `app-`.
- Template inline (`template:`) para componentes chicos; `templateUrl` para los grandes.
- `imports` declara lo que el template necesita (otros componentes standalone, `CommonModule` si usás pipes como `async`/`date`).

---

## Comunicación @Input / @Output — el patrón evaluado

Los enunciados insisten: comunicación entre componentes con `@Input`/`@Output`, **NO servicios globales** para pasar datos puntuales. Penalizan usar un servicio compartido para pasar el "ítem seleccionado".

**Padre → Hijo con `@Input`:**
```ts
// hijo
export class AltaPrestamoComponent {
  @Input() prestamoSeleccionado!: Prestamo;   // ! = se setea por binding
  @Input() socios: Socio[] = [];
}
```
```html
<!-- padre -->
<app-alta-prestamo [prestamoSeleccionado]="prestamo" [socios]="socios" />
```

**Hijo → Padre con `@Output` + `EventEmitter`:**
```ts
// hijo
export class AltaPrestamoComponent {
  @Output() guardado = new EventEmitter<void>();
  onGuardarOk() { this.guardado.emit(); }   // avisa al padre
}
```
```html
<!-- padre -->
<app-alta-prestamo (guardado)="irAListado()" />
```

Errores frecuentes (de la teoría de la cátedra):
- Olvidar `@Input()` → la propiedad queda `undefined`, el binding no funciona.
- `@Output()` sin `new EventEmitter()` → no emite / error de TS.

> Patrón típico de examen: lista (padre) pasa el ítem seleccionado al form (hijo) por `@Input`; al guardar, el hijo emite por `@Output` y el padre redirige. Ver `skills/component-communication.md`.

### `@Input`/`@Output` con decorador — NO signal inputs

Angular v20 ofrece `input()`/`output()` como funciones (signal-based), pero **en esta materia NO se usan signals**
(ver nota abajo). Usá siempre el **decorador clásico** `@Input()` / `@Output()`, que además es lo que muestran los enunciados.

```ts
// ✅ así
@Input() titulo: string = '';
@Output() guardado = new EventEmitter<void>();

// ❌ NO usar en esta materia
// titulo = input<string>('');
// guardado = output<void>();
```

---

## Estado del componente — Observables + RxJS (NO signals)

> ⚠️ **Decisión de la cátedra:** aunque el material teórico menciona signals, en esta materia **no se usan**. El estado
> reactivo se maneja con **Observables y RxJS**. No usar `signal()`, `computed()`, `effect()` ni señales en templates (`valor()`).

### ⚠️ Gotcha crítico: este scaffolding es Angular ZONELESS (sin zone.js)

Angular v21 **no incluye `zone.js`** por defecto (`package.json`/`angular.json` de este scaffolding no lo tienen). Esto
cambia una asunción básica de la teoría de la cátedra: **mutar una propiedad del componente dentro de un `subscribe()`
NO dispara un re-render automático.** Con zone.js (versiones viejas de Angular), cualquier callback asíncrono
"parcheado" disparaba `ChangeDetection` solo; sin zone.js, Angular solo re-renderiza ante señales, `async` pipe, o un
disparo manual.

**Síntoma real** (visto en un examen): al iniciar la partida, la pantalla se quedaba en "cargando" para siempre — el
dato llegaba (confirmado por `console.log` en el `next`), la propiedad se actualizaba, pero la vista nunca lo reflejaba.

**Dos soluciones válidas — elegir según el caso:**

**A) Preferida para listados/lecturas simples — `async` pipe (Opción B abajo).** El `async` pipe maneja la suscripción
Y la notificación de cambios internamente, **funciona correctamente en zoneless sin nada extra**. Es la razón por la
que esta opción es la primera elección cuando el dato no necesita lógica adicional en el callback.

**B) Cuando hace falta lógica en el callback** (mutaciones, flujos de turno, redirección condicional, varios
`subscribe` en cadena — el caso típico del loop de un juego): inyectar `ChangeDetectorRef` y llamar
`markForCheck()` (o `detectChanges()` si necesitás el render inmediato y sincrónico) **después de cada mutación de
estado dentro de un callback de `subscribe`**.

```ts
export class GameBoardComponent implements OnInit {
  private gameService = inject(GameService);
  private cdr = inject(ChangeDetectorRef);

  game: Game | null = null;
  uiState: 'loading' | 'ready' | 'error' = 'loading';

  ngOnInit() {
    this.gameService.getGame(this.gameId).subscribe({
      next: (game) => {
        this.game = game;               // muta estado del componente
        this.uiState = 'ready';
        this.cdr.markForCheck();        // ⚠️ sin esto, la vista se queda en 'loading' (zoneless)
      },
      error: () => {
        this.uiState = 'error';
        this.cdr.markForCheck();        // también en la rama de error
      },
    });
  }
}
```

> Regla práctica: **todo `subscribe()` que mute una propiedad leída en el template termina con `cdr.markForCheck()`**
> en cada rama (`next` y `error`). Si el componente encadena varios `subscribe` (p. ej. jugar turno → resolver un
> segundo paso → volver a jugar), cada callback que toca el estado necesita su propio `markForCheck()`. Olvidarlo en
> **una sola rama** dejará esa transición específica congelada en pantalla, aunque el resto del flujo funcione — por
> eso el bug es difícil de encontrar: "a veces" funciona.
>
> `markForCheck()` vs `detectChanges()`: `markForCheck()` programa la próxima detección de cambios (más barato, uso
> por defecto); `detectChanges()` la ejecuta ya mismo de forma sincrónica (útil si necesitás que el DOM esté
> actualizado inmediatamente después, p. ej. para medir un elemento).

Para datos que el template debe mostrar, dos opciones — ambas con Observables:

**Opción A — propiedad + `subscribe()` en `ngOnInit`** (la que muestran los enunciados; **necesita `markForCheck()`
en zoneless — ver gotcha arriba**):
```ts
export class GrillaPrestamosComponent implements OnInit {
  prestamos: Prestamo[] = [];
  cargando = false;
  error = '';
  private svc = inject(PrestamoService);
  private cdr = inject(ChangeDetectorRef);

  ngOnInit() { this.cargar(); }

  cargar() {
    this.cargando = true;
    this.svc.getPrestamos().subscribe({
      next: (p) => { this.prestamos = p; this.cargando = false; this.cdr.markForCheck(); },
      error: () => { this.error = 'No se pudieron cargar'; this.cargando = false; this.cdr.markForCheck(); },
    });
  }
}
```
```html
@if (cargando) { <p>Cargando...</p> }
@for (p of prestamos; track p.id) { <tr>{{ p.id }}</tr> }
```

**Opción B — Observable + `async` pipe** (más limpia para listados de solo lectura):
```ts
prestamos$ = this.svc.getPrestamos();   // Observable<Prestamo[]>
```
```html
@for (p of prestamos$ | async; track p.id) { <tr>{{ p.id }}</tr> }
```

El `async` pipe se suscribe y desuscribe solo, **y dispara la detección de cambios correctamente incluso en zoneless**.
Preferilo para mostrar listas; usá `subscribe()` manual (+ `markForCheck()`) cuando además necesitás manejar
éxito/error de una mutación o reaccionar con lógica.

> Nota: las propiedades del componente son campos normales (`prestamos: Prestamo[] = []`). El template las lee directo
> (`prestamos`, no `prestamos()`), porque NO son signals.

---

## Control flow nuevo — `@if` / `@for` / `@switch`

El control flow `@if`/`@for`/`@switch` es independiente de signals: funciona con propiedades normales y con el `async` pipe.

```html
@if (prestamos.length > 0) {
  <table>
    @for (p of prestamos; track p.id) {
      <tr><td>{{ p.id }}</td><td>{{ p.fechaPrestamo | date:'short' }}</td></tr>
    } @empty {
      <tr><td>Sin préstamos</td></tr>
    }
  </table>
} @else {
  <p>No hay datos</p>
}

@switch (estado) {
  @case ('DISPONIBLE') { <span class="text-green-600">Disponible</span> }
  @default { <span>Prestado</span> }
}
```

- `@for` **requiere** `track` (por id preferentemente) → performance y correctitud.
- `@empty` para el caso lista vacía.
- No mezclar con `*ngIf`/`*ngFor` (sintaxis vieja).

---

## Lifecycle

- `ngOnInit()` → cargar datos iniciales (llamadas HTTP). No en el constructor.
- `ngOnChanges(changes)` → reaccionar a cambios de `@Input` (ej. el hijo recibe un nuevo `prestamoSeleccionado` y reprellena el form).
- `ngOnDestroy()` → limpiar suscripciones de larga vida.

```ts
ngOnChanges(changes: SimpleChanges) {
  if (changes['prestamoSeleccionado'] && this.prestamoSeleccionado) {
    this.prellenarFormulario();
  }
}
```

---

## Checklist componentes

- [ ] `standalone: true`, `imports` con lo que usa el template
- [ ] Componente generado con `ng generate component` (CLI), no a mano
- [ ] `@Input`/`@Output` con decorador clásico, NO `input()`/`output()` signal-based
- [ ] Estado con propiedades + Observables/RxJS, SIN `signal()`/`computed()`; template lee `valor`, no `valor()`
- [ ] Comunicación de datos puntuales con `@Input`/`@Output`, NO servicio global
- [ ] `@Output` siempre `new EventEmitter<T>()`
- [ ] Control flow `@if`/`@for` (con `track`) / `@switch`
- [ ] Carga de datos en `ngOnInit`, no en constructor
- [ ] `ngOnChanges` para reaccionar a `@Input` que cambia (prellenado de form)
- [ ] **Todo `subscribe()` que mute estado del template llama `cdr.markForCheck()` en CADA rama (`next` y `error`)** — este scaffolding es zoneless; sin esto la vista queda congelada (ver gotcha en la sección de Observables)
