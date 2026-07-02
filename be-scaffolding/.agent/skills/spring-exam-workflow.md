---
name: spring-exam-workflow
description: "Flujo paso a paso para resolver un enunciado de examen en Spring Boot: entender los requisitos que da el usuario, preguntar ambigüedades, plan de desarrollo, codificar capa por capa y testear al 95%. Usar ante cualquier enunciado de backend REST con Spring."
---

# skills/spring-exam-workflow.md — Flujo de resolución de examen Spring Boot

Workflow completo que el agente ejecuta ante un enunciado de backend Spring Boot. Pasos secuenciales. Aplica siempre las reglas de `rules/00..07`.

> **¿Es un juego?** El recuperatorio de Programación III es un **juego integrador** (tablero, dados, vidas, turnos,
> victoria, desempate) con **usuarios/auth** y **95% de cobertura**. Si el enunciado es un juego, este workflow se
> apoya en `game-engine-modeling.md` (motor), `game-algorithms.md` (si hay grillas/caminos/turnos por prioridad) y
> `coverage-95.md` (cobertura). **La auth JWT ya viene implementada en el scaffolding** — solo se extiende para
> ownership de partidas (ver `rules/05-security.md`). No lo trates como un CRUD.

---

## Paso 0 — Entender los requisitos, preguntar, y armar el PLAN (NO codificar todavía)

**El usuario transcribe el enunciado** (requisitos y reglas que identificó) y se lo pasa al agente. El trabajo del
agente en el Paso 0 **no es transcribir**: es **traducir esos requisitos a un plan de desarrollo completo**, detectar
lo ambiguo y **preguntar antes de codificar**.

El agente produce y devuelve, para que el usuario confirme:

1. **Reconstrucción del contrato** — entidades y campos, relaciones (cardinalidad; si la relación lleva datos extra →
   entidad intermedia, ver `business-logic-modeling.md`), endpoints (método, ruta, query, body, response) y, por cada
   regla, su código HTTP + mensaje literal.
2. **Reglas del juego** (si aplica) — tablero, vidas iniciales, dado, cada zona, turnos, "pasarse", **victoria** y
   **desempate**. Ver `game-engine-modeling.md`.
3. **Lista de preguntas de ambigüedad** — corta y concreta (ver abajo). El agente **espera respuesta** antes de
   codificar lo que dependa de ellas.
4. **Plan de desarrollo** — orden de artefactos por capa y por puntaje, qué patrones se aplican dónde, qué tests
   garantizan el 95%, y qué ya está resuelto por el scaffolding (auth, CORS, manejo de errores base). Es la hoja de
   ruta que se ejecuta en los pasos siguientes.

> Ownership: si las partidas son por usuario, el agente **no** pregunta cómo hacer auth (ya está implementada); solo
> confirma qué recursos son "propios" y aplica la verificación de dueño (ver `rules/05-security.md`).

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

0. **Dominio del juego** (`rules/06`, `game-engine-modeling.md`) — si es un juego: `Board`, `Die`, `Player`,
   `Game`, `GameState`, estrategias de zona, `Factory`. POJOs testeables primero; testear cada regla como POJO.
1. **Entities** (`rules/02`) — con relaciones, enums `@Enumerated(STRING)`, matcheando `data.sql`. Persisten el estado del juego.
2. **Repositories** — `extends JpaRepository<Entity, Long>` + queries derivadas que piden las reglas:
   ```java
   boolean existsByMemberIdAndStatus(Long memberId, String status);
   List<Loan> findByBookIdAndStatus(Long bookId, String status);
   ```
3. **DTOs** (`rules/01`) — request/response separados, validación, snake_case.
4. **Service** (`rules/00`, `rules/03`) — mapeo + reglas de negocio en orden, lanzando excepciones de dominio. Resolver IDs→entidades con `orElseThrow`.
5. **Controller** (`rules/00`) — fino: `@Valid`, delega al service, devuelve `ResponseEntity`. Cero lógica.
6. **GlobalExceptionHandler** (`rules/03`) — si el scaffolding ya lo trae, solo agregar handlers para las excepciones nuevas (incl. 401/403 de seguridad).
7. **Seguridad** (`rules/05`) — la auth JWT (`User`, `AuthService`/`AuthController`, `JwtService`, `JwtAuthFilter`,
   `SecurityConfig`, `PasswordEncoder`) **ya viene en el scaffolding**. Acá solo se: (a) protegen/abren los endpoints
   nuevos en `SecurityConfig`, y (b) aplica **ownership** con la identidad del token en los endpoints del juego.
8. **Config** — `ModelMapper` bean y CORS ya vienen; agregar beans nuevos solo si el enunciado lo pide.

---

## Paso 3 — Filtros GET (patrón recurrente)

Casi todos los enunciados piden `GET` con query params opcionales y **un solo filtro a la vez**. Patrón en el service:

```java
public List<LoanResponseDTO> list(Long memberId, Long bookId, String status) {
    List<Loan> loans;
    if (memberId != null)    loans = repo.findByMemberId(memberId);
    else if (bookId != null) loans = repo.findByBookId(bookId);
    else if (status != null) loans = repo.findByStatus(status);
    else                     loans = repo.findAll();
    return loans.stream().map(l -> modelMapper.map(l, LoanResponseDTO.class)).toList();
}
```

Controller:
```java
@GetMapping
public List<LoanResponseDTO> list(
        @RequestParam(required = false) Long member_id,
        @RequestParam(required = false) Long book_id,
        @RequestParam(required = false) String status) {
    return service.list(member_id, book_id, status);
}
```

---

## Paso 4 — Testing (`rules/04`, `coverage-95.md`)

Por cada funcionalidad: dominio del juego cubierto **rama por rama** (zonas, vidas, turnos, victoria, desempate), test
de service (happy + cada regla + 404 + 403 + `verify(save)`) y de controller (200/201 + 400/401/403/404). **Objetivo:
95% JaCoCo verificado en `target/site/jacoco/index.html`** — no estimado, y sin bajar el umbral. Es eliminatorio.

---

## Paso 5 — Checklist de cierre

**Contrato**
- [ ] Rutas, métodos y JSON idénticos al enunciado (snake/camel incluido)
- [ ] Mensajes y códigos de error literales

**Capas (`rules/00`)**
- [ ] Controller sin entidades; mapeo solo en service; DI por constructor

**Errores (`rules/03`)**
- [ ] Toda validación es 4XX; cada excepción tiene handler (incl. 401/403); `findById` con `orElseThrow`

**Juego (`rules/06`, `game-engine-modeling.md`)** — si aplica
- [ ] Reglas centrales implementadas (tablero, vidas, dado, zonas, turnos, victoria, **desempate**)
- [ ] Estado del juego **persistido** en BD (no memoria/estático); patrones aplicados donde aportan

**Seguridad (`rules/05`)** — auth JWT ya viene en el scaffolding
- [ ] Endpoints nuevos protegidos/abiertos en `SecurityConfig`; **ownership** desde el token → 403; sin exponer entidades/passwords

**Testing (`rules/04`, `coverage-95.md`)**
- [ ] Dominio + service (Mockito) + controller (`@WebMvcTest`) por funcionalidad; **95% JaCoCo verificado**; `mvn clean test` verde

**Build**
- [ ] Compila y **levanta**; `data.sql` carga sin error; endpoints responden el JSON esperado; CORS ok para el front
