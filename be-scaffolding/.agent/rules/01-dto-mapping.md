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
public class LoanRequestDTO {
    @NotNull private Long memberId;
    @NotNull private Long bookId;
    @NotNull private LocalDate loanDate;
    private String notes;
}
```

---

## snake_case en el wire — el punto que más se rompe

El enunciado decide cómo viajan los nombres por la API. Java usa camelCase; varios enunciados exigen **snake_case en el JSON** (`fecha_prestamo`, `socio_id`, `nombre_completo`, `precio_total`).

**Esto NO lo resuelve ModelMapper.** ModelMapper mapea campo Java ↔ campo Java. La forma del JSON la decide Jackson. Una forma válida:

**Por campo, con `@JsonProperty` (preciso, recomendado cuando solo algunos campos difieren):**

```java
public class OrderRequestDTO {
    @JsonProperty("fecha_pedido")  private LocalDateTime orderDate;      // campo Java en inglés
    @JsonProperty("fecha_entrega") private LocalDateTime deliveryDate;   // JSON en el idioma del enunciado
    @JsonProperty("precio_total")  private BigDecimal totalPrice;
}
```

> ⚠️ Regla de decisión: si el enunciado muestra un JSON de ejemplo con `snake_case`, los **campos Java siguen en camelCase** y se traduce con `@JsonProperty`. Nunca nombrar el campo Java `nombre_completo`.

> ⚠️ **No usar `@JsonNaming`/`SnakeCaseStrategy` por clase, ni "por las dudas".** Solo `@JsonProperty` campo por campo,
> y **solo si el enunciado pide snake_case explícitamente**. Motivo (caso real de un examen): un `@JsonNaming` puesto
> preventivamente entró en conflicto con el `ObjectMapper` global registrado en `MappersConfig` (que no tenía
> `SnakeCaseStrategy`) — el JSON que realmente viajaba terminó siendo camelCase pese a la anotación, y el frontend,
> que sí esperaba snake_case, quedó con campos `undefined` de forma silenciosa (sin error 4xx/5xx, sin excepción:
> simplemente el campo no llegaba). Costó horas de debugging porque nadie sospechaba de la anotación puesta "por
> completitud". Si el DTO no tiene un requisito explícito de casing en el enunciado, **no tocar el casing del wire.**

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
Loan entity = modelMapper.map(dto, Loan.class);
LoanResponseDTO out = modelMapper.map(entity, LoanResponseDTO.class);
```

**Cuándo NO confiar en ModelMapper y mapear a mano:**

- Cuando el DTO trae `memberId` (Long) pero la entidad necesita un `Member` (objeto): ModelMapper no sabe ir a la BD a buscarlo. El service hace `memberRepository.findById(dto.getMemberId())` y lo setea explícitamente.
- Relaciones anidadas o cálculos. Ante la duda, mapeo manual explícito: es más largo pero no falla silenciosamente.

```java
// Request trae IDs → el service resuelve las entidades reales
Member member = memberRepository.findById(dto.getMemberId())
        .orElseThrow(() -> new ResourceNotFoundException("El socio no existe"));
Book book = bookRepository.findById(dto.getBookId())
        .orElseThrow(() -> new ResourceNotFoundException("El libro no existe"));
loan.setMember(member);
loan.setBook(book);
```

---

## Checklist DTO

- [ ] Ningún campo Java se llama en snake_case; la traducción va por `@JsonProperty` (nunca `@JsonNaming` — ver nota abajo)
- [ ] El JSON producido coincide carácter por carácter con el ejemplo del enunciado
- [ ] Request y response son DTOs separados si su forma difiere
- [ ] Los IDs del request se resuelven a entidades en el service (no se confía en ModelMapper para eso)
- [ ] ModelMapper en `STRICT` para evitar mapeos accidentales
