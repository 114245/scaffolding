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
@Table(name = "prestamos")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class Prestamo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "socio_id")
    private Socio socio;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "libro_id")
    private Libro libro;

    @Column(nullable = false)
    private LocalDate fechaPrestamo;

    private LocalDate fechaDevolucion;
    private String observaciones;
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

Patrón bidireccional padre/hijo (ej. Pedido ↔ ItemPedido):
```java
// Padre
@OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true)
private List<ItemPedido> items = new ArrayList<>();

// Hijo (lado dueño de la FK)
@ManyToOne(fetch = FetchType.LAZY)
@JoinColumn(name = "pedido_id")
private Pedido pedido;
```

Reglas de relaciones:
- El **lado dueño** es el que tiene `@JoinColumn` (la FK). El inverso usa `mappedBy`.
- `fetch = LAZY` por defecto en `@ManyToOne` y `@OneToMany` para no traer todo el grafo. Cargar explícitamente lo que el response necesite (en el service, dentro de la transacción).
- `cascade`/`orphanRemoval` solo cuando el ciclo de vida del hijo depende del padre (composición real, como ItemPedido dentro de Pedido).
- Inicializar las colecciones (`= new ArrayList<>()`) para evitar NPE.
- Cuidado con la **recursión en serialización**: si la relación es bidireccional y ambos lados se serializan, usar DTOs (preferido) o `@JsonManagedReference`/`@JsonIgnore`. Como el controller solo expone DTOs, esto normalmente no aparece — pero si serializás una entidad por error, explota acá.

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
