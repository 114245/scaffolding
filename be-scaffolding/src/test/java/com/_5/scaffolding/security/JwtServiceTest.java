package com._5.scaffolding.security;

import com._5.scaffolding.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtServiceTest {

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "secret",
                "test-secret-long-enough-of-at-least-32-bytes-0123456789");
        ReflectionTestUtils.setField(jwtService, "expirationMs", 3_600_000L);
    }

    @Test
    @DisplayName("generates a token and parses back username and uid")
    void generate_and_parse_roundtrip() {
        // Arrange
        User user = User.builder().id(7L).username("ana").password("HASH").build();

        // Act
        String token = jwtService.generate(user);

        // Assert
        assertNotNull(token);
        assertEquals("ana", jwtService.extractUsername(token));
        assertEquals(7L, jwtService.extractUid(token));
    }

    @Test
    @DisplayName("parse throws on a tampered-signature token (not forgeable)")
    void parse_tamperedToken_throws() {
        // Arrange
        User user = User.builder().id(7L).username("ana").password("HASH").build();
        String token = jwtService.generate(user);
        String tampered = token.substring(0, token.length() - 2) + "xx";

        // Act + Assert
        assertThrows(Exception.class, () -> jwtService.parse(tampered));
    }
}
