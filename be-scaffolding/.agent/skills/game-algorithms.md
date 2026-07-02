---
name: game-algorithms
description: "Algoritmos para tableros/grillas y turnos: BFS (camino mínimo sin pesos, zonas conectadas), Dijkstra (con pesos) y PriorityQueue (turnos por prioridad). Usar solo si el juego involucra grillas, tableros 2D, vecindad, caminos o turnos dinámicos."
---

# skills/game-algorithms.md — Algoritmos para tableros, grillas y turnos

Se carga **solo cuando el juego involucra grillas/tableros/vecindad/caminos o turnos por prioridad**. Para un tablero
lineal simple (avanzar N casilleros con el dado) no hace falta: alcanza con aritmética de posiciones
(`game-engine-modeling.md`). Estos algoritmos van en el **dominio POJO** (`domain/`), inyectables y testeables, y
respetan `07-java-code.md`.

**Señales en el enunciado que activan esta skill:**
- "tablero N×M", "grilla", "laberinto", "camino más corto", "mínimo de pasos"
- "celdas adyacentes", "4/8-vecindad", "movimiento entre celdas", "alcanzable desde"
- "zonas conectadas", "región", "componentes", "propagación"
- "orden de turnos por prioridad/iniciativa/puntaje" (dinámico)

---

## Cuándo usar cada algoritmo

| Problema | Algoritmo | Complejidad |
|---|---|---|
| Camino más corto en grafo **sin pesos** | BFS | O(V + E) |
| Camino más corto en grafo **con pesos** ≥ 0 | Dijkstra | O((V + E) log V) |
| Explorar / marcar zonas conectadas | BFS o DFS | O(V + E) |
| Orden de turnos dinámico por prioridad | `PriorityQueue` | O(log N) por operación |
| Validar/contar frecuencias | `HashMap` una pasada | O(N) |
| Mezclar mazo/orden inicial | `Collections.shuffle()` | O(N) |

En una grilla N×M: V = N×M celdas, E ≤ 4·N·M (4-vecindad) u 8·N·M (8-vecindad).

---

## BFS — camino mínimo sin pesos / exploración

Usar cuando todas las aristas cuestan lo mismo o solo interesa alcanzabilidad. Usar `ArrayDeque` como cola.

```java
/**
 * BFS en una grilla desde origen hasta destino.
 * Time:  O(N*M) — cada celda se visita a lo sumo una vez
 * Space: O(N*M) — cola + matriz de visitados
 * Nota:  garantiza camino mínimo solo si las aristas no tienen pesos distintos.
 */
public int pasosMinimos(int[][] grilla, int[] origen, int[] destino) {
    int filas = grilla.length, cols = grilla[0].length;
    int[][] dirs = {{-1,0},{1,0},{0,-1},{0,1}};          // 4-vecindad
    boolean[][] visto = new boolean[filas][cols];
    Deque<int[]> cola = new ArrayDeque<>();

    cola.offer(new int[]{origen[0], origen[1], 0});      // {fila, col, pasos}
    visto[origen[0]][origen[1]] = true;

    while (!cola.isEmpty()) {
        int[] a = cola.poll();
        int f = a[0], c = a[1], pasos = a[2];
        if (f == destino[0] && c == destino[1]) return pasos;
        for (int[] d : dirs) {
            int nf = f + d[0], nc = c + d[1];
            if (nf >= 0 && nf < filas && nc >= 0 && nc < cols
                    && !visto[nf][nc] && grilla[nf][nc] != BLOQUEADO) {
                visto[nf][nc] = true;
                cola.offer(new int[]{nf, nc, pasos + 1});
            }
        }
    }
    return -1; // inalcanzable
}
```

- **8-vecindad**: `int[][] dirs = {{-1,-1},{-1,0},{-1,1},{0,-1},{0,1},{1,-1},{1,0},{1,1}};`
- **Zonas conectadas (flood fill)**: mismo patrón sin destino, marcando todos los alcanzables de la misma zona.

---

## Dijkstra — camino mínimo con pesos distintos (≥ 0)

Usar cuando moverse entre celdas cuesta distinto (terreno, penalizaciones).

```java
/**
 * Dijkstra desde origen con costos variables.
 * Time:  O(N*M log(N*M))   Space: O(N*M)
 * Requiere pesos >= 0. Descarta nodos obsoletos con if (d > dist[f][c]) continue.
 */
public int[][] distanciasMinimas(int[][] costos, int[] origen) {
    int filas = costos.length, cols = costos[0].length;
    int[][] dirs = {{-1,0},{1,0},{0,-1},{0,1}};
    int[][] dist = new int[filas][cols];
    for (int[] fila : dist) Arrays.fill(fila, Integer.MAX_VALUE);
    dist[origen[0]][origen[1]] = 0;

    PriorityQueue<int[]> pq = new PriorityQueue<>(Comparator.comparingInt(x -> x[2]));
    pq.offer(new int[]{origen[0], origen[1], 0});         // {fila, col, distancia}

    while (!pq.isEmpty()) {
        int[] a = pq.poll();
        int f = a[0], c = a[1], d = a[2];
        if (d > dist[f][c]) continue;                     // obsoleto
        for (int[] dir : dirs) {
            int nf = f + dir[0], nc = c + dir[1];
            if (nf < 0 || nf >= filas || nc < 0 || nc >= cols) continue;
            int nueva = dist[f][c] + costos[nf][nc];
            if (nueva < dist[nf][nc]) { dist[nf][nc] = nueva; pq.offer(new int[]{nf, nc, nueva}); }
        }
    }
    return dist;
}
```

---

## PriorityQueue — turnos por prioridad dinámica

Usar cuando el orden de jugadores cambia en runtime (iniciativa, puntaje, velocidad).

```java
PriorityQueue<Player> turns = new PriorityQueue<>(
    Comparator.comparingInt(Player::getInitiative).reversed());   // mayor primero
// actualizar prioridad: extraer, modificar, reinsertar
Player p = turns.poll(); p.changeInitiative(delta); turns.offer(p);
```

Para un orden de turnos **fijo** (por orden de alta) no hace falta `PriorityQueue`: alcanza un índice rotativo
(`(current + 1) % n`, saltando eliminados) en el `Game`.

---

## Checklist algoritmos de tablero

- [ ] La matriz `visto` se reinicia antes de cada BFS/DFS (no reutilizar entre llamadas)
- [ ] Límites de la grilla validados antes de indexar `grilla[nf][nc]` (sin `ArrayIndexOutOfBounds`)
- [ ] BFS (no DFS) cuando se necesita el camino **mínimo** sin pesos
- [ ] Dijkstra (no BFS) cuando los costos de movimiento son **distintos**; descarta obsoletos
- [ ] `PriorityQueue` para turnos dinámicos; índice rotativo para turnos fijos
- [ ] Tests cubren: origen = destino, destino inalcanzable, grilla 1×1, sin obstáculos (suman cobertura de rama)
