---
name: game-ui
description: "Construir la interfaz de un juego de tablero en Angular v20: crear/listar partidas, renderizar tablero y estado (jugadores, vidas, turno), ejecutar acciones (tirar/jugar) y reflejar el nuevo estado tras cada request. Usar cuando el frontend consume un backend de juego."
---

# skills/game-ui.md — Interfaz del juego (tablero, estado, acciones)

El frontend del recuperatorio deja **jugar** el juego contra la API: crear partida, ver el tablero y el estado
(jugadores, vidas, turno actual), ejecutar una acción (tirar el dado / mover) y ver el estado actualizado. El examen
evalúa que la interacción sea clara, que consuma **datos reales** del backend y que muestre los **estados del sistema**
(cargando, error, resultado, fin de partida).

> El front NO reimplementa las reglas del juego (eso vive en el backend). El front **muestra el estado** que devuelve
> la API y **dispara acciones**; tras cada acción, re-renderiza con la respuesta del backend.

---

## 1. Modelos desde la respuesta del backend

Tipar el estado de la partida tal como lo devuelve la API:

```ts
export interface Jugador { nombre: string; posicion: number; vidas: number; eliminado: boolean; }
export interface Partida {
  id: number;
  estado: 'ESPERANDO_JUGADORES' | 'EN_CURSO' | 'FINALIZADA';
  jugadores: Jugador[];
  turnoActual: string;          // nombre del jugador en turno
  ganador?: string;
  tablero: { posicion: number; tipoZona: string }[];
}
```

## 2. Servicio del juego

```ts
@Injectable({ providedIn: 'root' })
export class PartidaService {
  private http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/partidas`;

  crear(jugadores: string[]): Observable<Partida> { return this.http.post<Partida>(this.base, { jugadores }); }
  misPartidas(): Observable<Partida[]> { return this.http.get<Partida[]>(this.base); }
  getPartida(id: number): Observable<Partida> { return this.http.get<Partida>(`${this.base}/${id}`); }
  tirar(id: number): Observable<Partida> { return this.http.post<Partida>(`${this.base}/${id}/tirar`, {}); }
}
```

- Cada acción devuelve la **partida actualizada** → el componente reemplaza su estado con la respuesta. No recalcular
  nada en el front.
- El interceptor de auth agrega el token (ver `rules/05-auth-session.md`).

## 3. Componente de partida — render + acción

> ⚠️ **Este scaffolding es Angular zoneless** (ver `rules/02-components-comm.md`). Mutar `partida`/`cargando`/`error`
> dentro de un `subscribe()` **no re-renderiza sola**: hace falta `cdr.markForCheck()` en cada rama. Es el bug real
> más costoso visto en un examen con este patrón exacto (loop de turnos) — la pantalla quedaba en "cargando" para
> siempre aunque la respuesta llegara. No lo omitas "porque a veces parece andar": el `async` pipe de otra vista
> puede estar disparando CD y ocultando el problema hasta que ese componente en particular se prueba solo.

```ts
export class PartidaComponent implements OnInit {
  private svc = inject(PartidaService);
  private route = inject(ActivatedRoute);
  private cdr = inject(ChangeDetectorRef);
  partida?: Partida;
  cargando = false;
  error = '';

  ngOnInit() {
    const id = Number(this.route.snapshot.paramMap.get('id'));
    this.cargar(id);
  }

  cargar(id: number) {
    this.cargando = true;
    this.svc.getPartida(id).subscribe({
      next: (p) => { this.partida = p; this.cargando = false; this.cdr.markForCheck(); },
      error: (e) => { this.error = e.error?.message ?? 'No se pudo cargar'; this.cargando = false; this.cdr.markForCheck(); },
    });
  }

  tirar() {
    if (!this.partida) return;
    this.svc.tirar(this.partida.id).subscribe({
      next: (p) => { this.partida = p; this.cdr.markForCheck(); },   // reemplaza con el nuevo estado del backend
      error: (e) => { this.error = e.error?.message ?? 'Jugada inválida'; this.cdr.markForCheck(); },
    });
  }
}
```

```html
@if (cargando) { <p>Cargando…</p> }
@if (error) { <p class="text-red-600">{{ error }}</p> }

@if (partida) {
  <p>Turno de: <strong>{{ partida.turnoActual }}</strong></p>

  <!-- tablero -->
  <div class="grid grid-cols-10 gap-1">
    @for (c of partida.tablero; track c.posicion) {
      <div class="border p-2 text-center"
           [class.bg-red-200]="c.tipoZona === 'TRAMPA'"
           [class.bg-green-200]="c.tipoZona === 'IMPULSO'">
        {{ c.posicion }}
      </div>
    }
  </div>

  <!-- jugadores -->
  @for (j of partida.jugadores; track j.nombre) {
    <div [class.opacity-50]="j.eliminado">
      {{ j.nombre }} — pos {{ j.posicion }} — vidas {{ j.vidas }}
    </div>
  }

  @switch (partida.estado) {
    @case ('FINALIZADA') { <p class="text-xl">🏆 Ganó {{ partida.ganador }}</p> }
    @case ('EN_CURSO')   { <button (click)="tirar()"
                                   class="bg-blue-600 text-white px-4 py-2 rounded">Tirar dado</button> }
  }
}
```

## 4. Estados del sistema (evaluado)

Mostrar siempre: **cargando**, **error** (con el `message` del backend), **resultado** de la acción y **fin de
partida** (ganador). Deshabilitar "Tirar" si no es el turno del usuario o la partida terminó.

## 5. Crear y listar partidas

- Pantalla para **crear partida** (form con los jugadores según el enunciado) → al crear, navegar a `partidas/:id`.
- Pantalla **mis partidas** (`GET /partidas`) que lista las del usuario autenticado y linkea a cada una.
- Comunicación entre componentes con `@Input`/`@Output` cuando aplica (ver `component-communication.md`).

---

## Checklist game-ui

- [ ] Modelos tipados desde la respuesta real del backend (nada simulado/hardcodeado)
- [ ] Tablero y estado (jugadores, vidas, turno) renderizados con `@for`/`@switch`
- [ ] Cada acción reemplaza el estado con la partida que devuelve la API
- [ ] Estados del sistema visibles: cargando, error (message del backend), resultado, fin de partida
- [ ] "Tirar/jugar" deshabilitado fuera de turno o con partida finalizada
- [ ] Crear y listar partidas; navegación coherente; rutas protegidas por el guard
- [ ] **Cada `subscribe()` de carga/acción llama `cdr.markForCheck()` en `next` Y en `error`** (zoneless — sin esto la UI se congela en "cargando")
