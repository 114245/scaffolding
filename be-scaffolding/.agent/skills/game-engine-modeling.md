---
name: game-engine-modeling
description: "Modelar el motor de un juego de tablero por turnos en Spring Boot con identificadores en inglés: Board, Cell/Zone, Die, Player, Game, orden de turnos, victoria y desempate, con persistencia real, patrones y diseño escalable (agregar reglas con mínimo impacto). Usar cuando el enunciado es un juego (no un CRUD)."
---

# skills/game-engine-modeling.md — Motor de juego de tablero por turnos

El recuperatorio es un **juego integrador**, no un CRUD. El examen corrige que las **reglas centrales** estén bien
(vidas, tablero, zonas especiales, dados, turnos, victoria, **desempate**) y **especialmente el diseño y la
escalabilidad**: incorporar reglas nuevas con el menor impacto y extender sin modificar lo existente (**OCP**), porque
**a mitad de examen pueden cambiar/agregar requerimientos**.

> **Código en inglés** (ver `00-spring-architecture.md`): `Game`, `Player`, `Board`, `Cell`, `Die`, `ZoneEffect`,
> `GameState`, `TurnService`… Solo los mensajes al usuario van en español. Los valores y reglas concretas los transcribe
> el usuario y el agente los traduce (ver `spring-exam-workflow.md` Paso 0). Patrones: `rules/06-design-patterns.md`.

---

## 1. Separar dominio de infraestructura

Dos capas distintas (error común mezclarlas):

- **Dominio del juego** (`domain/` o `model/`): POJOs con la lógica — `Board`, `Cell`, `Player`, `Die`, `Game`,
  `GameState`, estrategias de zona. **Sin anotaciones Spring, sin JPA en la lógica.** Es lo que se testea sin mocks y
  concentra la cobertura.
- **Persistencia** (`entity/`): entidades JPA que guardan el estado de la partida. Pueden ser las mismas clases si el
  enunciado es simple, o entidades separadas que reflejan el dominio.

Primero hacé que el juego **funcione y se testee como POJOs**; después lo cableás a JPA y al controller.

---

## 2. Tablero y zonas — Strategy + Registry (para escalar)

El tablero es una secuencia de casillas; algunas tienen efecto especial. Cada tipo de zona es una **Strategy**,
resuelta por un **Registry** (ver `06-design-patterns.md`). Así **agregar una zona nueva = agregar una clase**, sin
tocar el motor.

```java
public enum ZoneType { NORMAL, TRAP, BOOST, /* … los del enunciado */ }

public class Board {
    private final List<ZoneType> cells;          // índice = posición
    public Board(int size) {
        this.cells = new ArrayList<>(Collections.nCopies(size, ZoneType.NORMAL));
    }
    public void setZone(int pos, ZoneType type) { cells.set(pos, type); }
    public ZoneType zoneAt(int pos) { return cells.get(pos); }
    public int size() { return cells.size(); }
}
```

Al caer en una casilla se aplica el efecto de su zona vía la estrategia correspondiente. **Cada zona = un test.**

> Zonas "que nunca se usan" = falta grave. Si el enunciado define una zona, tiene que **sembrarse** en el tablero
> (Factory) y **ejercerse** en un test. Verificá que cada tipo de zona realmente se alcanza en el juego.

---

## 3. Dados — interfaz para controlar el azar

El dado va **detrás de una interfaz** (`Die`) para respetar los valores del enunciado y **testear determinista**.

```java
public interface Die { int roll(); }

public class SixSidedDie implements Die {
    private final Random random = new Random();
    public int roll() { return random.nextInt(6) + 1; }
}
// test: Die die = () -> 5;   // sin azar, resultado fijo
```

Nunca `new Random()` disperso: no se puede testear y rompe la cobertura de las ramas que dependen de la tirada.

---

## 4. Vidas, turnos, victoria y desempate — el corazón

Modelar cada regla del enunciado explícitamente y **testear su borde**:

- **Vidas** (`lives`): valor inicial del enunciado. `loseLife()` no baja de 0; un jugador con 0 vidas queda eliminado.
- **Turnos** (`TurnService` / `nextTurn()`): orden explícito y rotación; salta jugadores eliminados.
- **Movimiento**: aplicar la tirada, resolver la zona de destino. Cuidado con **pasarse del final** (¿rebota? ¿se
  queda? ¿debe caer exacto? — lo dice el enunciado). Test de cada caso.
- **Victoria**: la condición del enunciado (llegar al final, último con vidas, mayor puntaje…). Al cumplirse →
  `state = FINISHED` y se fija el ganador.
- **Desempate** (`tiebreak`): regla explícita cuando varios cumplen a la vez. **Es lo que más se olvida** y el examen
  lo lista como falta. Modelalo y testealo con un escenario de empate real.

```java
public void applyRoll(Player player, int value) {
    int target = player.getPosition() + value;
    if (target >= board.size()) { /* regla de "pasarse" del enunciado */ }
    player.moveTo(target);
    zoneEffectRegistry.forType(board.zoneAt(player.getPosition())).apply(player, this);
    if (meetsWinCondition(player)) finish(player);
    else nextTurn();
}
```

---

## 5. Persistencia REAL — no memoria, no datos simulados

El examen desaprueba directo si el backend **no persiste** las entidades del juego o funciona con estructuras en
memoria / datos fijos. La partida y su estado viven en la BD.

- `Game` es (o se mapea a) una `@Entity`: guarda estado, turno actual, jugadores, posiciones, vidas, dueño.
- Cada jugada **recarga** la partida del repositorio, aplica la lógica de dominio y hace **`save()`** del nuevo estado.
  No guardar el estado en un campo `static`, un `Map` en memoria ni un singleton.

```java
@Transactional
public GameResponseDTO playTurn(Long gameId, Long authenticatedUserId) {
    Game game = gameRepository.findById(gameId)                     // 1. cargar estado real de la BD
            .orElseThrow(() -> new ResourceNotFoundException("La partida no existe"));
    checkOwnership(game, authenticatedUserId);                      // 2. ownership (ver 05-security)
    game.playCurrentTurn();                                         // 3. lógica de dominio
    Game saved = gameRepository.save(game);                        // 4. PERSISTIR el nuevo estado
    return modelMapper.map(saved, GameResponseDTO.class);
}
```

> Test de que persiste: `verify(gameRepository).save(...)` — guardar el estado del juego ES el comportamiento.

---

## 6. Orden de construcción (juego)

1. **Dominio POJO**: `Board`, `Cell`/`ZoneType`, `Die`, `Player`, `Game`, `GameState`, estrategias de zona. Testear
   cada regla como POJO (máxima cobertura, sin mocks).
2. **Factory** que arma la partida completa (tablero + zonas + jugadores + turno inicial).
3. **Entities** JPA y repositorios para persistir la partida (`02-entities-jpa.md`).
4. **DTOs** request/response del juego, sin exponer entidades (`05-security.md`).
5. **Service** `@Transactional`: cargar → validar (turno, estado, ownership) → aplicar dominio → persistir.
6. **Controller**: endpoints del juego, `@Valid`, identidad del token (no del body).
7. **Ownership** sobre la auth existente (`05-security.md`) y **tests** hasta el mínimo (`04-testing.md`, `coverage-95.md`).

---

## 7. Diseño escalable + "segunda parte del trabajo"

El enunciado valora que la arquitectura permita **agregar reglas con mínimo impacto** y anticipe **cambios a mitad de
examen**. Concretamente: nuevas zonas/reglas/condiciones como clases nuevas registradas (Strategy+Registry, CoR), no
editando un `switch`. Si un cambio te obliga a tocar el motor, revisá el diseño (`06-design-patterns.md`).

La "segunda parte" suele ser la capa que integra el juego con API/seguridad/persistencia (crear partida por usuario,
jugar turnos autenticado, consultar estado). No dejes el motor "suelto": tiene que estar **cableado end-to-end** y con tests.

---

## Checklist motor de juego

- [ ] Identificadores en **inglés**; dominio POJO testeable, separado de JPA/Spring
- [ ] Tablero con zonas; **cada tipo de zona se siembra y se ejerce**; agregar zona = una clase nueva (OCP)
- [ ] Dado detrás de interfaz → tests deterministas
- [ ] Vidas, turnos, movimiento (incl. "pasarse"), victoria y **desempate** modelados y testeados en su borde
- [ ] Estado de partida con enum + transiciones validadas (State)
- [ ] Partida creada por Factory; estado **persistido en BD** (no memoria/estático); cada jugada hace `save()`
- [ ] Juego cableado end-to-end con API + ownership; diseño preparado para requerimientos nuevos
