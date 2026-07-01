---
name: spring-exam-workflow
description: "Flujo paso a paso para resolver un enunciado de examen en Spring Boot: validar contrato, modelar, codificar capa por capa y testear. Usar ante cualquier enunciado de backend REST con Spring, después de transcribir con skills/exam-intake.md."
---

# skills/spring-exam-workflow.md — Flujo de resolución de examen Spring Boot

Workflow completo que el agente ejecuta ante un enunciado de backend Spring Boot. Pasos secuenciales. Aplica siempre las reglas de `rules/00..04`.

---

## Paso 0 — Validar el contrato (NO codificar todavía)

En el examen el enunciado se transcribe a mano de forma abreviada (ver `skills/exam-intake.md`): el agente
recibe taquigrafía, no la prosa completa. La tarea del Paso 0 NO es extraer de cero, sino **verificar que la
transcripción tenga todo lo crítico y completar lo inferible** — sin inventar lo que no se puede inferir.

El agente reconstruye y lista de vuelta, para que el usuario confirme:

**Entidades y campos** — expandidos desde la taquigrafía. Tablas/columnas matchean el `data.sql` si se transcribió.

**Relaciones** — inferidas de los FK (`-> Entidad`) y de las líneas `RELACIONES`. Si la cardinalidad o si la relación lleva datos extra no está clara, invocar `skills/business-logic-modeling.md` y, si sigue ambigua, **preguntar**.

**Endpoints** — método, ruta, query params, body, response, y por cada regla su código + mensaje.

**Reglas de negocio** — como lista numerada de `if`, cada una con su excepción y mensaje literal.

**Tabla de puntos** — ordenar el trabajo por puntaje. La lógica compleja (la operación con varias reglas de negocio) suele valer 30-40 pts; hacerla primero.

### Preguntar antes de inventar — huecos críticos

Hay datos que **se evalúan literalmente** y que el agente NO debe adivinar. Si faltan en la transcripción, el agente
hace una lista corta de preguntas y **espera respuesta antes de codificar esa parte**:

- 🔴 **Mensaje de error literal** de una regla (se evalúa carácter por carácter).
- 🔴 **Código HTTP** de una regla cuando el enunciado se aparta de lo esperable (ej. "no existe" como 400 en vez de 404).
- 🔴 **snake_case vs camelCase** de un campo del wire cuando no se indicó.
- 🔴 **Forma anidada** del response (qué campos del objeto relacionado se exponen).
- 🔴 Límites **inclusivos/exclusivos** ("hasta las 10:45" ¿incluye 10:45?).

Para lo que SÍ es inferible con seguridad (getters, capas, validaciones obvias, boilerplate), el agente NO pregunta:
asume y avanza. La regla es: **preguntar solo lo que, si se inventa mal, cuesta puntos**; el resto se reconstruye.

> Si un dato crítico falta y el usuario responde "no sé / no está", el agente toma la interpretación más razonable,
> la marca con un comentario `// SUPUESTO: ...` en el código y lo reporta, para que sea fácil de corregir.

---

## Paso 1 — Plan de capas

Declarar antes de codificar, por cada endpoint:
- DTO request / DTO response (con sus anotaciones de validación y snake_case si aplica)
- Firma del método de service y las reglas que valida
- Métodos de repository necesarios (incl. queries derivadas: `existsBy...`, `findBy...`)
- Tests que se van a escribir

---

## Paso 2 — Codificar de adentro hacia afuera

Orden recomendado (cada uno compila antes de seguir):

1. **Entities** (`rules/02`) — con relaciones y matcheando `data.sql`.
2. **Repositories** — `extends JpaRepository<Entity, Long>` + queries derivadas que pидан las reglas:
   ```java
   boolean existsBySocioIdAndStatus(Long socioId, String status);
   List<Prestamo> findByLibroIdAndStatus(Long libroId, String status);
   ```
3. **DTOs** (`rules/01`) — request/response separados, validación, snake_case.
4. **Service** (`rules/00`, `rules/03`) — mapeo + reglas de negocio en orden, lanzando excepciones de dominio. Resolver IDs→entidades con `orElseThrow`.
5. **Controller** (`rules/00`) — fino: `@Valid`, delega al service, devuelve `ResponseEntity`. Cero lógica.
6. **GlobalExceptionHandler** (`rules/03`) — si el scaffolding ya lo trae, solo agregar handlers para las excepciones nuevas.
7. **Config** — `ModelMapper` bean y CORS si el front lo consume.

---

## Paso 3 — Filtros GET (patrón recurrente)

Casi todos los enunciados piden `GET` con query params opcionales y **un solo filtro a la vez**. Patrón en el service:

```java
public List<PrestamoResponseDTO> listar(Long socioId, Long libroId, String status) {
    List<Prestamo> prestamos;
    if (socioId != null)      prestamos = repo.findBySocioId(socioId);
    else if (libroId != null) prestamos = repo.findByLibroId(libroId);
    else if (status != null)  prestamos = repo.findByStatus(status);
    else                      prestamos = repo.findAll();
    return prestamos.stream().map(p -> modelMapper.map(p, PrestamoResponseDTO.class)).toList();
}
```

Controller:
```java
@GetMapping
public List<PrestamoResponseDTO> listar(
        @RequestParam(required = false) Long socio_id,
        @RequestParam(required = false) Long libro_id,
        @RequestParam(required = false) String status) {
    return service.listar(socio_id, libro_id, status);
}
```

---

## Paso 4 — Testing (`rules/04`)

Por cada funcionalidad: un test de service (happy + cada regla + 404) y uno de controller (200/201 + cada código de error). Apuntar a >80%.

---

## Paso 5 — Checklist de cierre

**Contrato**
- [ ] Rutas, métodos y JSON idénticos al enunciado (snake/camel incluido)
- [ ] Mensajes y códigos de error literales

**Capas (`rules/00`)**
- [ ] Controller sin entidades; mapeo solo en service; DI por constructor

**Errores (`rules/03`)**
- [ ] Toda validación es 4XX; cada excepción tiene handler; `findById` con `orElseThrow`

**Testing (`rules/04`)**
- [ ] Service (Mockito) + controller (`@WebMvcTest`) por funcionalidad; >80%; `mvn test` verde

**Build**
- [ ] Compila; `data.sql` carga sin error; endpoints responden el JSON esperado
