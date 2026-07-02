---
description: "Entidades JPA, relaciones, claves y uso de Lombok en el modelo de dominio."
globs: "src/main/java/**/entity/**/*.java"
alwaysApply: true
---

# rules/02-entities-jpa.md — Entidades JPA

Estas reglas son **no negociables**.

---

## Anatomía de una entidad

```java
@Entity
@Table(name = "loans")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class Loan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id")
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "book_id")
    private Book book;

    @Column(nullable = false)
    private LocalDate loanDate;

    private LocalDate returnDate;
    private String notes;
    private String status;
}
```

Reglas:
- Atributos siempre `private`.
- `@Id` + `@GeneratedValue(strategy = IDENTITY)` salvo que el enunciado fije IDs (ver nota sobre `data.sql` abajo).
- Nombres de tabla/columna que matcheen el `data.sql` del enunciado: si el `data.sql` inserta en `socios (nombre_completo)`, la entidad usa `@Table(name="socios")` y la columna mapea a `nombre_completo`.

---

## Lombok — qué usar

| Anotación | Uso |
|---|---|
| `@Getter @Setter` | siempre |
| `@NoArgsConstructor` | obligatorio para JPA |
| `@AllArgsConstructor` | conveniente para tests/builder |
| `@Builder` | útil para construir entidades en tests |
| `@RequiredArgsConstructor` | en services, NO en entidades |

> ⚠️ Evitar `@Data` en entidades JPA: genera `equals`/`hashCode`/`toString` sobre todos los campos, incluidas relaciones LAZY → riesgo de `LazyInitializationException` y recursión infinita en relaciones bidireccionales. En entidades preferir `@Getter @Setter` explícitos. `@Data` sí es válido en DTOs.

---

## Relaciones — el terreno donde está la dificultad real

Mapa rápido de decisión:

| Situación en el enunciado | Anotación |
|---|---|
| Situación en el enunciado | Anotación |
|---|---|
| "un préstamo tiene un socio", "un pedido de un cliente" | `@ManyToOne` (lado dueño, con `@JoinColumn`) |
| "un pedido tiene muchos ítems" | `@OneToMany(mappedBy=...)` en el padre |
| "el socio con el préstamo más reciente" (1 a 1 conceptual) | `@ManyToOne` o `@OneToOne` según cardinalidad real |
| relación con datos extra (ej. fecha, cantidad) | entidad intermedia con dos `@ManyToOne` |

Patrón bidireccional padre/hijo (ej. Order ↔ OrderItem):
```java
// Padre
@OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
private List<OrderItem> items = new ArrayList<>();

// Hijo (lado dueño de la FK)
@ManyToOne(fetch = FetchType.LAZY)
@JoinColumn(name = "order_id")
private Order order;
```

Reglas de relaciones:
- El **lado dueño** es el que tiene `@JoinColumn` (la FK). El inverso usa `mappedBy`.
- `fetch = LAZY` por defecto en `@ManyToOne` y `@OneToMany` para no traer todo el grafo. Cargar explícitamente lo que el response necesite (en el service, dentro de la transacción).
- `cascade`/`orphanRemoval` solo cuando el ciclo de vida del hijo depende del padre (composición real, como OrderItem dentro de Order).
- Inicializar las colecciones (`= new ArrayList<>()`) para evitar NPE.
- Cuidado con la **recursión en serialización**: si la relación es bidireccional y ambos lados se serializan, usar DTOs (preferido) o `@JsonManagedReference`/`@JsonIgnore`. Como el controller solo expone DTOs, esto normalmente no aparece — pero si serializás una entidad por error, explota acá.

---

## Persistir el estado del JUEGO (no memoria, no datos fijos)

El examen desaprueba directo si el backend **no persiste las entidades del juego** o funciona con estructuras en
memoria / datos simulados. El estado de la partida vive en la BD, no en un `static`, un `Map` de servicio ni un singleton.

- La entidad `Game` guarda `state`, turno actual, dueño (`owner`), y sus jugadores/posiciones/vidas.
- Los jugadores de una partida se persisten como `@OneToMany(cascade = ALL, orphanRemoval = true)` (composición: un
  `Player` de una partida no existe sin ella). El tablero/casillas: `@OneToMany` si tienen estado por partida, o se
  regenera desde reglas si es determinista.
- Cada jugada **recarga** la partida del repositorio, aplica la lógica de dominio y hace `save()` del nuevo estado.

**Enums del juego** (`GameState`, `ZoneType`) se persisten como texto legible, nunca como ordinal:

```java
@Enumerated(EnumType.STRING)      // "IN_PROGRESS", no 1 → estable ante reordenar el enum
@Column(nullable = false)
private GameState state;
```

> Separar el **dominio POJO** (lógica de juego, sin JPA) de la **entidad JPA** (persistencia) es válido y recomendado
> (ver `skills/game-engine-modeling.md`). Si el enunciado es simple, la entidad puede llevar la lógica directamente;
> si es rico, mantené el dominio como POJO y mapealo a/desde la entidad.

---

## data.sql con IDs fijos

Varios enunciados traen `data.sql` con IDs explícitos (`VALUES (1, ...)`). Para que H2 no choque con la secuencia:
- `application.properties`: `spring.jpa.hibernate.ddl-auto=create-drop` y `spring.sql.init.mode=always`.
- Asegurar que el `data.sql` corra **después** de crear el schema: `spring.jpa.defer-datasource-initialization=true`.
- Con `GenerationType.IDENTITY` e IDs insertados a mano, H2 normalmente continúa la secuencia; si hay colisión, considerar `GenerationType.SEQUENCE` o dejar que el enunciado mande.

---

## Checklist entidad

- [ ] `@NoArgsConstructor` presente
- [ ] Sin `@Data` en entidades (sí `@Getter @Setter`)
- [ ] Tabla y columnas matchean el `data.sql` del enunciado
- [ ] Lado dueño con `@JoinColumn`, inverso con `mappedBy`
- [ ] Colecciones inicializadas
- [ ] `fetch = LAZY` salvo necesidad justificada
- [ ] Ninguna entidad se serializa directamente al cliente (solo DTOs)
