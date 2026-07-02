---
description: "Manejo de errores con GlobalExceptionHandler, validación @Valid y códigos HTTP correctos (4XX no 5XX)."
globs: "src/main/java/**/*.java"
alwaysApply: true
---

# rules/03-error-handling.md — Manejo de errores

Estas reglas son **no negociables**. Varios enunciados penalizan explícitamente devolver **5XX** ante una validación: una validación fallida SIEMPRE es **4XX**.

---

## Dos niveles de validación

1. **Formato (sintáctica)** — en el DTO, con anotaciones Jakarta, disparada por `@Valid` en el controller. Falla → `MethodArgumentNotValidException` → **400**.
2. **Reglas de negocio (semántica)** — en el service, con `if` que lanzan excepciones de dominio. Falla → excepción propia → **400** o **404** según corresponda.

```java
// Controller — valida formato
@PostMapping
public ResponseEntity<LoanResponseDTO> create(@Valid @RequestBody LoanRequestDTO dto) {
    return ResponseEntity.ok(loanService.create(dto));
}
```

```java
// Service — valida negocio
if (loanRepository.existsByMemberIdAndStatus(memberId, "ACTIVE")) {
    throw new BusinessRuleException("El socio ya tiene un préstamo activo");   // mensaje al usuario en español
}
```

---

## Excepciones de dominio

Definir excepciones propias que extiendan `RuntimeException`:

```java
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String msg) { super(msg); }
}
public class BusinessRuleException extends RuntimeException {
    public BusinessRuleException(String msg) { super(msg); }
}
```

- `ResourceNotFoundException` → **404** (partida/usuario/recurso inexistente).
- `BusinessRuleException` → **400** (regla violada: no es tu turno, partida ya iniciada, tirada ilegal, etc.).
- `InvalidCredentialsException` → **401** (login inválido). Ver `05-security.md`.
- `ForbiddenAccessException` → **403** (autenticado pero el recurso es de otro usuario — ownership). Ver `05-security.md`.

> Algunos enunciados piden 400 incluso para "no existe" (ej. un mensaje como `"Member o Book no existen"` exigido como 400). **El enunciado manda sobre el código.** Leer el mensaje y código exactos y respetarlos al pie de la letra — el texto del mensaje suele evaluarse.

---

## GlobalExceptionHandler

Un único `@RestControllerAdvice` mapea cada excepción a su código + body JSON consistente:

```java
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex) {
        String msg = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getField() + ": " + e.getDefaultMessage())
                .collect(Collectors.joining(", "));
        return build(HttpStatus.BAD_REQUEST, msg);
    }

    @ExceptionHandler(BusinessRuleException.class)
    public ResponseEntity<ApiError> handleNegocio(BusinessRuleException ex) {
        return build(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(ResourceNotFoundException ex) {
        return build(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(InvalidCredentialsException.class)   // login inválido → 401
    public ResponseEntity<ApiError> handleCreds(InvalidCredentialsException ex) {
        return build(HttpStatus.UNAUTHORIZED, ex.getMessage());
    }

    @ExceptionHandler(ForbiddenAccessException.class)          // recurso ajeno → 403
    public ResponseEntity<ApiError> handleForbidden(ForbiddenAccessException ex) {
        return build(HttpStatus.FORBIDDEN, ex.getMessage());
    }

    @ExceptionHandler(Exception.class)  // red de seguridad — SOLO lo no previsto
    public ResponseEntity<ApiError> handleGeneric(Exception ex) {
        return build(HttpStatus.INTERNAL_SERVER_ERROR,
                "Ocurrió un error inesperado al procesar la solicitud");
    }

    private ResponseEntity<ApiError> build(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(new ApiError(status.value(), message));
    }
}
```

Body de error consistente:
```java
@Data
@AllArgsConstructor
public class ApiError {
    private int status;
    private String message;
}
```

Produce:
```json
{ "status": 400, "message": "El socio ya tiene un préstamo activo" }
```

---

## Anti-patrón que causa 5XX por accidente

- Lanzar `RuntimeException` genérica sin handler específico → cae en el `handleGeneric` → **500**. Por eso toda regla de negocio usa una excepción de dominio **con su `@ExceptionHandler`**.
- `findById().get()` sin `orElseThrow` → `NoSuchElementException` → **500**. Siempre `orElseThrow(() -> new ResourceNotFoundException(...))`.
- No poner `@Valid` → las anotaciones del DTO no se ejecutan y el error aparece más abajo como 500.

---

## Checklist errores

- [ ] `@Valid` en cada `@RequestBody` que tenga validaciones
- [ ] Cada regla de negocio lanza una excepción de dominio (no `RuntimeException` cruda)
- [ ] Cada excepción de dominio tiene su `@ExceptionHandler` con el código correcto
- [ ] Ninguna validación termina en 5XX
- [ ] Mensajes y códigos coinciden EXACTAMENTE con el enunciado
- [ ] `findById` siempre con `orElseThrow`, nunca `.get()` pelado
