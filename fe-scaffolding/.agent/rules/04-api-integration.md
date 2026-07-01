---
description: "Integración con la API REST del backend: mapeo snake_case↔camelCase, interceptores, manejo de errores HTTP y configuración CORS."
globs: "src/**/*.ts"
alwaysApply: true
---

# rules/04-api-integration.md — Integración con la API

Estas reglas son **no negociables**. El front consume el backend Spring; el contrato debe calzar exacto.

---

## snake_case (backend) ↔ camelCase (frontend)

El backend manda/espera snake_case en varios enunciados (`fecha_prestamo`, `nombre_completo`, `socio_id`). En Angular
los modelos van en camelCase. Dos enfoques — **leé el enunciado**:

**A) Interceptor automático (si el enunciado lo provee):**
Algunos enunciados proveen un interceptor que convierte snake↔camel automáticamente. Si está, **no transformes a mano**:
los modelos van en camelCase y el interceptor traduce en cada request/response.
```ts
// app.config.ts
providers: [ provideHttpClient(withInterceptors([caseInterceptor])) ]
```
El interceptor: convierte el body saliente camelCase→snake_case y el entrante snake_case→camelCase. Si ya viene dado,
solo registrarlo. Si hay que escribirlo, mapear recursivamente las claves del objeto JSON.

**B) Sin interceptor — mapear en el modelo/service:**
Si no hay interceptor, alinear el nombre con lo que manda el backend. Opciones:
- Modelar la interfaz con los nombres tal como llegan (`nombre_completo`) — feo pero directo.
- O mapear en el service tras recibir: `{ nombreCompleto: dto.nombre_completo, ... }`.

> Decisión: si el enunciado menciona interceptor → camelCase + interceptor. Si no → alinear nombres con el backend.
> Nunca mezclar (mitad interceptor, mitad manual) → bugs silenciosos.

**Query params** suelen ir literales (`socio_id`) aunque haya interceptor de body; verificá que el `HttpParams.set('socio_id', ...)` use el nombre que el backend espera.

---

## Manejo de errores HTTP

El backend devuelve `{ "status": 400, "message": "..." }`. Mostrar ese `message` al usuario.

```ts
// en el service
registrar(dto: PrestamoRequest): Observable<Prestamo> {
  return this.http.post<Prestamo>(this.base, dto).pipe(
    catchError((err: HttpErrorResponse) =>
      throwError(() => new Error(err.error?.message ?? 'Error inesperado')))
  );
}
```
```ts
// en el componente
this.svc.registrar(dto).subscribe({
  next: () => { this.exito = 'Préstamo registrado'; this.guardado.emit(); },
  error: (e) => this.error = e.message,           // muestra el mensaje del backend
});
```
```html
@if (error) { <p class="text-red-600">{{ error }}</p> }
@if (exito) { <p class="text-green-600">{{ exito }}</p> }
```

- Distinguir códigos si hace falta: `err.status === 404` vs `400`.
- Nunca dejar el `error` sin manejar → los enunciados penalizan la falta de manejo de errores.

---

## CORS — del lado del backend

El error CORS aparece en el navegador pero se resuelve en Spring. Si el front (`localhost:4200`) no puede llamar al
backend (`localhost:8080`), agregar en el backend:

```java
@Configuration
public class CorsConfig implements WebMvcConfigurer {
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins("http://localhost:4200")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS");
    }
}
```
O `@CrossOrigin("http://localhost:4200")` sobre el controller. Preferir la config global.

> Si ves "blocked by CORS policy" en la consola del navegador, el problema NO es Angular: es el backend que falta configurar.

---

## Verificar el contrato contra el backend

- La forma del JSON que consume el front debe coincidir con la response real del backend (campos anidados incluidos).
- Probar con el backend corriendo: `ng serve` + backend en 8080. Revisar la pestaña Network del navegador.
- Tipos: las fechas viajan como `string` ISO; parsear/format con el pipe `date` en el template.

---

## Checklist integración

- [ ] Estrategia snake/camel definida (interceptor si el enunciado lo da; si no, nombres alineados)
- [ ] `message` del backend mostrado al usuario en cada error
- [ ] Todo `subscribe` de mutación tiene rama `error`
- [ ] CORS configurado en el backend si front y back están en puertos distintos
- [ ] Forma del JSON del front idéntica a la response del backend
- [ ] Query params con el nombre exacto que espera el backend
