# AGENTS.md — Scaffolding del Recuperatorio de Programación III

Raíz del workspace. Contiene **dos proyectos** que se resuelven juntos en el examen práctico integrador:

- **`be-scaffolding/`** — Backend Java 21 + **Spring Boot 4** (JPA/H2, Security+JWT, JaCoCo). Ver `be-scaffolding/AGENTS.md`.
- **`fe-scaffolding/`** — Frontend **Angular v21** + Tailwind, consume la API. Ver `fe-scaffolding/AGENTS.md`.

El examen es un **JUEGO integrador** (tablero, dados, vidas, zonas especiales, turnos, victoria, desempate) con
**usuarios/autenticación**, **persistencia real** y **95% de cobertura obligatoria**. No es un CRUD.

> **Cómo trabaja el equipo**: el usuario **transcribe los requisitos** del enunciado y se los pasa al agente. El agente
> **traduce a código**, **pregunta donde hay ambigüedad** y **genera el plan de desarrollo completo** antes de codificar.
> Cada proyecto tiene su propio `AGENTS.md` con las reglas (`.agent/rules/`) y skills (`.agent/skills/`) al detalle;
> este archivo es el **índice y la estrategia de trabajo**.

---

## Qué YA viene implementado en el scaffolding (no rehacer)

- **Auth JWT completa, ambos lados.** Código del backend en **inglés** (ver más abajo).
  - BE: `entity/User`, `repository/UserRepository`, DTOs, `security/{JwtService,JwtAuthFilter,SecurityConfig}`,
    `service/AuthService`, `controller/AuthController` (`POST /api/v1/auth/register` y `/login`), `PasswordEncoder`
    (BCrypt), handlers 401/403, secreto en `application.properties`. Endpoints protegidos por defecto;
    `/api/v1/auth/**`, `/ping` y docs públicos.
  - FE: `auth-service.ts` (token en `localStorage`), `auth-interceptor.ts` (agrega `Authorization`, maneja 401),
    `auth-guard.ts`, pantallas `pages/login` y `pages/register`, rutas e interceptor ya cableados.
  - En el examen solo se **extiende**: entidades del juego + **ownership** con la identidad del token, y proteger las
    rutas nuevas del front con `authGuard`.
- **JaCoCo** configurado en el `pom.xml` (reporte en `target/site/jacoco/index.html`), excluyendo **solo la clase
  main**. `lombok.config` (`addLombokGeneratedAnnotation`) ya presente — ver gotcha de cobertura más abajo.
- **Manejo de errores** base (`GlobalExceptionHandler` + `ErrorApi`), **CORS** para `http://localhost:4200`, **ModelMapper**,
  Swagger y `/ping`.

---

## Índice de reglas y skills

### Backend (`be-scaffolding/.agent/`)
- **rules/** `00`-arquitectura · `01`-dto-mapping · `02`-entities-jpa (+persistencia real) · `03`-error-handling (+401/403)
  · `04`-testing (**95% JaCoCo**, `@MockitoBean`) · `05`-security (estándares + ownership) · `06`-design-patterns
  (Strategy/State/Factory/Registry/CoR) · `07`-java-code (SOLID, colecciones, algoritmos).
- **skills/** `spring-exam-workflow` (flujo + Paso 0: requisitos→plan) · `game-engine-modeling` (motor del juego) ·
  `game-algorithms` (BFS/Dijkstra/PriorityQueue, solo si hay grillas/caminos) · `coverage-95` · `business-logic-modeling`.

### Frontend (`fe-scaffolding/.agent/`)
- **rules/** `00`-arquitectura · `01`-services-http · `02`-components-comm (RxJS, sin signals, **gotcha zoneless**) ·
  `03`-forms · `04`-api-integration (+JWT/401/403, **sin auto-conversión snake/camel**) · `05`-auth-session ·
  `06`-semantic-html (HTML semántico y accesibilidad).
- **skills/** `angular-exam-workflow` (flujo + Paso 0) · `game-ui` (tablero/estado/acciones) · `component-communication`.

---

## Tres gotchas reales (de exámenes anteriores) — leer antes de empezar

Estas tres cosas ya rompieron entregas reales. Están documentadas en detalle en la rule correspondiente; acá el resumen:

1. **Angular zoneless — `subscribe()` no re-renderiza solo.** Este scaffolding (Angular v21) **no tiene `zone.js`**.
   Mutar una propiedad del componente dentro de un callback de `subscribe()` no dispara la vista. Síntoma real: al
   iniciar una partida, la pantalla quedaba en "cargando" para siempre aunque el dato hubiera llegado. Fix: inyectar
   `ChangeDetectorRef` y llamar `markForCheck()` en cada rama (`next` y `error`) que mute estado visible — o usar el
   `async` pipe, que no lo necesita. Ver `fe-scaffolding/.agent/rules/02-components-comm.md`.
2. **NO convertir snake_case↔camelCase automáticamente salvo pedido explícito.** Un `@JsonNaming`/interceptor puesto
   "por las dudas" generó una divergencia silenciosa entre lo que el backend realmente mandaba y lo que el front
   esperaba — sin error visible, solo campos `undefined`. Default: alinear nombres a mano mirando el JSON real
   (Network), no agregar conversión genérica. Ver `be-scaffolding/.agent/rules/01-dto-mapping.md` y
   `fe-scaffolding/.agent/rules/04-api-integration.md`.
3. **Cobertura: medí LÍNEA sobre TODO, y `lombok.config` es el mayor ROI.** Los profesores miden cobertura de línea
   sobre la totalidad de las clases, sin exclusiones injustificadas. El boilerplate de Lombok (`@Data`/`@Builder`)
   hundía un examen real de 74.5% a "73% desaprobado"; agregar `lombok.config` (ya presente en este scaffolding) lo
   subió a 80.6% sin escribir un test. Ver `be-scaffolding/.agent/skills/coverage-95.md`.

## Verificación (siempre antes de dar algo por terminado)

- **Backend**: `cd be-scaffolding && ./mvnw clean test` → verde, y **JaCoCo ≥ 95%** en `target/site/jacoco/index.html`
  (número real, sin bajar el umbral). La app debe **levantar** (`./mvnw spring-boot:run`).
- **Frontend**: `cd fe-scaffolding && npm run build` limpio; flujo probado en el navegador con el backend corriendo.
- **End-to-end**: registrarse → loguear → jugar; sin errores de CORS ni de consola.

---

## Estrategia de memoria (engram) — continuidad entre agentes/sesiones

El usuario puede quedarse sin tokens en un agente y continuar en otro. Para que el **agente nuevo recupere el contexto
exacto de dónde se dejó**, se usa engram con una convención estable. **Esto es obligatorio, no opcional.**

### Nombre de proyecto
Usar SIEMPRE el mismo `project` en engram para este examen: **`prog3-recuperatorio`**. Así cualquier agente encuentra
el hilo sin importar la carpeta.

### Al EMPEZAR o RETOMAR (primer paso de cada sesión)
1. `mem_search(query: "prog3-recuperatorio progreso", project: "prog3-recuperatorio")`
2. `mem_get_observation(id)` del resultado de topic key `exam/progress` → estado actual, qué falta, archivos tocados.
3. Recién entonces, seguir trabajando desde donde quedó.

### Guardado A MEDIDA que se avanza (no al final)
Guardar con `mem_save` (o upsert por `topic_key`) **al cerrar cada hito**, no todo junto al terminar:

| Cuándo guardar | `topic_key` | Qué incluir |
|---|---|---|
| Al fijar el plan (post Paso 0) | `exam/plan` | requisitos entendidos, decisiones, preguntas ya resueltas |
| Tras cada capa/feature terminada | `exam/<area>` (ej. `exam/dominio-tablero`, `exam/turnos`, `exam/partida-api`) | qué se hizo, archivos, reglas del juego implementadas, gotchas |
| **Después de CADA hito** (upsert) | `exam/progress` | **% avance, qué está hecho, qué falta, próximo paso, archivos clave, cómo correr tests** |

Reglas del guardado:
- **`exam/progress` se actualiza (upsert con el mismo topic_key) después de cada hito** — es el punto de recuperación.
  Debe alcanzar para que otro agente retome sin leer todo el código.
- Un hito por observación; no mezclar temas (distinto `topic_key`).
- Incluir en `exam/progress`: comando de test (`./mvnw clean test`), cobertura actual, y el siguiente TODO concreto.
- Guardar decisiones de diseño, bugs corregidos (con causa raíz) y reglas del juego no obvias apenas ocurren.

### Al CERRAR sesión
`mem_session_summary` con Goal, Discoveries, Accomplished, **Next Steps** y Relevant Files — para que la próxima sesión
(o el próximo agente) arranque con contexto, no a ciegas.

---

## Herramientas y convenciones de trabajo con agentes

- **Leer el `AGENTS.md` del subproyecto** antes de tocar su código; las reglas de `.agent/rules/` son no negociables.
- **Verificar de verdad**: correr `./mvnw clean test` y `npm run build`; mirar el reporte de JaCoCo (no estimar).
- **Preguntar antes de inventar** lo que se evalúa literal: mensajes de error, códigos HTTP, reglas del juego (vidas,
  desempate), snake/camel. El resto se asume y se marca con `// SUPUESTO:` si hace falta.
- **Persistir el avance en engram** según la estrategia de arriba, apenas se cierra cada hito.
