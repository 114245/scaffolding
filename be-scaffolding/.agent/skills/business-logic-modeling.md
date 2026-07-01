---
name: business-logic-modeling
description: "Modelar lógica de negocio compleja y relaciones de entidades difíciles en Spring Boot: estados, transacciones, operaciones que tocan varias entidades, cupos/límites, y relaciones con datos extra. Usar cuando el enunciado tiene reglas de negocio no triviales o un modelo de datos enredado."
---

# skills/business-logic-modeling.md — Lógica de negocio y relaciones complejas

Donde está la dificultad real del examen. Este skill ataca: reglas que tocan varias entidades a la vez, estados/transiciones, cupos y límites, operaciones que deben ser atómicas, y relaciones que no son un simple `@ManyToOne`.

---

## 1. Modelar relaciones difíciles

Preguntas para elegir la anotación:

**¿La relación lleva datos propios?** (fecha, cantidad, monto, rol)
→ No es `@ManyToOne` directo: es una **entidad intermedia** con sus dos `@ManyToOne` + los campos extra.
Ej.: si "un socio toma prestado un libro en una fecha y lo devuelve en otra", el préstamo es una entidad: `Prestamo { @ManyToOne Socio; @ManyToOne Libro; LocalDate fechaPrestamo; LocalDate fechaDevolucion; }`.
*(Decisión de modelo: ¿el enunciado quiere guardar el historial de cada préstamo, o solo el estado actual del libro? Si solo importa el estado actual, alcanza con un campo en la entidad; si importa el historial, necesitás la entidad intermedia. Leerlo cambia todo el modelo.)*

**¿Es 1-a-muchos con ciclo de vida dependiente?** (ítems de un pedido, capítulos de un libro)
→ `@OneToMany(mappedBy, cascade=ALL, orphanRemoval=true)` en el padre + `@ManyToOne` en el hijo.

**¿Es "el actual/el último/el mayor"?** (último préstamo de un libro, mejor puntaje)
→ No es una colección: es un `@ManyToOne` a la entidad "ganadora" + el valor asociado, ambos guardados en el padre y **sobreescritos** en cada operación.

**¿Muchos-a-muchos?** Evitar `@ManyToMany` si la relación tiene atributos; modelar con entidad intermedia. `@ManyToMany` puro solo para asociaciones sin datos (ej. roles).

> Regla práctica: dibujar las entidades como cajas y las relaciones como flechas con cardinalidad antes de anotar nada. Si una flecha necesita una etiqueta con datos, esa flecha es una entidad.

---

## 2. Operaciones que tocan varias entidades → `@Transactional`

Cuando una operación modifica más de una entidad y todas deben persistir o ninguna, el método de service va anotado `@Transactional`. Ejemplo arquetípico: **registrar un préstamo** toca el libro (pasa a PRESTADO), el socio (sube su conteo de préstamos activos) y crea el préstamo:

```java
@Transactional
public PrestamoResponseDTO registrar(PrestamoRequestDTO dto) {
    // 1. Cargar y validar existencia (404 si no están)
    Socio socio = socioRepository.findById(dto.getSocioId())
            .orElseThrow(() -> new RecursoNoEncontradoException("Socio no existe"));
    Libro libro = libroRepository.findById(dto.getLibroId())
            .orElseThrow(() -> new RecursoNoEncontradoException("Libro no existe"));

    // 2. Validar reglas de negocio EN ORDEN (todas 4XX)
    if (!"DISPONIBLE".equals(libro.getStatus()))
        throw new ReglaNegocioException("El libro no está disponible");
    if (socio.getPrestamosActivos() >= MAX_PRESTAMOS_POR_SOCIO)
        throw new ReglaNegocioException("El socio alcanzó el máximo de préstamos activos");
    if (!socio.isActivo())
        throw new ReglaNegocioException("El socio no está habilitado");

    // 3. Aplicar efectos (atómico gracias a @Transactional)
    libro.setStatus("PRESTADO");
    socio.setPrestamosActivos(socio.getPrestamosActivos() + 1);

    Prestamo prestamo = Prestamo.builder()
            .socio(socio).libro(libro)
            .fechaPrestamo(dto.getFechaPrestamo())
            .status("ACTIVO")
            .build();

    libroRepository.save(libro);
    socioRepository.save(socio);
    Prestamo guardado = prestamoRepository.save(prestamo);

    return modelMapper.map(guardado, PrestamoResponseDTO.class);
}
```

Patrón que se repite: **(1) cargar+existencia → (2) validar reglas en orden → (3) aplicar efectos**. Nunca mezclar: no aplicar un efecto antes de haber pasado todas las validaciones, o quedás con estado a medias.

---

## 3. Cupos, límites y conteos por franja

Reglas tipo "máximo N por día", "máximo M por socio", "un cupo por franja horaria". No contar a mano con bucles: usar queries derivadas / `count`:

```java
// "máximo 100 préstamos activos en toda la biblioteca"
long activos = prestamoRepository.countByStatus("ACTIVO");
if (activos >= 100) throw new ReglaNegocioException("...");

// "cada socio: máximo 3 préstamos activos"
long delSocio = prestamoRepository.countBySocioIdAndStatus(socioId, "ACTIVO");
if (delSocio >= 3) throw new ReglaNegocioException("...");

// "un mismo libro no puede estar prestado dos veces"
if (prestamoRepository.existsByLibroIdAndStatus(libroId, "ACTIVO"))
    throw new ReglaNegocioException("...");
```

Generar franjas / slots a intervalos fijos (patrón útil cuando hay que crear cupos cada X minutos en un rango, ej. de 07:00 a 10:45 inclusive):
```java
LocalTime t = LocalTime.of(7, 0), fin = LocalTime.of(10, 45);
List<LocalDateTime> franjas = new ArrayList<>();
while (!t.isAfter(fin)) {                       // inclusive en 10:45
    franjas.add(LocalDateTime.of(fecha, t));
    t = t.plusMinutes(15);
}
```
> Cuidado con el "inclusive": `!t.isAfter(fin)` incluye 10:45; `t.isBefore(fin)` lo excluiría. Si el enunciado dice inclusive → usar `!isAfter`.

---

## 4. Estados y transiciones

Cuando una entidad tiene `status` ("DISPONIBLE", "PRESTADO") las reglas suelen ser sobre el estado actual y la transición válida:
- Alta del libro → crea en estado `DISPONIBLE`.
- Registrar préstamo → solo si está `DISPONIBLE`; transiciona a `PRESTADO`.
- Devolver → solo si está `PRESTADO`; vuelve a `DISPONIBLE`.
- Validar la **precondición de estado** antes de transicionar; lanzar 400 si el estado no lo permite.

Modelar el status como `String` si el enunciado lo trata como string (varios lo hacen), o `enum` si querés seguridad de tipos — pero si el JSON espera el string literal, asegurar que serialice igual (`@Enumerated(EnumType.STRING)`).

---

## 5. Fechas — fuente recurrente de bugs

- Formato del enunciado manda: `yyyy-MM-dd'T'HH:mm:ss` → `LocalDateTime`; `yyyy-MM-dd` → `LocalDate`.
- "Rango de un día" = `[fecha 00:00:00, fecha+1 00:00:00)` o usar `BETWEEN inicioDia, finDia`. Ser consistente con los límites.
- "Fecha futura" = `fecha.isAfter(LocalDateTime.now())`. "Activa entre start y end" = `!now.isBefore(start) && !now.isAfter(end)`.
- Parseo de query param de fecha: `@DateTimeFormat(iso = ...)` en el controller, no parsear a mano.
- Montos de dinero: `BigDecimal`, nunca `double`. Comparar con `.compareTo(...)`, no `==`.

---

## 6. Cómo descomponer una regla compleja del enunciado

1. Subrayá cada condición ("debe", "no puede", "solo si", "máximo", "ya existe").
2. Convertí cada una en un `if` con su excepción + mensaje literal.
3. Ordenalas: primero existencia (404/400 según enunciado), después reglas de estado/cupo, último las de recursos (balance).
4. Aplicá efectos solo después del último `if`.
5. Si la operación toca >1 entidad → `@Transactional`.
6. Un test por cada `if` (`assertThrows`) + uno del happy path.

---

## Checklist de lógica compleja

- [ ] Relaciones con datos extra modeladas como entidad intermedia, no `@ManyToMany`/`@ManyToOne` forzado
- [ ] Operaciones multi-entidad anotadas `@Transactional`
- [ ] Estructura cargar → validar (en orden) → aplicar efectos, sin mezclar
- [ ] Cupos/límites con `count`/`existsBy`, no bucles manuales
- [ ] Límites inclusivos/exclusivos de fecha y hora verificados contra el texto del enunciado
- [ ] Dinero en `BigDecimal` comparado con `compareTo`
- [ ] Cada condición del enunciado = un `if` + excepción con mensaje literal + un test
