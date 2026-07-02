---
description: "Integración con la API REST del backend: mapeo snake_case↔camelCase, interceptores, manejo de errores HTTP y configuración CORS."
globs: "src/**/*.ts"
alwaysApply: true
---

# rules/04-api-integration.md — Integración con la API

Estas reglas son **no negociables**. El front consume el backend Spring; el contrato debe calzar exacto.

---

## snake_case (backend) ↔ camelCase (frontend)

> ⚠️ **Default: NO hay conversión automática snake↔camel.** No agregar un interceptor de mapeo de claves salvo que
> **el usuario lo pida explícitamente**. Un caso real de este scaffolding: un interceptor/`@JsonNaming` puesto "por
> las dudas" generó una divergencia silenciosa entre lo que el backend realmente enviaba (el `ObjectMapper` del
> backend no tenía `SnakeCaseStrategy` configurado, así que el JSON real era camelCase) y lo que el front esperaba
> (snake_case), y el bug se manifestó como pantallas que nunca cargaban — costó horas de debugging porque nadie
> sospechaba del mapeo automático. La causa raíz nunca es "hace falta un conversor genérico": es que el modelo del
> front no coincide exactamente con el JSON real. **Se soluciona alineando el nombre del campo, no agregando magia.**

**Default (siempre que el usuario no diga lo contrario) — alinear nombres a mano:**
Mirar la respuesta REAL del backend (pestaña Network, no solo el DTO Java) y modelar la interfaz TypeScript con esos
nombres exactos. Si el backend usa `@JsonProperty` para exponer snake_case en algún campo puntual, ese campo se llama
así en la interfaz; el resto sigue el casing real observado.
```ts
export interface Loan {
  id: number;
  memberId: number;     // si el backend expone camelCase (default de Spring Boot sin config extra)
  loanDate: string;
}
```

**Interceptor genérico de conversión — SOLO si el usuario lo pide explícitamente:**
Si el usuario pide un interceptor que convierta snake↔camel en cada request/response, se registra así, y a partir de
ahí los modelos van en camelCase y **no se vuelve a mapear a mano** (no mezclar mitad interceptor, mitad manual):
```ts
// app.config.ts
providers: [ provideHttpClient(withInterceptors([caseInterceptor])) ]
```

**Query params** suelen ir literales (`member_id`) aunque haya interceptor de body; verificá que el
`HttpParams.set('member_id', ...)` use el nombre que el backend espera realmente.

> Antes de asumir que hay un desajuste de casing: verificá el JSON real en Network. La causa más común de "el campo
> llega undefined" no es snake/camel — es un nombre de campo distinto entre el DTO del backend y la interfaz del front.

---

## Autenticación — token en cada request

Si el backend tiene auth (JWT), las requests a endpoints protegidos deben llevar `Authorization: Bearer <token>`. Esto
se resuelve con un **interceptor** (no agregando el header a mano en cada llamada). Ver `rules/05-auth-session.md`.

```ts
// app.config.ts — el interceptor de auth va junto al de case (si existe)
provideHttpClient(withInterceptors([authInterceptor, /* caseInterceptor */]))
```

- Sin el interceptor registrado, todo endpoint protegido devuelve **401** aunque estés logueado (olvido más común).
- Un **401** significa sesión ausente/expirada → redirigir a login. Un **403** significa recurso ajeno (ownership) →
  mostrar el mensaje del backend. Ver `rules/05-auth-session.md`.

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

- [ ] Sin interceptor de conversión snake/camel salvo pedido explícito del usuario; nombres alineados contra el JSON real (Network), no contra el DTO Java asumido
- [ ] `message` del backend mostrado al usuario en cada error
- [ ] Todo `subscribe` de mutación tiene rama `error`
- [ ] CORS configurado en el backend si front y back están en puertos distintos
- [ ] Forma del JSON del front idéntica a la response del backend
- [ ] Query params con el nombre exacto que espera el backend
- [ ] Si hay auth: `authInterceptor` registrado; 401 redirige a login; 403 muestra el mensaje (ver `05-auth-session.md`)
