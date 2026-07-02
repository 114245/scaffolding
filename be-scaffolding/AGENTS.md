# AGENTS.md — Backend (Spring Boot)

Punto de entrada para cualquier agente de IA (Claude, Gemini, GPT, Cursor, Copilot…) que trabaje en este repo.
Define las **reglas obligatorias** y las **skills** para resolver el backend del **recuperatorio integrador de
Programación III** en **Java 21 + Spring Boot 3** según las convenciones de la cátedra.

> El recuperatorio es un **JUEGO integrador**, no un CRUD: tablero, dados, vidas, zonas especiales, turnos, condiciones
> de victoria y desempate, con **usuarios/autenticación**, **persistencia real** y **95% de cobertura obligatoria**.

> Las reglas de `.agent/rules/` son **no negociables**: el agente las respeta en todo el código y corrige su propio
> output antes de entregar. Las skills de `.agent/skills/` describen el flujo a seguir según la tarea.

---

## Principio que gobierna todo

**El enunciado manda siempre.** Este harness tiene defaults (inyección por constructor, Mockito puro, JWT stateless),
pero si el enunciado concreto pide otra cosa, se hace lo que pide el enunciado — eso es lo que se evalúa. Ante un dato
que, si se inventa mal, cuesta puntos (mensaje de error literal, código HTTP, snake/camel, **una regla del juego**,
**vidas iniciales**, **regla de desempate**), **el agente pregunta antes de inventar**.

---

## Condiciones eliminatorias del examen (desaprobación directa)

Tenerlas presentes en todo momento — cualquiera de estas reprueba el práctico:

- No compila / no levanta / tests que no compilan / ciclos que cuelgan la suite.
- **Sin tests** en backend, tests fallidos, o **cobertura < 95% JaCoCo**. **Bajar el umbral es desaprobación directa.**
- El backend **no persiste** el estado del juego (memoria/datos fijos/estático).
- **Reglas centrales del juego mal** (vidas, tablero, zonas que nunca se usan, dados, victoria, **desempate**).
- No funciona **end-to-end** (CORS roto, no se puede crear partida o avanzar turnos).
- Estructura/scaffolding incompatible con lo dado en clase.

---

## Orden de trabajo en un examen

1. **El usuario transcribe los requisitos** del enunciado y se los pasa al agente. El agente los **traduce a un plan
   de desarrollo**, pregunta lo ambiguo y confirma → `.agent/skills/spring-exam-workflow.md` (Paso 0).
2. **Motor del juego** (tablero, dados, turnos, victoria, desempate, patrones, persistencia) →
   `.agent/skills/game-engine-modeling.md`. Si hay grillas/caminos/turnos por prioridad → `.agent/skills/game-algorithms.md`.
3. **Ownership** de los recursos por usuario (la auth JWT **ya está implementada**, ver más abajo) → `.agent/rules/05-security.md`.
4. **Lógica compleja** multi-entidad → `.agent/skills/business-logic-modeling.md`.
5. **Cobertura 95%** → `.agent/skills/coverage-95.md`.
6. Verificación: `./mvnw clean test` verde, **JaCoCo ≥ 95%**, app levanta, endpoints devuelven el JSON exacto.

Orden de codificación: **dominio del juego (POJOs)** → entities → repository → DTOs → service → controller →
(ownership sobre la auth existente) → exception handler → config.

> **Auth JWT ya implementada en el scaffolding** (no hay que rehacerla): `entity/User`, `repository/UserRepository`,
> `dto/{Register,Login,Token,User}…`, `security/{JwtService,JwtAuthFilter,SecurityConfig}`, `service/AuthService`,
> `controller/AuthController` (`POST /api/v1/auth/register` y `/login`), handlers 401/403 y `PasswordEncoder` (BCrypt).
> El secreto está en `application.properties` (`app.jwt.secret`). Para el examen: extender con las entidades del juego
> y aplicar **ownership** con la identidad del token. Ver `.agent/rules/05-security.md`.

---

## Reglas (siempre activas)

| Archivo | Cubre |
|---|---|
| `.agent/rules/00-spring-architecture.md` | Capas Controller→Service→Repository; **paquete `domain/` para la lógica del juego**; el controller no conoce entidades ni decide permisos por el body; DI por constructor; contrato de API estricto |
| `.agent/rules/01-dto-mapping.md` | DTOs request/response separados; ModelMapper; snake_case en el wire vía `@JsonProperty`/`@JsonNaming`; resolver IDs→entidades en el service; **nunca exponer entidades/passwords** |
| `.agent/rules/02-entities-jpa.md` | Entidades JPA, relaciones, Lombok; **persistir el estado del juego** (no memoria); enums `@Enumerated(STRING)`; `data.sql` |
| `.agent/rules/03-error-handling.md` | `GlobalExceptionHandler`, `@Valid`, excepciones de dominio; validación 4XX (nunca 5XX); **401/403** de seguridad; `findById` con `orElseThrow` |
| `.agent/rules/04-testing.md` | Service con Mockito, controller con `@WebMvcTest`, dominio como POJO; **cobertura 95% JaCoCo obligatoria**; azar determinista |
| `.agent/rules/05-security.md` | **Estándares de seguridad** (la auth JWT ya viene implementada): ownership de partidas, endpoints protegidos, no exponer entidades/passwords, secreto en properties |
| `.agent/rules/06-design-patterns.md` | **Strategy / State / Factory / Registry / Chain of Responsibility** mapeados al juego; azar detrás de interfaz |
| `.agent/rules/07-java-code.md` | **SOLID, selección de colecciones y algoritmos, antipatrones** — buenas prácticas de código Java, sobre todo en el dominio del juego |

## Skills (según la tarea)

| Archivo | Cuándo |
|---|---|
| `.agent/skills/spring-exam-workflow.md` | Flujo paso a paso para resolver el backend completo (Paso 0 = entender requisitos, preguntar, plan) |
| `.agent/skills/game-engine-modeling.md` | **Motor del juego**: tablero, zonas, dados, vidas, turnos, victoria, desempate, patrones y persistencia real |
| `.agent/skills/game-algorithms.md` | **Solo si hay grillas/tableros 2D/caminos/turnos por prioridad**: BFS, Dijkstra, `PriorityQueue` |
| `.agent/skills/coverage-95.md` | **Llegar al 95% JaCoCo** real: qué testear, config del plugin, verificación |
| `.agent/skills/business-logic-modeling.md` | Lógica de negocio compleja multi-entidad (`@Transactional`, cargar→validar→aplicar) |

---

## Stack y convenciones

- Java 21, Spring Boot 3+, Spring Data JPA, H2, Jakarta Bean Validation, Lombok, ModelMapper.
- **Spring Security + JWT (jjwt)** para auth stateless; **JaCoCo** para cobertura (ambos ya en el `pom.xml`).
- Flujo: `Controller(DTO) → Service(orquesta) → domain(lógica juego) + Repository(Entity, persistencia)`.
- Inyección por constructor; atributos `private`; identidad del actor **desde el token**, no del body.
- Respetar rutas, métodos HTTP y JSON (snake/camel) exactos del enunciado.
- CORS configurado para el frontend (`http://localhost:4200`).

---

## Cómo cargar este harness según el agente

- **Claude Code / agentes que leen `AGENTS.md`**: este archivo se lee automáticamente; las rules/skills se referencian desde acá.
- **Cursor**: mover los `*.md` de `.agent/rules/` a `.cursor/rules/` (ya traen frontmatter `globs`/`alwaysApply`).
- **Gemini / GPT (chat web)**: pegar el contenido de las `rules/` relevantes al inicio, o subir los `.md` como contexto; sumar la skill puntual de la tarea.

---

## Checklist mínimo antes de entregar

- [ ] `./mvnw clean test` verde y **JaCoCo ≥ 95%** verificado (sin bajar el umbral); app **levanta**
- [ ] Reglas del juego correctas (tablero, vidas, dado, zonas, turnos, victoria, **desempate**) y **persistidas** en BD
- [ ] Seguridad: BCrypt, JWT, endpoints protegidos, **ownership** → 403; sin exponer entidades/passwords
- [ ] Patrones aplicados donde aportan (Strategy/State/Factory/Registry/CoR)
- [ ] Contrato (rutas/JSON/mensajes/códigos) idéntico al enunciado; controller sin entidades; DI por constructor
- [ ] CORS ok para el front; flujo jugable end-to-end
