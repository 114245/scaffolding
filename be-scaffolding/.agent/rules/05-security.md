---
description: "Seguridad obligatoria del backend: autenticación JWT stateless, passwords hasheadas con BCrypt, ownership de partidas, endpoints protegidos y no exponer entidades ni passwords. Cada punto es descuento explícito en el examen."
globs: "src/main/java/**/*.java"
alwaysApply: true
---

# rules/05-security.md — Seguridad, autenticación y autorización

Estas reglas son **no negociables**. El examen **descuenta explícitamente**: contraseñas en texto plano, exposición de
entidades completas en respuestas REST, devolución de passwords, autenticación falsificable, secretos JWT expuestos o
endpoints sin protección. La **ownership de partidas** (un usuario solo opera sus propias partidas) también se evalúa.

> **La auth JWT ya viene implementada en el scaffolding**: `User`, `AuthService`/`AuthController` (register/login),
> `JwtService`, `JwtAuthFilter`, `SecurityConfig` (stateless), `PasswordEncoder` (BCrypt) y los handlers 401/403. Esta
> regla NO se trata de escribir la auth de cero, sino de **respetar los estándares** al extenderla: proteger los
> endpoints nuevos, aplicar **ownership** en los recursos por usuario, y nunca exponer entidades/passwords. Si un
> enunciado no tuviera usuarios, la auth simplemente no se usa; no hay que quitarla.

---

## 1. Passwords — SIEMPRE hasheadas (BCrypt)

- **Nunca** guardar ni comparar passwords en texto plano. Hashear con `BCryptPasswordEncoder` al registrar; comparar
  con `.matches()` al loguear.
- El bean del encoder se registra una vez en `config`:

```java
@Bean
public PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }
```

```java
// register
user.setPassword(passwordEncoder.encode(dto.getPassword()));
// login
if (!passwordEncoder.matches(dto.getPassword(), user.getPassword()))
    throw new InvalidCredentialsException("Usuario o contraseña incorrectos");   // mensaje al usuario en español
```

> ⚠️ El hash de la password **jamás** viaja en un DTO de respuesta. El `UserResponseDTO` no tiene campo `password`.

---

## 2. No exponer entidades ni datos sensibles

- El controller **solo devuelve DTOs** (ver `01-dto-mapping.md`). Nunca serializar una `@Entity` directo: filtra mal,
  arrastra relaciones LAZY y expone campos internos (password hash, tokens, flags).
- El `UserResponseDTO` expone `id`, `username`, y lo que el enunciado pida — **nunca** `password`.
- Mensaje de login inválido **genérico** ("Usuario o contraseña incorrectos"): no revelar si el usuario existe.

---

## 3. JWT stateless — configuración

- Sesión **stateless** (`SessionCreationPolicy.STATELESS`): sin sesión en servidor, el token porta la identidad.
- El **secreto JWT NO se hardcodea** en el código: va en `application.properties` (`app.jwt.secret`, `app.jwt.expiration`)
  y se inyecta con `@Value`. En el repo no se commitea un secreto real de producción; para el examen un valor en
  properties está bien, pero **nunca** una constante embebida en una clase Java.
- CSRF deshabilitado para una API REST stateless con JWT (no hay cookies de sesión). CORS habilitado para el front.

```java
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {
    private final JwtAuthFilter jwtAuthFilter;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .cors(Customizer.withDefaults())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/v1/auth/**").permitAll()          // login/registro público
                .requestMatchers("/v3/api-docs/**", "/swagger-ui/**").permitAll()
                .anyRequest().authenticated())                            // TODO lo demás protegido
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
```

---

## 4. Filtro JWT — validar el token en cada request

- Un `OncePerRequestFilter` lee el header `Authorization: Bearer <token>`, valida firma y expiración, y setea el
  `Authentication` en el `SecurityContext`. Si el token falta o es inválido en un endpoint protegido → **401**.
- La validación de firma usa el mismo secreto: un token con firma cambiada **no** debe validar (autenticación no
  falsificable). El `JwtAuthFilter` del scaffolding ya lo hace; no reimplementarlo.

---

## 5. Ownership — un usuario solo opera SUS partidas

Autenticación (quién sos) ≠ autorización (qué podés tocar). Estar logueado no habilita a jugar la partida de otro.

- El endpoint identifica al usuario autenticado (`Authentication`/`@AuthenticationPrincipal`), **no** confía en un
  `userId` que venga en el body (falsificable).
- El service compara el dueño de la partida contra el usuario autenticado; si no coincide → **403** (`ForbiddenAccessException`).

```java
public void playTurn(Long gameId, Long authenticatedUserId) {
    Game game = gameRepository.findById(gameId)
            .orElseThrow(() -> new ResourceNotFoundException("La partida no existe"));   // 404
    if (!game.getOwner().getId().equals(authenticatedUserId))
        throw new ForbiddenAccessException("No sos dueño de esta partida");              // 403
    // ... aplicar la jugada y persistir
}
```

> Regla: **la identidad del actor sale del token, no del request body.** Nunca `dto.getUserId()` para decidir
> permisos — un atacante lo cambia. Usar el principal autenticado.

---

## 6. Códigos HTTP de seguridad

| Situación | Código |
|---|---|
| Falta token / token inválido / expirado en endpoint protegido | **401** Unauthorized |
| Autenticado pero sin permiso sobre el recurso (partida ajena) | **403** Forbidden |
| Credenciales inválidas en login | **401** (o 400 según enunciado) con mensaje genérico |

Registrar `ForbiddenAccessException → 403` y `InvalidCredentialsException → 401` en el `GlobalExceptionHandler`
(ver `03-error-handling.md`).

---

## Checklist seguridad

- [ ] Passwords hasheadas con BCrypt; nunca texto plano; nunca en un DTO de respuesta
- [ ] El controller solo devuelve DTOs; ninguna entidad se serializa al cliente
- [ ] JWT stateless; secreto en `application.properties` (`@Value`), no embebido en código
- [ ] Endpoints protegidos por defecto; solo `/auth/**` (y docs) públicos
- [ ] Filtro JWT valida firma y expiración; token falsificado → 401
- [ ] Ownership verificada contra el usuario autenticado (del token), no contra el body → 403 si no coincide
- [ ] `ForbiddenAccessException`→403 y `InvalidCredentialsException`→401 con handler
- [ ] Mensaje de login inválido genérico (no revela si el usuario existe)
