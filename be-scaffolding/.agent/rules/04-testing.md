---
description: "Testing en Spring Boot: services con Mockito puro y controllers con @WebMvcTest/MockMvc, apuntando a cobertura >80%."
globs: "src/test/java/**/*.java"
alwaysApply: true
---

# rules/04-testing.md — Testing Spring Boot

Estas reglas son **no negociables**. Los enunciados exigen **al menos un test por funcionalidad principal, a nivel service Y controller**, con cobertura típica **>80%**. Sin tests, varios enunciados **no corrigen el examen**.

---

## Qué herramienta para qué capa

| Capa | Anotaciones | Por qué |
|---|---|---|
| **Service** | `@ExtendWith(MockitoExtension.class)` + `@Mock` + `@InjectMocks` | Lógica de negocio aislada, sin contexto Spring → tests rápidos |
| **Controller** | `@WebMvcTest(XController.class)` + `MockMvc` + `@MockBean` | Levanta solo la capa web, mockea el service → valida rutas, JSON, códigos HTTP |
| **Repository** (si hace falta) | `@DataJpaTest` + `TestEntityManager` | Solo si el enunciado pide queries custom. Ver apéndice |

> Regla: **el service se testea con Mockito puro (sin `@SpringBootTest`)**. `@SpringBootTest` levanta todo el contexto y es lento; reservarlo para un eventual test de integración end-to-end si el enunciado lo pide explícitamente.

### Nota — teoría de la cátedra ↔ práctica de examen

La teoría de la materia presenta el toolkit de testing de Spring (`@SpringBootTest`, `@MockBean`, `@DataJpaTest`,
`@WebMvcTest`, `@AutoConfigureMockMvc`, `TestEntityManager`, `TestRestTemplate`). Todo eso es correcto; acá se elige,
de ese toolkit, lo más rápido y aislado para cada capa. No hay contradicción — es un subconjunto:

| Concepto de la cátedra | Cómo se aplica acá | Por qué |
|---|---|---|
| `@MockBean` | En el **controller** (`@WebMvcTest`), para mockear el service | `@MockBean` necesita contexto Spring; `@WebMvcTest` levanta solo la capa web |
| Mock de dependencias en **service** | `@Mock`/`@InjectMocks` (Mockito puro), NO `@MockBean` | El service no necesita contexto Spring → test más rápido. `@MockBean` también funcionaría pero arrastra `@SpringBootTest` |
| `@Autowired` (modos byType/constructor de la teoría) | En el **código de producción** se usa inyección por constructor (= modo `constructor`); en los **tests** `@Autowired` aparece sobre `MockMvc`/`ObjectMapper` dentro de `@WebMvcTest` | Constructor es el modo de autowiring que la propia teoría lista, y el único que permite `@InjectMocks` |
| `@SpringBootTest` + `TestRestTemplate` | Solo si el enunciado pide integración end-to-end real | Caro; no hace falta para el split service/controller |
| `@DataJpaTest` + `TestEntityManager` | Solo si hay query custom en el repository | Ver apéndice |

> Si en tu examen evalúan explícitamente el uso de `@MockBean` *también* en services, es válido: cambiá el service-test
> a `@SpringBootTest` + `@MockBean`. Por defecto preferimos Mockito puro por velocidad, pero ambos estilos son correctos
> y la cátedra los enseña a los dos.

---

## Test de Service — Mockito puro

```java
@ExtendWith(MockitoExtension.class)
class PrestamoServiceTest {

    @Mock private PrestamoRepository prestamoRepository;
    @Mock private SocioRepository socioRepository;
    @Mock private LibroRepository libroRepository;
    @Mock private ModelMapper modelMapper;

    @InjectMocks private PrestamoService prestamoService;

    @Test
    @DisplayName("registrar lanza ReglaNegocio si el socio ya tiene un préstamo activo")
    void registrar_socioConPrestamoActivo_lanzaExcepcion() {
        // Arrange
        PrestamoRequestDTO dto = PrestamoRequestDTO.builder()
                .socioId(1L).libroId(1L)
                .fechaPrestamo(LocalDate.parse("2025-06-20"))
                .build();
        when(prestamoRepository.existsBySocioIdAndStatus(1L, "ACTIVO"))
                .thenReturn(true);

        // Act + Assert
        assertThrows(ReglaNegocioException.class,
                () -> prestamoService.registrar(dto));
    }

    @Test
    @DisplayName("registrar persiste el préstamo cuando los datos son válidos")
    void registrar_datosValidos_guardaPrestamo() {
        // Arrange
        PrestamoRequestDTO dto = PrestamoRequestDTO.builder()
                .socioId(1L).libroId(1L)
                .fechaPrestamo(LocalDate.parse("2025-06-20"))
                .build();
        when(prestamoRepository.existsBySocioIdAndStatus(anyLong(), anyString())).thenReturn(false);
        when(socioRepository.findById(1L)).thenReturn(Optional.of(new Socio()));
        when(libroRepository.findById(1L)).thenReturn(Optional.of(new Libro()));
        when(prestamoRepository.save(any(Prestamo.class))).thenAnswer(i -> i.getArgument(0));

        // Act
        PrestamoResponseDTO out = prestamoService.registrar(dto);

        // Assert
        assertNotNull(out);
        verify(prestamoRepository).save(any(Prestamo.class)); // la persistencia ES el comportamiento
    }
}
```

Reglas:
- Patrón **AAA** con comentarios `// Arrange`, `// Act`, `// Assert`.
- El bloque `Act` ejecuta el método bajo prueba **una sola vez**.
- `verify()` solo cuando la interacción con el mock ES el comportamiento a probar.
- Nombre del método: `metodo_escenario_resultado`.

---

## Test de Controller — @WebMvcTest + MockMvc

```java
@WebMvcTest(PrestamoController.class)
class PrestamoControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @MockBean private PrestamoService prestamoService;

    @Test
    @DisplayName("POST /api/v1/prestamos devuelve 200 con préstamo válido")
    void registrar_valido_devuelve200() throws Exception {
        // Arrange
        PrestamoResponseDTO resp = new PrestamoResponseDTO();
        resp.setId(100L);
        when(prestamoService.registrar(any())).thenReturn(resp);

        String body = """
            { "socio_id": 1, "libro_id": 2, "fecha_prestamo": "2025-06-20" }
            """;

        // Act + Assert
        mockMvc.perform(post("/api/v1/prestamos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(100));
    }

    @Test
    @DisplayName("POST /api/v1/prestamos devuelve 400 si el service lanza ReglaNegocio")
    void registrar_reglaViolada_devuelve400() throws Exception {
        // Arrange
        when(prestamoService.registrar(any()))
                .thenThrow(new ReglaNegocioException("El socio ya tiene un préstamo activo"));
        String body = "{ \"socio_id\": 1, \"libro_id\": 2, \"fecha_prestamo\": \"2025-06-20\" }";

        // Act + Assert
        mockMvc.perform(post("/api/v1/prestamos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }
}
```

> ⚠️ `@WebMvcTest` **no** carga el `@RestControllerAdvice` por defecto en todas las versiones; si los tests de error dan 500 en vez de 400, importar el handler con `@Import(GlobalExceptionHandler.class)` en la clase de test.

---

## Cobertura — apuntar a >80%

Para llegar a >80% en service y controller, cubrir por cada método:

| Tipo | Service | Controller |
|---|---|---|
| Happy path | resultado normal | 200/201 + JSON correcto |
| Validación / regla | `assertThrows` por cada regla del enunciado | 400 por cada regla |
| No encontrado | `assertThrows(RecursoNoEncontrado)` | 404 |
| Filtros (GET) | un test por criterio de filtro | query param → status 200 |

Medir con JaCoCo (`mvn test` + plugin). El número que evalúan suele ser sobre las clases `XService` y `XController`.

---

## Apéndice — herramientas que la cátedra mencionó pero rara vez se necesitan

- `@DataJpaTest` + `TestEntityManager`: solo si el enunciado pide una **query custom** en el repository (`findBySocioIdAndFechaPrestamoBetween`, etc.). Levanta solo la capa JPA con H2.
  ```java
  @DataJpaTest
  class PrestamoRepositoryTest {
      @Autowired private TestEntityManager em;
      @Autowired private PrestamoRepository repo;

      @Test
      void existsBySocioIdAndStatus_true() {
          // Arrange — persistir con em.persist(...)
          // Act — repo.existsBy...
          // Assert
      }
  }
  ```
- `@SpringBootTest` + `TestRestTemplate`: test de integración end-to-end real (levanta el contexto completo + servidor). Caro; usar solo si el enunciado lo pide.
- `@RunWith(SpringRunner.class)`: sintaxis **JUnit 4**. Con JUnit 5 (Spring Boot 3) se reemplaza por `@ExtendWith(SpringExtension.class)`, que ya viene implícito en `@WebMvcTest`/`@SpringBootTest`. No mezclar JUnit 4 y 5.

---

## Checklist testing

- [ ] Al menos un test de service y uno de controller por funcionalidad principal
- [ ] Services con `@ExtendWith(MockitoExtension.class)`, sin `@SpringBootTest`
- [ ] Controllers con `@WebMvcTest` + `MockMvc` + `@MockBean`
- [ ] `@Import(GlobalExceptionHandler.class)` si los tests de error lo requieren
- [ ] AAA con comentarios en cada test; `Act` ejecuta una sola vez
- [ ] Happy path + reglas de negocio + 404 + filtros cubiertos
- [ ] Cobertura estimada ≥ 80% en `XService` y `XController`
- [ ] `mvn test` pasa en verde
