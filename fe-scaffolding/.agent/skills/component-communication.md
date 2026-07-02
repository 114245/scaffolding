---
name: component-communication
description: "Patrones de comunicación entre componentes Angular con @Input/@Output: filtro→grilla, lista→form→redirección, y cuándo (no) usar un servicio compartido. Usar cuando el enunciado exige comunicación entre componentes y penaliza servicios globales."
---

# skills/component-communication.md — Comunicación entre componentes

El bloque que más puntos concentra y más se penaliza si se hace mal. Regla central de los enunciados:
**datos puntuales entre componentes van por `@Input`/`@Output`, NUNCA por un servicio global compartido.**

---

## Cuándo @Input/@Output y cuándo servicio

| Situación | Mecanismo |
|---|---|
| Padre pasa un dato a su hijo directo | `@Input` |
| Hijo avisa/devuelve algo al padre | `@Output` + `EventEmitter` |
| Componentes **hermanos** o sin relación, estado de app | servicio con `BehaviorSubject` (solo si el enunciado NO lo prohíbe) |
| Pasar "el ítem seleccionado" lista→form | `@Input`/`@Output` (NUNCA servicio — penalizado) |

> Si el enunciado dice "no usar servicios globales para pasar datos entre componentes", todo dato que cruce
> componentes va por `@Input`/`@Output`. El servicio queda solo para hablar con la API.

---

## Patrón 1 — Filtro → Grilla

Componente de filtro independiente emite los criterios; la grilla los recibe y consulta la API.

```
PrestamosPage (padre)
├── FiltroPrestamos (hijo)   @Output() filtrar = EventEmitter<FiltroPrestamos>
└── GrillaPrestamos (hijo)   @Input()  filtro: FiltroPrestamos
```

```ts
// filtro.component.ts
export class FiltroPrestamosComponent {
  @Output() filtrar = new EventEmitter<FiltroPrestamos>();
  modelo: FiltroPrestamos = {};

  aplicar() { this.filtrar.emit({ ...this.modelo }); }   // emite copia
}
```

```ts
// page padre
export class PrestamosPageComponent {
  filtroActual: FiltroPrestamos = {};
  onFiltrar(f: FiltroPrestamos) { this.filtroActual = f; }   // pasa a la grilla por @Input
}
```
```html
<app-filtro-prestamos (filtrar)="onFiltrar($event)" />
<app-grilla-prestamos [filtro]="filtroActual" />
```

```ts
// grilla.component.ts — reacciona al @Input que cambia
export class GrillaPrestamosComponent implements OnChanges {
  @Input() filtro: FiltroPrestamos = {};
  prestamos: Prestamo[] = [];
  private svc = inject(PrestamoService);

  ngOnChanges(c: SimpleChanges) {
    if (c['filtro']) this.cargarPrestamos(this.filtro);
  }
  cargarPrestamos(f: FiltroPrestamos) {
    this.svc.getPrestamos(f).subscribe(p => this.prestamos = p);
  }
}
```

> Si el enunciado pide métodos con nombres y firmas específicas (ej. `filtrar()` / `cargar(obj: Filtro)`), respetalos al pie de la letra.
> Esas firmas suelen evaluarse.

---

## Patrón 2 — Lista → Form → redirección

La lista (padre) pasa el ítem seleccionado al form (hijo) por `@Input`; al guardar, el form emite por `@Output` y el
padre redirige.

```ts
// página padre
export class LibrosDisponiblesComponent {
  prestamoSeleccionado?: Prestamo;
  mostrandoForm = false;
  private router = inject(Router);

  seleccionar(p: Prestamo) { this.prestamoSeleccionado = p; this.mostrandoForm = true; }  // oculta lista
  cancelar() { this.mostrandoForm = false; }
  onGuardado() { this.router.navigate(['/prestamos']); }    // redirige al listado
}
```
```html
@if (!mostrandoForm) {
  <!-- filtro + lista de libros DISPONIBLES -->
  @for (p of disponibles; track p.id) {
    <button (click)="seleccionar(p)">{{ p.libro.titulo }}</button>
  }
} @else {
  <app-alta-prestamo [prestamoSeleccionado]="prestamoSeleccionado!"
                     (guardado)="onGuardado()" />
  <button (click)="cancelar()">Cancelar</button>
}
```
```ts
// hijo: alta-prestamo
export class AltaPrestamoComponent implements OnChanges {
  private cdr = inject(ChangeDetectorRef);
  @Input() prestamoSeleccionado?: Prestamo;
  @Output() guardado = new EventEmitter<void>();

  ngOnChanges(c: SimpleChanges) {
    if (c['prestamoSeleccionado'] && this.prestamoSeleccionado) this.prellenar();
  }
  onSubmit() {
    this.svc.registrar(this.dto).subscribe({
      next: () => this.guardado.emit(),     // avisa al padre → redirige
      error: (e) => { this.error = e.message; this.cdr.markForCheck(); },  // zoneless — ver rules/02-components-comm.md
    });
  }
}
```

Cubre de un saque varios ítems evaluados: paso de datos al form, ocultar lista al abrir el form, redirección tras guardar.

---

## Patrón 3 — Hermanos vía servicio (solo si NO está prohibido)

Cuando el enunciado permite servicio compartido para estado entre componentes sin relación padre-hijo:
```ts
@Injectable({ providedIn: 'root' })
export class SeleccionService {
  private _sel = new BehaviorSubject<Prestamo | null>(null);
  seleccion$ = this._sel.asObservable();
  seleccionar(p: Prestamo) { this._sel.next(p); }
}
```
> Usar SOLO si el enunciado no exige `@Input`/`@Output`. Cuando el enunciado prohíbe servicios globales para pasar
> el ítem seleccionado, no usar este patrón ahí.

---

## Errores que cuestan puntos

- Pasar el ítem seleccionado por un servicio cuando el enunciado pide `@Input`/`@Output`.
- Olvidar `@Input()` → propiedad `undefined`.
- `@Output()` sin `new EventEmitter()`.
- No reaccionar al `@Input` que cambia (falta `ngOnChanges`) → el form no se reprellena.
- Emitir el objeto mutable directo en vez de una copia (`{ ...modelo }`) → efectos colaterales.

---

## Checklist comunicación

- [ ] Datos puntuales por `@Input`/`@Output`, no servicio global (si el enunciado lo prohíbe)
- [ ] Cada `@Output` con `new EventEmitter<T>()` y `.emit(...)`
- [ ] El receptor de un `@Input` cambiante implementa `ngOnChanges`
- [ ] Firmas de métodos pedidas por el enunciado respetadas exactamente
- [ ] Flujo lista→form→redirección cableado por eventos, no por router compartido de estado
