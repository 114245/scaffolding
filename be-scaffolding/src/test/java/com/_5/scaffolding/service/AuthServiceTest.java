package com._5.scaffolding.service;

import com._5.scaffolding.dto.LoginRequestDTO;
import com._5.scaffolding.dto.RegisterRequestDTO;
import com._5.scaffolding.dto.TokenResponseDTO;
import com._5.scaffolding.dto.UserResponseDTO;
import com._5.scaffolding.entity.User;
import com._5.scaffolding.exception.BusinessRuleException;
import com._5.scaffolding.exception.InvalidCredentialsException;
import com._5.scaffolding.repository.UserRepository;
import com._5.scaffolding.security.JwtService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtService jwtService;

    @InjectMocks private AuthService authService;

    @Test
    @DisplayName("register hashes the password and persists the user")
    void register_newUser_hashesAndPersists() {
        // Arrange
        RegisterRequestDTO dto = new RegisterRequestDTO("ana", "1234");
        when(userRepository.existsByUsername("ana")).thenReturn(false);
        when(passwordEncoder.encode("1234")).thenReturn("HASH");
        when(userRepository.save(any(User.class)))
                .thenAnswer(i -> {
                    User u = i.getArgument(0);
                    u.setId(1L);
                    return u;
                });

        // Act
        UserResponseDTO out = authService.register(dto);

        // Assert
        assertEquals("ana", out.getUsername());
        assertEquals(1L, out.getId());
        verify(userRepository).save(any(User.class));
    }

    @Test
    @DisplayName("register throws BusinessRule if the username already exists")
    void register_existingUser_throwsBusinessRule() {
        // Arrange
        when(userRepository.existsByUsername("ana")).thenReturn(true);

        // Act + Assert
        assertThrows(BusinessRuleException.class,
                () -> authService.register(new RegisterRequestDTO("ana", "1234")));
    }

    @Test
    @DisplayName("login returns a token when credentials are valid")
    void login_validCredentials_returnsToken() {
        // Arrange
        User user = User.builder().id(1L).username("ana").password("HASH").build();
        when(userRepository.findByUsername("ana")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("1234", "HASH")).thenReturn(true);
        when(jwtService.generate(user)).thenReturn("TOKEN");

        // Act
        TokenResponseDTO out = authService.login(new LoginRequestDTO("ana", "1234"));

        // Assert
        assertEquals("TOKEN", out.getToken());
        assertEquals("ana", out.getUsername());
    }

    @Test
    @DisplayName("login throws InvalidCredentials if the user does not exist")
    void login_unknownUser_throwsInvalidCredentials() {
        // Arrange
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        // Act + Assert
        assertThrows(InvalidCredentialsException.class,
                () -> authService.login(new LoginRequestDTO("ghost", "1234")));
    }

    @Test
    @DisplayName("login throws InvalidCredentials if the password does not match")
    void login_wrongPassword_throwsInvalidCredentials() {
        // Arrange
        User user = User.builder().id(1L).username("ana").password("HASH").build();
        when(userRepository.findByUsername("ana")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "HASH")).thenReturn(false);

        // Act + Assert
        assertThrows(InvalidCredentialsException.class,
                () -> authService.login(new LoginRequestDTO("ana", "wrong")));
    }
}
