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
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Registration and login. The password is BCrypt-hashed on register and compared with
 * {@code matches} on login. The invalid-credentials message is generic (does not reveal
 * whether the user exists).
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public UserResponseDTO register(RegisterRequestDTO dto) {
        if (userRepository.existsByUsername(dto.getUsername())) {
            throw new BusinessRuleException("El usuario ya existe");
        }
        User user = User.builder()
                .username(dto.getUsername())
                .password(passwordEncoder.encode(dto.getPassword()))
                .build();
        User saved = userRepository.save(user);
        return new UserResponseDTO(saved.getId(), saved.getUsername());
    }

    public TokenResponseDTO login(LoginRequestDTO dto) {
        User user = userRepository.findByUsername(dto.getUsername())
                .orElseThrow(() -> new InvalidCredentialsException("Usuario o contraseña incorrectos"));
        if (!passwordEncoder.matches(dto.getPassword(), user.getPassword())) {
            throw new InvalidCredentialsException("Usuario o contraseña incorrectos");
        }
        return new TokenResponseDTO(jwtService.generate(user), user.getUsername());
    }
}
