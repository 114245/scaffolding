# AGENTS.md — Backend (Spring Boot)

Punto de entrada para cualquier agente de IA (Claude, Gemini, GPT, Cursor, Copilot…) que trabaje en este repo.
Define las **reglas obligatorias** y las **skills** para resolver el backend de exámenes en
**Java 21 + Spring Boot 3** según las convenciones de la cátedra de Programación.

> Las reglas de `.agent/rules/` son **no negociables**: el agente las respeta en todo el código y corrige su propio
> output antes de entregar. Las skills de `.agent/skills/` describen el flujo a seguir según la tarea.

---

## Principio que gobierna todo

**El enunciado manda siempre.** Este harness tiene defaults (inyección por constructor, Mockito puro), pero si el
enunciado concreto pide otra cosa, se hace lo que pide el enunciado — eso es lo que se evalúa. Ante un dato que, si se
inventa mal, cuesta puntos (mensaje de error literal, código HTTP, snake/camel), **el agente pregunta antes de inventar**.

---

## Orden de trabajo en un examen

1. **Transcripción** del enunciado en taquigrafía → `.agent/skills/exam-intake.md`.
2. **Validar contrato y codificar** de adentro hacia afuera → `.agent/skills/spring-exam-workflow.md`.
3. **Lógica compleja** (multi-entidad, relaciones, cupos) → `.agent/skills/business-logic-modeling.md`.
4. Verificación: `mvn test` verde y endpoints devolviendo el JSON exacto del enunciado.

Orden de codificación, por puntaje: entities → repository → DTOs → service → controller → exception handler → config.

---

## Reglas (siempre activas)

| Archivo | Cubre |
|---|---|
| `.agent/rules/00-spring-architecture.md` | Capas Controller→Service→Repository; el controller no conoce entidades; DI por constructor (`@RequiredArgsConstructor`, sin `@Autowired` en campos); contrato de API estricto |
| `.agent/rules/01-dto-mapping.md` | DTOs request/response separados; ModelMapper; **snake_case en el wire vía `@JsonProperty`/`@JsonNaming`, nunca en el campo Java**; resolver IDs→entidades en el service |
| `.agent/rules/02-entities-jpa.md` | Entidades JPA, relaciones (`@ManyToOne`/`@OneToMany`/entidad intermedia), Lombok (`@Getter/@Setter`, no `@Data` en entidades), `data.sql` |
| `.agent/rules/03-error-handling.md` | `GlobalExceptionHandler`, `@Valid`, excepciones de dominio; **toda validación es 4XX, nunca 5XX**; `findById` con `orElseThrow` |
| `.agent/rules/04-testing.md` | Service con Mockito puro (`@Mock`/`@InjectMocks`), controller con `@WebMvcTest`+`@MockBean`; AAA; cobertura >80%; mapeo teoría-cátedra ↔ práctica |

## Skills (según la tarea)

| Archivo | Cuándo |
|---|---|
| `.agent/skills/exam-intake.md` | Al inicio: plantilla mínima para transcribir el enunciado a mano sin copiar prosa |
| `.agent/skills/spring-exam-workflow.md` | Flujo paso a paso para resolver el backend completo (Paso 0 = validar contrato y preguntar huecos) |
| `.agent/skills/business-logic-modeling.md` | Lógica de negocio compleja: operaciones multi-entidad con `@Transactional` (patrón cargar→validar→aplicar), relaciones difíciles, cupos/límites, estados, fechas/dinero |

---

## Stack y convenciones

- Java 21, Spring Boot 3+, Spring Data JPA, H2, Jakarta Bean Validation, Lombok, ModelMapper.
- Flujo: `Controller(DTO) → Service(DTO↔Entity, reglas) → Repository(Entity)`.
- Inyección por constructor; atributos `private`.
- Respetar rutas, métodos HTTP y JSON (snake/camel) exactos del enunciado.
- CORS configurado para el frontend (`http://localhost:4200`) si el front consume esta API.

---

## Cómo cargar este harness según el agente

- **Claude Code / agentes que leen `AGENTS.md`**: este archivo se lee automáticamente; las rules/skills se referencian desde acá.
- **Cursor**: mover los `*.md` de `.agent/rules/` a `.cursor/rules/` (ya traen frontmatter `globs`/`alwaysApply`).
- **Gemini / GPT (chat web)**: pegar el contenido de las `rules/` relevantes al inicio, o subir los `.md` como contexto; sumar la skill puntual de la tarea.

---

## Checklist mínimo antes de entregar

- [ ] Contrato (rutas/JSON/mensajes/códigos) idéntico al enunciado
- [ ] Controller sin entidades; mapeo solo en service; DI por constructor
- [ ] Toda validación 4XX; cada excepción con su handler; `findById` con `orElseThrow`
- [ ] Test de service + test de controller por funcionalidad; >80%; `mvn test` verde