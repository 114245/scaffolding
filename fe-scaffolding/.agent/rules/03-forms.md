---
description: "Formularios Angular: Reactive Forms por defecto (FormGroup/FormControl/Validators) y Template-driven como alternativa cuando el enunciado lo exige."
globs: "src/**/*.component.ts"
alwaysApply: true
---

# rules/03-forms.md — Formularios

Estas reglas son **no negociables**.

> ⚠️ **Decisión clave del examen:** la teoría de la cátedra detalla validaciones de `FormControl` → **Reactive Forms es
> el default acá**. PERO los enunciados de examen suelen pedir **template-driven explícitamente**. **Leé el enunciado:**
> si dice "template-driven", usá template-driven (sección 2). Si no especifica, usá Reactive (sección 1). Usar el tipo
> equivocado al que pide el enunciado **resta puntos**.

---

## 1. Reactive Forms — POR DEFECTO

Importar `ReactiveFormsModule` en el `imports` del componente.

```ts
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';

@Component({
  standalone: true,
  imports: [ReactiveFormsModule],
  templateUrl: './alta-prestamo.component.html',
})
export class AltaPrestamoComponent {
  private fb = inject(FormBuilder);
  private cdr = inject(ChangeDetectorRef);

  form = this.fb.group({
    socioId: [null as number | null, Validators.required],
    libroId: [null as number | null, Validators.required],
    fechaPrestamo: ['', Validators.required],
    observaciones: ['', Validators.maxLength(255)],
  });

  onSubmit() {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    this.svc.registrar(this.form.getRawValue()).subscribe({
      next: () => this.guardado.emit(),
      // ⚠️ zoneless: si el error se muestra en ESTE componente (no navega), agregar cdr.markForCheck() —
      // ver rules/02-components-comm.md
      error: (e) => { this.error = e.message; this.cdr.markForCheck(); },
    });
  }
}
```

```html
<form [formGroup]="form" (ngSubmit)="onSubmit()">
  <select formControlName="socioId">
    <option [ngValue]="null" disabled>Elegí socio</option>
    @for (s of socios; track s.id) {
      <option [ngValue]="s.id">{{ s.nombreCompleto }}</option>
    }
  </select>
  @if (form.get('socioId')?.invalid && form.get('socioId')?.touched) {
    <span class="text-red-600 text-sm">Requerido</span>
  }

  <button type="submit" [disabled]="form.invalid"
          class="bg-blue-600 text-white px-4 py-2 rounded disabled:opacity-50">
    Guardar
  </button>
</form>
```

Validadores síncronos comunes: `Validators.required`, `minLength`, `maxLength`, `min`, `max`, `email`, `pattern`.
Estado del control: `.valid`, `.invalid`, `.touched`, `.dirty`, `.errors`. Métodos: `setValue`, `patchValue`, `reset`, `markAllAsTouched`.

Prellenar desde un `@Input` (patrón "editar/seleccionar"):
```ts
ngOnChanges(c: SimpleChanges) {
  if (c['prestamoSeleccionado'] && this.prestamoSeleccionado) {
    this.form.patchValue({
      libroId: this.prestamoSeleccionado.libro.id,
      fechaPrestamo: this.prestamoSeleccionado.fechaPrestamo,
    });
  }
}
```

---

## 2. Template-driven — ALTERNATIVA (cuando el enunciado lo pide)

Importar `FormsModule`. El estado vive en el template con `[(ngModel)]` + `name`.

```ts
import { FormsModule } from '@angular/forms';

@Component({ standalone: true, imports: [FormsModule], templateUrl: './alta-prestamo.component.html' })
export class AltaPrestamoComponent {
  private cdr = inject(ChangeDetectorRef);
  modelo = { socioId: null, libroId: null, fechaPrestamo: '', observaciones: '' };

  onSubmit(form: NgForm) {
    if (form.invalid) return;
    this.svc.registrar(this.modelo).subscribe({
      next: () => this.guardado.emit(),
      error: (e) => { this.error = e.message; this.cdr.markForCheck(); },   // zoneless — ver rules/02
    });
  }
}
```

```html
<form #f="ngForm" (ngSubmit)="onSubmit(f)">
  <select name="socioId" [(ngModel)]="modelo.socioId" required #socio="ngModel">
    <option [ngValue]="null" disabled>Elegí socio</option>
    @for (s of socios; track s.id) {
      <option [ngValue]="s.id">{{ s.nombreCompleto }}</option>
    }
  </select>
  @if (socio.invalid && socio.touched) {
    <span class="text-red-600 text-sm">Requerido</span>
  }

  <input name="fechaPrestamo" [(ngModel)]="modelo.fechaPrestamo" required type="date" />

  <button type="submit" [disabled]="f.invalid"
          class="bg-blue-600 text-white px-4 py-2 rounded disabled:opacity-50">
    Guardar
  </button>
</form>
```

Reglas template-driven:
- **Cada control necesita `name`** y `[(ngModel)]`. Sin `name`, `ngModel` falla.
- Validación con atributos HTML (`required`, `minlength`, `maxlength`, `pattern`) + referencia `#x="ngModel"`.
- `#f="ngForm"` da acceso a `f.valid`, `f.value`, etc.
- Errores frecuentes: olvidar `name`; olvidar importar `FormsModule`; usar `[(ngModel)]` sin `FormsModule`.

---

## Combos dinámicos (ambos estilos)

Los selects de socios/libros se pueblan desde la API en `ngOnInit`:
```ts
ngOnInit() {
  this.socioSvc.getAll().subscribe(s => this.socios = s);
  this.libroSvc.getAll().subscribe(l => this.libros = l);
}
```
Usar `[ngValue]` (no `[value]`) cuando la opción es un objeto o un number, para conservar el tipo.

---

## Checklist forms

- [ ] Tipo de form = el que pide el enunciado (TD si lo dice; Reactive por defecto)
- [ ] Reactive: `ReactiveFormsModule` importado, `[formGroup]`/`formControlName`
- [ ] Template-driven: `FormsModule` importado, cada control con `name` + `[(ngModel)]`
- [ ] Validación visible al usuario (mensajes condicionados a `touched`/`invalid`)
- [ ] Botón submit deshabilitado si el form es inválido
- [ ] Combos poblados desde la API en `ngOnInit`, con `[ngValue]`
- [ ] Prellenado por `@Input` con `patchValue` (reactive) o asignación al modelo (TD)
