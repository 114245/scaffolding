package com._5.scaffolding.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Respuesta de un login exitoso. Expone el token JWT y el username.
 * NUNCA expone la password ni la entidad Usuario completa.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TokenResponseDTO {

    private String token;

    private String username;
}
