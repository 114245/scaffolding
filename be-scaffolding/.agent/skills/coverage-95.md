---
name: coverage-95
description: "Estrategia para alcanzar y verificar la cobertura mínima obligatoria (80% o 95% según el enunciado) medida con JaCoCo, sin exclusiones injustificadas. Cómo la evalúan los profesores, la acción de mayor impacto (lombok.config), qué testear y verificación. Usar cuando la consigna exige cobertura mínima."
---

# skills/coverage-95.md — Cobertura obligatoria (JaCoCo) sin trampas

La consigna exige una **cobertura mínima** del **95%** medida con JaCoCo.
Por debajo del mínimo **desaprueba directo**; **bajar el umbral o excluir clases injustificadamente también desaprueba**.
Esta skill es el plan para llegar al número **real** y verificarlo antes de entregar.

---

## Cómo lo evalúan los profesores (caso real analizado)

Se analizó un examen **desaprobado por 73% de cobertura** (proyecto "Camino Mortal"). Hallazgos, medidos con JaCoCo:

- Miden **cobertura de LÍNEA** sobre la **totalidad de las clases** de la solución. En ese proyecto la línea daba
  **74.5%** (≈ el 73% informado). El enunciado lo dice explícito: _"considerando la totalidad de las clases… no se
  aceptarán mediciones parciales ni exclusiones injustificadas para alcanzar el porcentaje."_
- El desastre no era la lógica del juego (los efectos de casilla estaban ~85-100%): era el **boilerplate de Lombok**.
  Los DTOs con `@Data @Builder` sumaban **cientos de líneas/instrucciones sin cubrir** (un solo DTO: 302 instrucciones,
  0 cubiertas), más cada clase `XBuilder` generada, `ErrorApi`, y los builders de las entidades.
- Los otros huecos reales: los **servicios orquestadores** apenas testeados (el service principal: 178 instrucciones
  perdidas / 12 cubiertas) y el **GlobalExceptionHandler** sin tests.

> Moraleja: no alcanza con testear "lo divertido" (el motor). La cobertura se mide sobre **todo**, y lo que hunde el
> número es (1) el código generado por Lombok y (2) los servicios de orquestación sin tests.

---

## Paso 1 — `lombok.config` (la acción de MAYOR impacto)

Crear en la raíz del backend un archivo `lombok.config` con:

```
lombok.addLombokGeneratedAnnotation = true
config.stopBubbling = true
```

Esto hace que Lombok marque su código generado con `@lombok.Generated`, y **JaCoCo ignora automáticamente lo anotado
`@Generated`**. Así los getters/setters/`@Builder`/`equals`/`hashCode`/`toString` **dejan de contar** en la cobertura.
Es **legítimo**: excluye _boilerplate generado_, no tu lógica (no es una "exclusión injustificada de clases").

**Impacto medido en el caso real**: con solo agregar ese archivo, la cobertura de línea pasó de **74.5% → 80.6%**
(y la de instrucción de 45.5% → 79.0%). Ese proyecto **habría aprobado** con una línea de config. Este scaffolding ya
lo trae; si arrancás uno nuevo, es lo primero que se agrega.

---

## Paso 2 — Excludes de JaCoCo: SOLO el main

Como los profesores miden sobre todo y penalizan exclusiones injustificadas, en el `pom.xml` se excluye **únicamente**
la clase `@SpringBootApplication` (no tiene lógica testeable). **No** excluir `dto/`, `config/`, `model/` ni servicios:
con `lombok.config` los DTOs/entidades ya casi no restan, y lo que quede se cubre testeando.

```xml
<excludes>
  <exclude>**/ScaffoldingApplication.*</exclude>
</excludes>
```

> **Prohibido** excluir paquetes con lógica (dto con validaciones propias, config con lógica, services) para "llegar".
> **Prohibido** bajar el `<minimum>` de un `jacoco:check`. Ambas cosas son desaprobación directa.

---

## Paso 3 — Testear lo que Lombok NO tapa (la lógica real)

Después del Paso 1, lo que queda rojo es **tu código**. Por capa:

| Capa                                             | Qué cubrir                                                                                                                 |
| ------------------------------------------------ | -------------------------------------------------------------------------------------------------------------------------- |
| **Dominio del juego**                            | cada método + **cada rama**: zonas, vidas, dado, "pasarse", victoria, **desempate** (POJOs, sin mocks)                     |
| **Servicios orquestadores** (los que más restan) | happy path + **cada regla** (`assertThrows`) + 404 + 403 + `verify(save)`. Es donde el examen desaprobado perdía casi todo |
| **Controller**                                   | 200/201 + cada error (400/401/403/404) por endpoint                                                                        |
| **GlobalExceptionHandler**                       | se cubre disparando cada excepción desde los tests de controller                                                           |
| **DTOs con lógica propia**                       | si un DTO tiene validación/lógica no-Lombok, un test que la ejerza (lo Lombok ya no cuenta)                                |

> El azar detrás de interfaz (`Dice`) permite cubrir las ramas que dependen de la tirada. Sin eso quedan rojas.

---

## Paso 4 — Loop de verificación (antes de entregar)

```bash
./mvnw clean test
# abrir target/site/jacoco/index.html  (o parsear target/site/jacoco/jacoco.csv)
```

1. Mirar la **cobertura de LÍNEA total** (es la que evalúan) y las clases rojas.
2. Por cada clase con lógica por debajo del mínimo: escribir el test que falta (priorizar servicios de orquestación).
3. Repetir hasta que el **total de línea ≥ el mínimo del enunciado** (80% o 95%).
4. Confirmar **0 tests fallidos** y que **todo compila** (un test que no compila = examen no corregible).

Parseo rápido del total desde la consola:

```bash
awk -F, 'NR>1{lm+=$8;lc+=$9} END{printf "LINE: %.1f%%\n",100*lc/(lc+lm)}' target/site/jacoco/jacoco.csv
```

---

## Errores que dejan la cobertura baja (todos vistos en el examen desaprobado)

- **No tener `lombok.config`** → DTOs/entidades con `@Data @Builder` hunden el número. #1 error.
- **Servicios de orquestación sin tests** → son enormes y concentran lógica; el service principal estaba al 6%.
- Lógica del juego metida en el controller → cara de cubrir con `@WebMvcTest`. Movela al dominio/service.
- `new Random()` suelto → ramas del azar sin cubrir. Inyectá `Dice`.
- Olvidar los caminos de error (404/403/400) y el `GlobalExceptionHandler`.

---

## Checklist cobertura

- [ ] `lombok.config` con `addLombokGeneratedAnnotation = true` presente en la raíz del backend
- [ ] `./mvnw clean test` verde y `jacoco.csv`/`index.html` revisado (LÍNEA total ≥ mínimo del enunciado)
- [ ] Excludes de JaCoCo = solo la clase main (sin excluir dto/config/services)
- [ ] Servicios de orquestación testeados (happy + reglas + 404 + 403 + `verify(save)`)
- [ ] Dominio cubierto rama por rama; azar inyectado
- [ ] Umbral del `jacoco:check` NO bajado; ninguna clase con lógica excluida
