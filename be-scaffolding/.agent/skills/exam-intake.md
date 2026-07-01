---
name: exam-intake
description: "Plantilla mínima para transcribir a mano un enunciado de examen Spring Boot sin copiar toda la prosa. El agente expande la taquigrafía a contrato completo. Usar al inicio del examen, antes de spring-exam-workflow."
---

# skills/exam-intake.md — Transcripción mínima del enunciado

En el examen el enunciado se transcribe a mano (no se puede fotografiar). El objetivo de este skill es
**minimizar el tipeo**: vos escribís solo lo que el agente NO puede inferir; el agente reconstruye el resto
(getters, DTOs, capas, tests) a partir de las reglas de `.agent/rules/`.

> Regla de oro: NO copies la prosa del enunciado. Copiá datos. La prosa la reconstruye el agente.

---

## Qué SÍ hay que tipear (el agente no lo puede adivinar)

1. **Nombres exactos** de entidades, campos, rutas y query params.
2. **snake_case vs camelCase** de cada campo que viaja por la API (si difiere del nombre Java).
3. **Mensajes de error literales** y su código HTTP (suelen evaluarse carácter por carácter).
4. **Reglas de negocio** como lista corta de condiciones.
5. **Forma del JSON** cuando el response anida objetos o difiere del request.
6. **data.sql** si trae IDs fijos o nombres de columna no obvios.
7. **Tabla de puntos** (para priorizar).

## Qué NO hace falta tipear (lo pone el agente)

- Getters/setters, constructores, `@Builder` → Lombok.
- Estructura de capas, paquetes, inyección por constructor.
- Validaciones triviales obvias (`@NotBlank` en un nombre).
- Boilerplate de tests, ModelMapper config, ResponseEntity.

---

## PLANTILLA — copiá esto y completá

```
## APP
nombre: <app>           // ej: biblioteca
db: H2 mem | persistente

## ENTIDADES
<Entidad>(campo:Tipo, campoFK -> <OtraEntidad>, ...)
  # marcá FK con "-> Entidad". marcá obligatorios con *. ej:
  # Prestamo(socio* -> Socio, libro* -> Libro, fechaPrestamo:LocalDate*, status:String)

## RELACIONES (solo si no es obvio del FK de arriba)
<A> 1--N <B>            // ej: Pedido 1--N ItemPedido (cascade)
<A> N--1 <B>

## WIRE (solo campos cuyo JSON difiere del nombre Java)
<campoJava> = "<json_name>"   // ej: fechaPrestamo = "fecha_prestamo"
# o: TODA la clase X en snake_case

## ENDPOINTS
<MÉTODO> <ruta> [puntos]
  query: <param opcional>...           // si tiene
  body: { <campo>, ... }               // solo nombres
  resp: { <campo anidado>, ... }       // solo si difiere o anida
  reglas:
    - <condición> -> <código> "<mensaje literal>"
    - ...

## DATA.SQL (solo si IDs fijos o columnas no obvias)
<tabla>(col1, col2) ids: 1,2,3

## PUNTOS
<endpoint/tema>: <pts>   // para priorizar
```

---

## EJEMPLO completo (dominio biblioteca, transcripción abreviada)

```
## APP
nombre: biblioteca
db: H2 mem

## ENTIDADES
Socio(nombreCompleto:String*, email:String, activo:boolean, prestamosActivos:int)
Libro(titulo:String*, isbn:String*, status:String)     # DISPONIBLE | PRESTADO
Prestamo(socio* -> Socio, libro* -> Libro,
         fechaPrestamo:LocalDate*, fechaDevolucion:LocalDate, status:String)

## WIRE
nombreCompleto = "nombre_completo"
socioId = "socio_id"   (request); libroId = "libro_id"; fechaPrestamo = "fecha_prestamo"

## ENDPOINTS
GET /api/v1/prestamos [10]
  query: socio_id | libro_id | status   (SOLO 1 a la vez)
  resp: { id, socio{id,nombre_completo}, libro{id,titulo}, fecha_prestamo, status }

POST /api/v1/prestamos [40]
  body: { socio_id, libro_id, fecha_prestamo }
  reglas:
    - socio o libro no existen -> 400 "Socio o Libro no existen"
    - libro no DISPONIBLE -> 400 "El libro no está disponible"
    - socio con 3 préstamos activos -> 400 "El socio alcanzó el máximo de préstamos activos"
    - socio no habilitado -> 400 "El socio no está habilitado"

PUT /api/v1/prestamos/{id}/devolver [20]
  - libro vuelve a DISPONIBLE, prestamo a status DEVUELTO, baja prestamosActivos del socio
  - préstamo ya devuelto -> 400 "El préstamo ya fue devuelto"

## DOMINIO (límites)
- max 3 préstamos activos por socio
- un libro no puede estar en 2 préstamos activos

## PUNTOS
GET:10 POST:40 DEVOLVER:20 TESTS:30
```

Con eso el agente tiene todo. No hizo falta copiar un solo párrafo de prosa.

---

## Tras pegar la transcripción

Pedile al agente:
> "Esto es la transcripción abreviada del enunciado. Seguí `spring-exam-workflow.md` desde el Paso 0:
> validá que el contrato esté completo, preguntame SOLO los huecos críticos que falten, y después codificá."

El agente debe **preguntar antes de inventar** cuando falte: un mensaje de error literal, el código HTTP de una regla,
o si un campo va en snake o camel. Ver `spring-exam-workflow.md` Paso 0.
