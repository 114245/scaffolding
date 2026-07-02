---
description: "Buenas prácticas estructurales de código Java (SOLID, selección de colecciones y algoritmos, antipatrones) aplicables a todo el backend, en especial al dominio del juego."
globs: "src/**/*.java"
alwaysApply: true
---

# rules/07-java-code.md — Código Java: SOLID, colecciones y algoritmos

Estas reglas son **no negociables** y aplican a **todo** el Java del backend, con foco en el **dominio del juego**
(`domain/`) donde vive la lógica algorítmica. El examen es un juego y valora la selección correcta de estructuras y
algoritmos, además de un diseño limpio (SOLID) que además hace el código testeable para llegar al 95%.

> Complementa `06-design-patterns.md` (qué patrón aplicar) y `game-engine-modeling.md` (cómo modelar el juego).
> Acá está el **cómo escribir el Java** por debajo: responsabilidades, estructuras de datos y algoritmos.

---

## Diseño y arquitectura (SOLID)

- **SRP**: una clase = una razón para cambiar. La lógica del juego **no** conoce HTTP, JPA ni `System.out`.
  `Scanner`/`System.out`/`System.in` **nunca** aparecen en clases de lógica.
- **DIP**: toda dependencia que deba ser testeable se recibe **por constructor como interfaz**, nunca se instancia con
  `new` adentro. El caso arquetípico del juego es el **azar**: `Die` es una interfaz inyectada, jamás `new Random()`
  disperso (ver `06-design-patterns.md`).
- **OCP**: comportamientos que varían (zonas, cartas, reglas) se extienden con nuevas implementaciones de una interfaz
  (Strategy), no editando un `switch` gigante.
- **Composición sobre herencia**: preferir `has-a` sobre `is-a` salvo que el enunciado lo exija.
- Atributos siempre `private`. Inmutabilidad donde se pueda (campos `final`, no exponer colecciones internas mutables).

---

## Colecciones — selección obligatoria

| Necesidad | Usar | Prohibido |
|---|---|---|
| Verificar existencia / pertenencia | `HashSet` O(1) | búsqueda lineal en lista |
| Contar / agrupar / lookup por clave | `HashMap<K,V>` O(1) | dos `for` anidados |
| Claves ordenadas | `TreeMap` O(log N) | ordenar a mano repetidamente |
| Lista general / acceso por índice | `ArrayList` | `LinkedList` para acceso aleatorio |
| Prioridades / turnos dinámicos | `PriorityQueue` | lista + `sort` repetido |
| Cola FIFO (BFS, turnos por orden) | `ArrayDeque` | `LinkedList` como cola (más lento) |

Si el tamaño es conocido, pre-dimensionar: `new HashMap<>(expectedSize, 0.75f)`, `new ArrayList<>(expectedSize)`.
Para cálculo intensivo usar primitivos (`int[]`) en vez de wrappers (`List<Integer>`).

> En el juego: el **lookup de efecto por tipo de zona** es `HashMap<ZoneType, ZoneEffect>` (Registry), no un `switch`;
> el **orden de turnos por prioridad** (iniciativa, puntaje) es `PriorityQueue`, no reordenar una lista cada vez.

---

## Algoritmos — lo que nunca se hace a mano

- **Ordenamiento manual** (bubble/selection/insertion): prohibido. Usar `Collections.sort()` / `Arrays.sort()`.
- **Mezcla aleatoria manual**: prohibido. Usar `Collections.shuffle()` (Fisher-Yates, O(N)).
- **Búsqueda binaria manual**: usar `Arrays.binarySearch()`.
- **Bucles O(N²)** para conteo/membresía: prohibido. Usar `HashMap`/`HashSet`.
- **Múltiples pasadas** donde una alcanza: prohibido.
- **Concatenación de `String` en bucles**: prohibido. Usar `StringBuilder`.
- **Punto medio sin protección de overflow**: prohibido `(lo + hi) / 2`. Usar `lo + (hi - lo) / 2`.

Para tableros/grillas con caminos, vecindad, zonas conectadas o turnos por prioridad, ver la skill
`game-algorithms.md` (BFS, Dijkstra, `PriorityQueue`).

---

## Antipatrones con código de referencia

```java
// ❌ Dependencia oculta — no inyectable (rompe testeo y cobertura)
public class Game {
    private Random r = new Random();        // ✅ inyectar Die por constructor
}

// ❌ I/O en lógica de negocio
public void play() {
    System.out.println(state());            // la presentación va en el controller/DTO, no en el dominio
}

// ❌ O(N²) innecesario
for (Player a : players)
    for (Player b : players)
        if (a.getPosition() == b.getPosition()) ...;  // usar Map<Position, Player>

// ❌ switch gigante de comportamiento — usar Strategy + Registry
switch (zoneType) { case TRAP: ...; case BOOST: ...; }

// ❌ Concatenación en bucle
String r = ""; for (String s : log) r += s;  // usar StringBuilder

// ❌ Overflow en punto medio
int mid = (lo + hi) / 2;                     // usar lo + (hi - lo) / 2
```

---

## Checklist código Java

- [ ] Cada clase con una sola responsabilidad; dominio del juego sin HTTP/JPA/`System.out`
- [ ] Dependencias testeables (azar/servicios) inyectadas por constructor como interfaz, sin `new` interno
- [ ] Comportamientos variables como Strategy, no `switch` gigante (OCP)
- [ ] Estructura de datos elegida por complejidad (Set/Map/PriorityQueue), no lista + bucle
- [ ] Sin ordenamiento/mezcla/búsqueda binaria a mano; usar `Collections`/`Arrays`
- [ ] Sin O(N²) para conteo/membresía; `StringBuilder` en bucles; punto medio sin overflow
- [ ] Atributos `private`; colecciones internas no expuestas mutables
