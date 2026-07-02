---
description: "HTML semántico y accesibilidad obligatorios en todos los templates Angular."
globs: "src/**/*.html"
alwaysApply: true
---

# rules/06-semantic-html.md — HTML semántico y accesibilidad

Estas reglas son **no negociables**. El agente debe detectarlas en su propio output y corregirlas antes de entregar
cualquier template.

---

## Semántica — div-itis prohibida

Usar siempre la etiqueta semántica correcta en vez de `<div>` genérico cuando exista una con significado:
`<header>`, `<main>`, `<footer>`, `<nav>`, `<article>`, `<section>`, `<aside>`, `<figure>`, `<search>`, `<dialog>`,
`<time>`, `<mark>`, `<output>`.

```html
<!-- ❌ Div-itis -->
<div class="header">
  <div class="nav"><div class="link">Home</div></div>
</div>

<!-- ✅ Semántico -->
<header>
  <nav><a routerLink="/home">Home</a></nav>
</header>
```

## Jerarquía de headings

- **Un solo `<h1>`** por página/vista.
- La jerarquía nunca salta niveles: `h1 → h2 → h3`, no `h1 → h3`.

## Formularios accesibles

- **Todo `<input>` tiene `<label>`** vinculado por `for`/`id` (o el input envuelto por el `<label>`). El atributo
  `placeholder` **no reemplaza** al `<label>`.

```html
<!-- ❌ Input sin label -->
<input type="text" placeholder="Nombre" />

<!-- ✅ -->
<label for="nombre">Nombre</label>
<input id="nombre" type="text" formControlName="nombre" />
```

## Imágenes

- **Toda `<img>` tiene `alt`**: descriptivo si la imagen aporta información, vacío (`alt=""`) si es puramente decorativa.

```html
<!-- ❌ -->
<img src="board.png" />

<!-- ✅ -->
<img src="board.png" alt="Tablero de la partida con las posiciones de los jugadores" />
```

## ARIA — solo cuando el HTML nativo no alcanza

Atributos ARIA (`aria-expanded`, `aria-hidden`, `aria-label`, `aria-controls`) **solo** cuando la semántica nativa no
puede expresar el estado del componente (un dropdown custom, un modal). Si existe la etiqueta nativa que ya lo resuelve
(`<button>`, `<dialog>`, `<label>`), usarla en vez de simular con `<div role="...">`.

## Foco visible

`:focus-visible` debe ser visible en todos los elementos interactivos (botones, links, inputs, elementos con
`(click)`). No remover el outline de foco sin proveer un reemplazo visible.

---

## Checklist HTML semántico

- [ ] Sin `<div>`/`<span>` donde existe una etiqueta semántica equivalente
- [ ] Un solo `<h1>` por vista; jerarquía de headings sin saltos
- [ ] Cada `<input>` tiene `<label>` vinculado (no solo `placeholder`)
- [ ] Cada `<img>` tiene `alt` (descriptivo o `alt=""` si es decorativa)
- [ ] ARIA solo donde el HTML nativo es insuficiente
- [ ] Elementos interactivos con `:focus-visible` visible
