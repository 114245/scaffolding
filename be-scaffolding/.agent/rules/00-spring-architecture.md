---
description: "Arquitectura por capas, flujo de datos y contrato de API obligatorios para backend Spring Boot."
globs: "src/main/java/**/*.java"
alwaysApply: true
---

# rules/00-spring-architecture.md — Arquitectura y flujo de datos

Estas reglas son **no negociables**. El agente debe detectarlas en su propio output y corregirlas antes de entregar.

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
├── service         // @Service — lógica de negocio, mapea DTO↔Entity
├── repository      // interfaces JpaRepository<Entity, Long>
├── entity          // @Entity JPA
├── dto             // request/response DTOs
├── exception       // excepciones de dominio + GlobalExceptionHandler
└── config          // ModelMapper, CORS, beans
```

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
public class PrestamoService {
    private final PrestamoRepository prestamoRepository;
    private final SocioRepository socioRepository;
    private final ModelMapper modelMapper;
    // constructor generado por Lombok → inyección automática
}
```

---

## Contrato de API — estricto

- **Respetar al pie de la letra** rutas, métodos HTTP, nombres de campos y formato JSON del enunciado. Cambiar el contrato invalida puntos.
- Rutas versionadas tal como las pida el enunciado (ej. `/api/v1/prestamos`).
- Si el enunciado muestra un JSON de ejemplo, ese JSON es la fuente de verdad para los nombres de campo (snake_case vs camelCase) y la forma anidada. Ver `01-dto-mapping.md`.
- Códigos HTTP: 200/201 éxito, 400 validación/regla de negocio, 404 recurso inexistente, 500 solo errores no controlados. Ver `03-error-handling.md`.

---

## Checklist de capa

- [ ] El controller no importa ninguna clase `@Entity`
- [ ] El mapeo DTO↔Entity vive solo en el service
- [ ] Todas las dependencias se inyectan por constructor (`private final`), sin `@Autowired` en campos
- [ ] Las rutas y el JSON coinciden exactamente con el enunciado
- [ ] Cada capa está en su paquete correspondiente
