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

Para datos que el template debe mostrar, dos opciones — ambas con Observables:

**Opción A — propiedad + `subscribe()` en `ngOnInit`** (la que muestran los enunciados):
```ts
export class GrillaPrestamosComponent implements OnInit {
  prestamos: Prestamo[] = [];
  cargando = false;
  error = '';
  private svc = inject(PrestamoService);

  ngOnInit() { this.cargar(); }

  cargar() {
    this.cargando = true;
    this.svc.getPrestamos().subscribe({
      next: (p) => { this.prestamos = p; this.cargando = false; },
      error: () => { this.error = 'No se pudieron cargar'; this.cargando = false; },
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

El `async` pipe se suscribe y desuscribe solo. Preferilo para mostrar listas; usá `subscribe()` manual cuando además
necesitás manejar éxito/error de una mutación o reaccionar con lógica.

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
