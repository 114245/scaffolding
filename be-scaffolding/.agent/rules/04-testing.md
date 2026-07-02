---
description: "Testing en Spring Boot para examen de JUEGO: services con Mockito puro, controllers con @WebMvcTest, cobertura de LÍNEA mínima obligatoria medida con JaCoCo. Bajar el umbral o excluir clases con lógica = desaprobación directa."
globs: "src/test/java/**/*.java"
alwaysApply: true
---

# rules/04-testing.md — Testing Spring Boot (cobertura obligatoria)

Estas reglas son **no negociables**. La consigna exige una **cobertura mínima medida con JaCoCo** del 95%. Por debajo del mínimo **desaprueba directo**. **Bajar el umbral o
excluir clases injustificadamente también desaprueba.** Sin tests, con tests que no compilan o con tests fallidos → **el
examen no se corrige**.

> Código en **inglés** (ver `00-spring-architecture.md`). Regla de oro: el número que se evalúa es el de **JaCoCo (línea,
> sobre todas las clases)**, no una estimación. Correr `./mvnw clean test` y **mirar el reporte** antes de entregar.
> La estrategia detallada (incluido `lombok.config`, la acción de mayor impacto) está en `skills/coverage-95.md`.

---

## Qué herramienta para qué capa

| Capa                                                  | Anotaciones                                                       | Por qué                                                                                                          |
| ----------------------------------------------------- | ----------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------- |
| **Service / lógica de juego**                         | `@ExtendWith(MockitoExtension.class)` + `@Mock` + `@InjectMocks`  | Motor del juego aislado, sin contexto Spring → rápido y exhaustivo. Es donde vive la mayor parte de la cobertura |
| **Dominio puro** (Board, Die, reglas, State/Strategy) | JUnit 5 plano, sin mocks                                          | Son POJOs con lógica → se testean instanciándolos directo. Altísimo ROI de cobertura                             |
| **Controller**                                        | `@WebMvcTest(XController.class)` + `MockMvc` + `@MockitoBean`     | Levanta solo la capa web → valida rutas, JSON, códigos HTTP, y **seguridad**                                     |
| **Seguridad**                                         | `@WebMvcTest` + `spring-security-test` (`@WithMockUser`, `jwt()`) | Verificar 401/403 en endpoints protegidos y ownership                                                            |
| **Repository** (si hay query custom)                  | `@DataJpaTest` + `TestEntityManager`                              | Solo si el enunciado pide una query derivada no trivial                                                          |

> ⚠️ Este scaffolding es **Spring Boot 4**: el reemplazo del service en `@WebMvcTest` es `@MockitoBean`
> (`org.springframework.test.context.bean.override.mockito.MockitoBean`), **no** el viejo `@MockBean` (removido).

> El **dominio del juego** (clases con la lógica de tablero/dados/turnos/reglas/patrones) es oro para la cobertura:
> son POJOs deterministas, se testean sin mocks, y concentran la lógica que el examen corrige. Testealo exhaustivo.

---

## Test de dominio de juego — POJO puro (máximo ROI de cobertura)

```java
class BoardTest {
    @Test
    @DisplayName("a player landing on a TRAP zone loses one life")
    void landing_onTrapZone_losesOneLife() {
        // Arrange
        Board board = new Board(30);                    // 30 cells
        board.setZone(10, ZoneType.TRAP);
        Player player = new Player("ana", 3);           // 3 initial lives

        // Act
        board.resolveLanding(player, 10);

        // Assert
        assertEquals(2, player.getLives());
    }

    @Test
    @DisplayName("the player who reaches the last cell exactly wins")
    void move_reachesEndExactly_marksWinner() {
        // Arrange
        Game game = GameFactory.create(List.of("ana", "beto"), 30);
        // Act
        game.applyRoll("ana", 30);
        // Assert
        assertEquals(GameState.FINISHED, game.getState());
        assertEquals("ana", game.getWinner().getName());
    }
}
```

Reglas de dominio: para **cada regla del enunciado** (vidas, dados, zonas, turnos, victoria, desempate) hay **al menos
un test que la ejerce por su valor correcto Y uno por el borde** (vida llega a 0, tirada que se pasa del final,
empate). Estos tests cubren `if`/`switch`/`case` que de otro modo bajan la cobertura de branch.

---

## Test de Service — Mockito puro

```java
@ExtendWith(MockitoExtension.class)
class GameServiceTest {

    @Mock private GameRepository gameRepository;
    @Mock private UserRepository userRepository;
    @Mock private ModelMapper modelMapper;

    @InjectMocks private GameService gameService;

    @Test
    @DisplayName("playTurn throws ForbiddenAccess if the user does not own the game")
    void playTurn_notOwner_throwsForbidden() {
        // Arrange
        Game game = new Game(); game.setId(1L);
        game.setOwner(new User(2L, "otro", "HASH"));    // owner = user 2
        when(gameRepository.findById(1L)).thenReturn(Optional.of(game));

        // Act + Assert  (user 99 tries to play)
        assertThrows(ForbiddenAccessException.class,
                () -> gameService.playTurn(1L, 99L));
    }

    @Test
    @DisplayName("playTurn persists the new game state")
    void playTurn_valid_persists() {
        // Arrange
        Game game = GameFactory.create(List.of("ana"), 30);
        game.setId(1L); game.setOwner(new User(7L, "ana", "HASH"));
        when(gameRepository.findById(1L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(i -> i.getArgument(0));

        // Act
        gameService.playTurn(1L, 7L);

        // Assert — persisting IS the behavior
        verify(gameRepository).save(any(Game.class));
    }
}
```

Reglas:

- Patrón **AAA** con comentarios `// Arrange`, `// Act`, `// Assert`.
- El bloque `Act` ejecuta el método bajo prueba **una sola vez**.
- `verify()` solo cuando la interacción con el mock ES el comportamiento (persistir el estado del juego lo es).
- Nombre del método: `method_scenario_result`.
- **Azar controlable**: nunca testear contra `new Random()` real. El dado se inyecta como interfaz (`Die`) y en el
  test se usa un doble determinista (`() -> 4`) o `when(die.roll()).thenReturn(4)`. Ver `06-design-patterns.md`.

---

## Test de Controller — @WebMvcTest + MockMvc (+ seguridad)

```java
@WebMvcTest(GameController.class)
@Import(GlobalExceptionHandler.class)
class GameControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @MockitoBean private GameService gameService;

    @Test
    @DisplayName("POST /api/v1/games without token returns 401")
    void create_noAuth_returns401() throws Exception {
        mockMvc.perform(post("/api/v1/games").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "ana")
    @DisplayName("POST /api/v1/games authenticated returns 201")
    void create_authenticated_returns201() throws Exception {
        when(gameService.create(any(), any())).thenReturn(new GameResponseDTO());
        mockMvc.perform(post("/api/v1/games").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"players\": [\"ana\",\"beto\"] }"))
                .andExpect(status().isCreated());
    }

    @Test
    @WithMockUser(username = "intruder")
    @DisplayName("playing on someone else's game returns 403")
    void play_otherUsersGame_returns403() throws Exception {
        when(gameService.playTurn(anyLong(), any()))
                .thenThrow(new ForbiddenAccessException("No sos dueño de esta partida"));
        mockMvc.perform(post("/api/v1/games/1/roll").with(csrf()))
                .andExpect(status().isForbidden());
    }
}
```

> ⚠️ `@WebMvcTest` no carga el `@RestControllerAdvice` en todas las versiones: importar el handler con
> `@Import(GlobalExceptionHandler.class)`. Para probar seguridad hace falta `spring-security-test` en el pom.
> Si un endpoint protegido no requiere token en el test, es que el `SecurityFilterChain` no se carga en `@WebMvcTest`;
> importar la config de seguridad o usar `@WithMockUser`.

---

## Cobertura — línea, sobre TODAS las clases (obligatorio)

El plugin de JaCoCo ya está en el `pom.xml`. Genera el reporte en `target/site/jacoco/index.html` al correr
`./mvnw clean test`.

> **Los profesores miden cobertura de LÍNEA sobre la TOTALIDAD de las clases, sin exclusiones injustificadas** (dato
> confirmado analizando un examen desaprobado por 73%). Por eso:
>
> - **El boilerplate de Lombok NO se excluye por paquete**: lo neutraliza `lombok.config` con
>   `lombok.addLombokGeneratedAnnotation = true` (JaCoCo ignora lo `@Generated`). Ya viene en el scaffolding. Es la
>   acción de **mayor impacto** (en el caso real subió la línea de 74.5% a 80.6% con una sola línea de config).
> - El único `<exclude>` legítimo en JaCoCo es la clase `@SpringBootApplication` (`main`). **No** excluir `dto/`,
>   `config/`, `model/` ni servicios: se ven como "exclusión injustificada" y con `lombok.config` casi no restan.

**Prohibido**: bajar el `<minimum>` del `jacoco:check` para "que pase", o excluir clases con lógica. Ambas cosas son
desaprobación directa. Si no llegás al mínimo, se escriben más tests (empezando por los **servicios orquestadores**,
que es donde el examen desaprobado perdía casi todo). Ver `skills/coverage-95.md`.

Cubrir por cada método/rama:

| Tipo                      | Dónde                          | Qué                                                  |
| ------------------------- | ------------------------------ | ---------------------------------------------------- |
| Happy path                | dominio + service + controller | resultado normal / 200-201 + JSON                    |
| Cada rama (`if`/`switch`) | dominio + service              | un test por rama (zona, victoria, desempate, vida=0) |
| Validación / regla        | service                        | `assertThrows` por cada regla                        |
| Seguridad                 | controller                     | 401 sin token, 403 en recurso ajeno                  |
| No encontrado             | service / controller           | `assertThrows` / 404                                 |

---

## Apéndice — herramientas que rara vez se necesitan

- `@DataJpaTest` + `TestEntityManager`: solo si hay una **query custom** en el repository.
- `@SpringBootTest` + `TestRestTemplate`: integración end-to-end real (caro). Solo si el enunciado lo pide.
- `@RunWith(SpringRunner.class)` es JUnit 4; con Spring Boot 4 usar JUnit 5 (`@ExtendWith`). No mezclar.

---

## Checklist testing

- [ ] `./mvnw clean test` verde (0 tests fallidos, todo compila)
- [ ] JaCoCo **≥ mínimo del enunciado** (línea, sobre todas las clases) verificado en el reporte (no estimado)
- [ ] `lombok.config` presente; excludes de JaCoCo = solo la clase main; umbral NO bajado
- [ ] Dominio del juego cubierto rama por rama (vidas, dados, zonas, turnos, victoria, desempate + bordes)
- [ ] Servicios orquestadores testeados (happy + reglas + 404 + 403 + `verify(save)`)
- [ ] Controller con `@WebMvcTest`; 401 sin token y 403 en recurso ajeno probados
- [ ] AAA con comentarios; `Act` ejecuta una sola vez; identificadores en inglés
