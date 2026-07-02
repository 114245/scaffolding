---
description: "Patrones de diseño para escalabilidad del juego (Strategy, State, Factory, Registry, Chain of Responsibility) con identificadores en inglés, mapeados a conceptos del juego y alineados al repo de patrones de la cátedra. El objetivo: incorporar nuevas reglas con el MENOR impacto posible."
globs: "src/main/java/**/*.java"
alwaysApply: true
---

# rules/06-design-patterns.md — Patrones de diseño y escalabilidad

El examen **valora especialmente el diseño y la escalabilidad**. Textual del enunciado de la cátedra: la arquitectura
debe permitir *"incorporar nuevas reglas con el menor impacto posible sobre el código existente"* y *"extender
funcionalidades sin necesidad de modificar componentes ya implementados"* (**Open/Closed Principle**). Además, **a
mitad del examen pueden agregar o cambiar requerimientos** → hay que preverlo desde el diseño.

Los patrones no son decoración: son la herramienta para lograr esa extensibilidad y, de paso, mejoran la testeabilidad
(clave para la cobertura). Un `if/else`/`switch` gigante con toda la lógica del juego es exactamente lo que hay que evitar.

> **Código en inglés** (ver `00-spring-architecture.md`): `Game`, `Player`, `Board`, `Die`, `Cell`, `ZoneEffect`,
> `GameState`, etc. Solo los mensajes de cara al usuario van en español.

> **Repo de referencia de la cátedra**: `C:\dev\BE-EXAMPLE-design-patterns` — una carpeta por patrón (`strategy/`,
> `state/`, `factory-method/`, `abstract-factory/`, `chain-of-responsibility/`, `command/`, `observer/`,
> `template-method/`, `builder/`, …), cada una con `README.md` (Intent/Motivation/Applicability/Structure) y código de
> ejemplo en inglés (`ar.edu.utn.frc.tup.p4`). Ante la duda de cómo estructurar un patrón, mirar ahí y replicar el estilo.

---

## Principio rector: OCP para "nuevas reglas con mínimo impacto"

Diseñar de modo que **agregar una regla nueva = agregar una clase nueva**, no editar clases existentes:

- Cada comportamiento variable (tipo de casilla/zona, tipo de carta, efecto, tipo de dado, condición de victoria)
  detrás de una **interfaz**; cada variante es una **clase**. Sumar una variante = una clase más + registrarla.
- Un **Registry** (mapa clave→estrategia) resuelve cuál usar, así el código que la invoca **no cambia** al aparecer
  una variante nueva.
- Si a mitad de examen piden "una zona nueva que hace X" o "una regla de desempate distinta", el cambio debe ser
  **aditivo**: nueva clase `NewZoneEffect implements ZoneEffect`, registrarla, y listo. Si eso te obliga a tocar un
  `switch` o el service, el diseño no cumple el criterio evaluado.

---

## Strategy — comportamientos intercambiables

**Cuándo:** tipos de casilla/zona con efecto distinto, reglas de movimiento, tipos de carta, modos de dado. Ver
`C:\dev\BE-EXAMPLE-design-patterns\strategy` (y `builder/` usa `EqualizerStrategy` como ejemplo concreto).

```java
public interface ZoneEffect {
    void apply(Player player, Game game);
}

public class TrapZone implements ZoneEffect {
    public void apply(Player player, Game game) { player.loseLife(1); }
}
public class BoostZone implements ZoneEffect {
    public void apply(Player player, Game game) { player.advance(3); }
}
```

Cada estrategia es un POJO chico → un test directo por estrategia cubre su rama entera. **El azar es Strategy/interfaz**:

```java
public interface Die { int roll(); }
public class RandomDie implements Die {
    private final Random random = new Random();
    public int roll() { return random.nextInt(6) + 1; }   // 1..6
}
// en test: Die die = () -> 4;   // determinista, sin azar
```

---

## State — estados del juego/turno con transiciones

**Cuándo:** la partida tiene estados (`WAITING_PLAYERS`, `IN_PROGRESS`, `FINISHED`) o el turno tiene fases y las
acciones válidas dependen del estado. Evita `if (state == X && ...)` desparramado. Ver
`C:\dev\BE-EXAMPLE-design-patterns\state`.

```java
public enum GameState { WAITING_PLAYERS, IN_PROGRESS, FINISHED }

// transición válida centralizada; acción en estado inválido → excepción de dominio (400)
public void start() {
    if (state != GameState.WAITING_PLAYERS)
        throw new BusinessRuleException("La partida ya fue iniciada");
    this.state = GameState.IN_PROGRESS;
}
```

Para lógica de estado más rica, `GameState` como interfaz con una clase por estado (State clásico del repo) es válido;
para el examen el `enum` + validación de transición suele alcanzar y es más simple de cubrir. El enum se persiste con
`@Enumerated(EnumType.STRING)` (ver `02-entities-jpa.md`).

---

## Factory / Factory Method — construir el juego/tablero armado

**Cuándo:** crear una partida nueva implica armar el tablero + sembrar zonas especiales + inicializar jugadores con sus
vidas + fijar el turno inicial. Esa construcción va en una Factory, no en el controller ni disuelta en el service. Ver
`C:\dev\BE-EXAMPLE-design-patterns\factory-method` y `abstract-factory`.

```java
public class GameFactory {
    public static Game create(List<String> names, int boardSize) {
        Board board = new Board(boardSize);
        board.seedSpecialZones();                      // trampas/impulsos según reglas
        List<Player> players = names.stream()
                .map(n -> new Player(n, INITIAL_LIVES))
                .toList();
        return new Game(board, players, GameState.IN_PROGRESS);
    }
}
```

Ventaja: los tests arman partidas reproducibles en una línea (`GameFactory.create(...)`).

---

## Registry — lookup de estrategias por clave (clave para OCP)

**Cuándo:** ya tenés varias estrategias y necesitás resolver "qué efecto corresponde a este tipo de casilla". Un
`Map<Key, Strategy>` (o la inyección de Spring de todas las implementaciones) evita `switch` gigantes y hace el sistema
**extensible sin tocar el llamador**.

```java
@Component
public class ZoneEffectRegistry {
    private final Map<ZoneType, ZoneEffect> effects;

    // Spring inyecta todas las implementaciones; agregar una zona nueva NO cambia esta clase
    public ZoneEffectRegistry(List<ZoneEffect> all) {
        this.effects = all.stream().collect(toMap(ZoneEffect::type, e -> e));
    }
    public ZoneEffect forType(ZoneType type) {
        return effects.getOrDefault(type, new NormalZone());
    }
}
```

> Este es el corazón de la escalabilidad pedida: una zona/regla nueva se agrega como `@Component` y el Registry la toma
> sola. El service que la usa no se modifica.

---

## Chain of Responsibility — cadena de validaciones/reglas

**Cuándo:** antes de aplicar una jugada hay que validar varias reglas en orden (es el turno del jugador, la partida está
IN_PROGRESS, la tirada es legal, el jugador tiene vidas). Cada validador decide si pasa al siguiente o corta. Ver
`C:\dev\BE-EXAMPLE-design-patterns\chain-of-responsibility` (usa `SoundEffectHandler` como ejemplo).

```java
public interface MoveRule {
    void validate(MoveContext ctx);   // lanza excepción de dominio si no se cumple
}

public class IsPlayersTurn implements MoveRule {
    public void validate(MoveContext ctx) {
        if (!ctx.getGame().isTurnOf(ctx.getPlayer()))
            throw new BusinessRuleException("No es tu turno");
    }
}
// el service recorre la lista de reglas en orden antes de aplicar el efecto
rules.forEach(rule -> rule.validate(ctx));
```

Agregar una regla nueva = una clase `MoveRule` más en la lista (OCP). Alternativa simple y válida: las reglas como una
**lista** de validadores que el service recorre en orden.

---

## Cómo elegir — mapa rápido

| Forma en el enunciado | Patrón | Carpeta del repo cátedra |
|---|---|---|
| "cada tipo de casillero/zona/carta hace algo distinto" | **Strategy** (+ **Registry**) | `strategy/`, `builder/` |
| "la partida/turno tiene estados y acciones válidas según el estado" | **State** (enum+transiciones, o clases) | `state/` |
| "crear una partida arma el tablero, coloca zonas, inicializa jugadores" | **Factory / Factory Method** | `factory-method/`, `abstract-factory/` |
| "antes de jugar se validan varias reglas en orden" | **Chain of Responsibility** (o lista) | `chain-of-responsibility/` |
| "resolver un comportamiento por una clave/tipo" | **Registry** (`Map<Type,Strategy>`) | (Strategy + Map) |
| "ejecutar/deshacer acciones, encolar jugadas" | **Command** | `command/` |
| "notificar a varios cuando cambia el estado" | **Observer** | `observer/` |
| "un esqueleto de algoritmo con pasos que varían" | **Template Method** | `template-method/` |

---

## Checklist patrones y escalabilidad

- [ ] Agregar una regla/zona/carta nueva = **agregar una clase**, sin tocar el `switch`/service que la usa (OCP)
- [ ] Comportamientos intercambiables como **Strategy** con interfaz común; azar detrás de `Die`
- [ ] Estados de partida/turno con **enum + transiciones validadas** (o State), no `if` desparramados
- [ ] Construcción compleja de la partida en una **Factory**
- [ ] Lookup por clave con **Registry** (inyección de Spring / `Map`), sin `switch` gigante
- [ ] Validaciones de jugada como cadena/lista de reglas testeables (**CoR**)
- [ ] Identificadores en **inglés**; estructura alineada al repo `C:\dev\BE-EXAMPLE-design-patterns`
- [ ] Cada patrón aporta a la extensibilidad y a la testeabilidad; ninguno está forzado
