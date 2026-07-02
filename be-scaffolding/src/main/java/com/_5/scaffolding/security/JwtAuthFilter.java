package com._5.scaffolding.security;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Filtro que autentica cada request a partir del header {@code Authorization: Bearer <token>}.
 * Si el token es válido, setea el Authentication en el SecurityContext (con el uid en details,
 * disponible para chequeos de ownership). Si falta o es inválido, la request sigue sin
 * autenticar y Spring Security responde 401 en los endpoints protegidos.
 */
@Component
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwtService;

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain)
            throws ServletException, IOException {

        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            try {
                Claims claims = jwtService.parse(header.substring(7));
                Object uid = claims.get("uid");
                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(claims.getSubject(), null, List.of());
                authentication.setDetails(uid == null ? null : ((Number) uid).longValue());
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (Exception ex) {
                // token inválido/expirado/malformado → seguir sin autenticar → 401 donde haga falta
                SecurityContextHolder.clearContext();
            }
        }
        filterChain.doFilter(request, response);
    }
}
