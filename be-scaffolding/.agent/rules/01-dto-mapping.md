---
description: "DTOs, mapeo con ModelMapper y manejo de snake_case/camelCase en el JSON de la API."
globs: "src/main/java/**/dto/**/*.java"
alwaysApply: true
---

# rules/01-dto-mapping.md — DTOs y mapeo

Estas reglas son **no negociables**.

---

## Principios de DTO

- Hay **DTOs de entrada** (request) y **DTOs de salida** (response). No reusar la misma clase para ambos si la forma difiere (los enunciados casi siempre difieren: el response anida objetos, el request manda solo IDs).
- Los DTOs llevan validación Jakarta (`@NotNull`, `@NotBlank`, `@Size`, `@PositiveOrZero`, etc.). Ver `03-error-handling.md`.
- Los DTOs **no** llevan lógica. Solo campos + anotaciones. Usar Lombok (`@Data` o `@Getter/@Setter` + `@NoArgsConstructor` + `@AllArgsConstructor`; agregar `@Builder` si conviene).

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrestamoRequestDTO {
    @NotNull private Long socioId;
    @NotNull private Long libroId;
    @NotNull private LocalDate fechaPrestamo;
    private String observaciones;
}
```

---

## snake_case en el wire — el punto que más se rompe

El enunciado decide cómo viajan los nombres por la API. Java usa camelCase; varios enunciados exigen **snake_case en el JSON** (`fecha_prestamo`, `socio_id`, `nombre_completo`, `precio_total`).

**Esto NO lo resuelve ModelMapper.** ModelMapper mapea campo Java ↔ campo Java. La forma del JSON la decide Jackson. Dos formas válidas:

**A) Por campo, con `@JsonProperty` (preciso, recomendado cuando solo algunos campos difieren):**
```java
public class PedidoRequestDTO {
    @JsonProperty("fecha_pedido")  private LocalDateTime fechaPedido;
    @JsonProperty("fecha_entrega") private LocalDateTime fechaEntrega;
    @JsonProperty("precio_total")  private BigDecimal precioTotal;
}
```

**B) Toda la clase en snake_case, con `@JsonNaming`:**
```java
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class PedidoRequestDTO {
    private LocalDateTime fechaPedido; // ←→ "fecha_pedido" en el JSON
    private BigDecimal precioTotal;    // ←→ "precio_total"
}
```

> ⚠️ Regla de decisión: si el enunciado muestra un JSON de ejemplo con `snake_case`, los **campos Java siguen en camelCase** y se traduce con `@JsonProperty`/`@JsonNaming`. Nunca nombrar el campo Java `nombre_completo`.

---

## ModelMapper — uso correcto

Registrar el bean una sola vez (en `config`):

```java
@Configuration
public class ModelMapperConfig {
    @Bean
    public ModelMapper modelMapper() {
        ModelMapper mapper = new ModelMapper();
        mapper.getConfiguration().setMatchingStrategy(MatchingStrategies.STRICT);
        return mapper;
    }
}
```

Uso en el service:
```java
Prestamo entity = modelMapper.map(dto, Prestamo.class);
PrestamoResponseDTO out = modelMapper.map(entity, PrestamoResponseDTO.class);
```

**Cuándo NO confiar en ModelMapper y mapear a mano:**
- Cuando el DTO trae `socioId` (Long) pero la entidad necesita un `Socio` (objeto): ModelMapper no sabe ir a la BD a buscarlo. El service hace `socioRepository.findById(dto.getSocioId())` y lo setea explícitamente.
- Relaciones anidadas o cálculos. Ante la duda, mapeo manual explícito: es más largo pero no falla silenciosamente.

```java
// Request trae IDs → el service resuelve las entidades reales
Socio socio = socioRepository.findById(dto.getSocioId())
        .orElseThrow(() -> new RecursoNoEncontradoException("Socio no existe"));
Libro libro = libroRepository.findById(dto.getLibroId())
        .orElseThrow(() -> new RecursoNoEncontradoException("Libro no existe"));
prestamo.setSocio(socio);
prestamo.setLibro(libro);
```

---

## Checklist DTO

- [ ] Ningún campo Java se llama en snake_case; la traducción va por `@JsonProperty`/`@JsonNaming`
- [ ] El JSON producido coincide carácter por carácter con el ejemplo del enunciado
- [ ] Request y response son DTOs separados si su forma difiere
- [ ] Los IDs del request se resuelven a entidades en el service (no se confía en ModelMapper para eso)
- [ ] ModelMapper en `STRICT` para evitar mapeos accidentales
