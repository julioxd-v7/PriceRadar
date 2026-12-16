package com.priceradar.service;

import com.priceradar.dto.AuthDtos.*;
import com.priceradar.entity.Role;
import com.priceradar.entity.User;
import com.priceradar.exception.ConflictException;
import com.priceradar.exception.UnauthorizedException;
import com.priceradar.mapper.UserMapper;
import com.priceradar.repository.UserRepository;
import com.priceradar.security.JwtService;
import com.priceradar.util.Sanitizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    /** Hash usado para equalizar o tempo de resposta quando o e-mail não existe. */
    private final String dummyHash;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.dummyHash = passwordEncoder.encode("priceradar-timing-equalizer");
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("Já existe uma conta com este e-mail");
        }
        User user = new User();
        user.setName(Sanitizer.plainText(request.name(), 120));
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(Role.USER);
        userRepository.save(user);
        log.info("Novo usuário registrado id={}", user.getId());
        return issue(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());
        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);
        String hash = user != null ? user.getPasswordHash() : dummyHash;
        boolean matches = passwordEncoder.matches(request.password(), hash);
        if (user == null || !matches) {
            throw new UnauthorizedException("E-mail ou senha inválidos");
        }
        return issue(user);
    }

    private AuthResponse issue(User user) {
        JwtService.IssuedToken token = jwtService.generate(user);
        return new AuthResponse(token.token(), "Bearer", token.expiresAt(), UserMapper.toResponse(user));
    }

    public static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
