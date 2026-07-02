---
description: "Arquitectura por capas, flujo de datos y contrato de API obligatorios para backend Spring Boot."
globs: "src/main/java/**/*.java"
alwaysApply: true
---

# rules/00-spring-architecture.md — Arquitectura y flujo de datos

Estas reglas son **no negociables**. El agente debe detectarlas en su propio output y corregirlas antes de entregar.

---

## Idioma del código — identificadores en INGLÉS

Todo el **código del backend se escribe en inglés**: nombres de clases, interfaces, métodos, campos, variables,
paquetes y enums (`Game`, `Player`, `Board`, `Die`, `Cell`, `ZoneType`, `GameState`, `PlayerService`, `roll()`,
`applyTurn()`). Es la convención de la cátedra (su repo de patrones usa inglés) y lo que se espera evaluar.

**Excepción — contenido de cara al usuario**: los **mensajes de error** que vuelven al frontend y, si el enunciado
lo pide así, los **nombres de campos JSON**, van en el idioma del enunciado (español). Es decir: `getMessage()` puede
devolver `"No es tu turno"`, pero la clase se llama `TurnService` y el método `playTurn()`. Los comentarios pueden ir
en español. Nunca un identificador Java en español (`Partida`, `Jugador`, `BusinessRuleException`).

---

## Arquitectura por capas

Toda funcionalidad atraviesa exactamente estas capas, en este orden:

```
Controller  →  Service  →  Repository  →  (Entity / BD)
   (DTO)      (DTO↔Entity)   (Entity)
```

Paquetes esperados (uno por capa, no por feature salvo que el enunciado lo pida):

```
com.<grupo>.<app>
├── controller      // @RestController — recibe/devuelve DTOs
├── service         // @Service — orquesta: carga, valida, aplica dominio, persiste
├── domain / model  // POJOs del JUEGO: Board, Player, Die, Game, estrategias, enums (identificadores en inglés)
├── repository      // interfaces JpaRepository<Entity, Long>
├── entity          // @Entity JPA (persiste el estado del juego)
├── dto             // request/response DTOs (nunca exponen entidades/passwords)
├── exception       // excepciones de dominio + GlobalExceptionHandler
├── security        // SecurityConfig, JwtService, JwtAuthFilter (ver 05-security.md)
└── config          // ModelMapper, CORS, beans
```

> **Juego ≠ CRUD.** En un examen de juego, la lógica central (tablero, dados, turnos, vidas, victoria, desempate) vive
> en `domain/` como POJOs testeables, no en el service ni el controller. El service la orquesta y la persiste. Ver
> `skills/game-engine-modeling.md` y `rules/06-design-patterns.md`.

---

## Flujo de datos — regla central

- **El Controller NO conoce entidades.** Recibe DTOs, devuelve DTOs. Nunca importa una clase `@Entity`.
- **El mapeo DTO↔Entity ocurre SOLO en el Service.** El controller no mapea; el repository no mapea.
- **El Repository trabaja SOLO con entidades.** Nunca recibe ni devuelve DTOs.
- El Service es el único dueño de la lógica de negocio. El Controller no valida reglas de negocio (solo formato vía `@Valid`); el Repository no decide nada.

```
Request JSON ─► Controller(@Valid DTO) ─► Service(DTO→Entity, reglas, Entity→DTO) ─► Repository(Entity)
Response JSON ◄─ Controller(DTO)        ◄─ Service(Entity→DTO)                      ◄─ Repository(Entity)
```

---

## Inyección de dependencias

- **Siempre por constructor.** Usar Lombok `@RequiredArgsConstructor` sobre la clase y declarar cada dependencia como `private final`.
- **Prohibido** `@Autowired` sobre campos (field injection): rompe la testeabilidad con `@Mock`/`@InjectMocks`.
- Todo lo que un test necesite mockear (repositorios, otros services, `ModelMapper`) entra por constructor.

```java
@Service
@RequiredArgsConstructor
public class LoanService {
    private final LoanRepository prestamoRepository;
    private final MemberRepository socioRepository;
    private final ModelMapper modelMapper;
    // constructor generado por Lombok → inyección automática
}
```

---

## Contrato de API — estricto

- **Respetar al pie de la letra** rutas, métodos HTTP, nombres de campos y formato JSON del enunciado. Cambiar el contrato invalida puntos.
- Rutas versionadas tal como las pida el enunciado (ej. `/api/v1/prestamos`).
- Si el enunciado muestra un JSON de ejemplo, ese JSON es la fuente de verdad para los nombres de campo (snake_case vs camelCase) y la forma anidada. Ver `01-dto-mapping.md`.
- Códigos HTTP: 200/201 éxito, 400 validación/regla de negocio, **401 sin/mal token, 403 recurso ajeno**, 404 recurso inexistente, 500 solo errores no controlados. Ver `03-error-handling.md` y `05-security.md`.
- **La identidad del actor sale del token, no del body.** El controller nunca decide permisos con un `usuarioId` del request. Ver `05-security.md`.

---

## Checklist de capa

- [ ] El controller no importa ninguna clase `@Entity`
- [ ] El mapeo DTO↔Entity vive solo en el service
- [ ] Todas las dependencias se inyectan por constructor (`private final`), sin `@Autowired` en campos
- [ ] Las rutas y el JSON coinciden exactamente con el enunciado
- [ ] Cada capa está en su paquete correspondiente
