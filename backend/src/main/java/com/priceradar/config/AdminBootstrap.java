package com.priceradar.config;

import com.priceradar.entity.Role;
import com.priceradar.entity.User;
import com.priceradar.repository.UserRepository;
import com.priceradar.service.AuthService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cria (ou promove) o administrador definido em ADMIN_EMAIL/ADMIN_PASSWORD.
 * Se as variáveis não existirem, nada é feito.
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;

    public AdminBootstrap(UserRepository userRepository,
                          PasswordEncoder passwordEncoder,
                          @Value("${priceradar.admin.email:}") String adminEmail,
                          @Value("${priceradar.admin.password:}") String adminPassword) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (adminEmail == null || adminEmail.isBlank()) {
            return;
        }
        String email = AuthService.normalizeEmail(adminEmail);
        userRepository.findByEmailIgnoreCase(email).ifPresentOrElse(user -> {
            if (user.getRole() != Role.ADMIN) {
                user.setRole(Role.ADMIN);
                log.info("Usuário id={} promovido a ADMIN", user.getId());
            }
        }, () -> {
            if (adminPassword == null || adminPassword.length() < 12) {
                log.warn("ADMIN_PASSWORD ausente ou com menos de 12 caracteres; administrador não criado.");
                return;
            }
            User admin = new User();
            admin.setName("Administrador");
            admin.setEmail(email);
            admin.setPasswordHash(passwordEncoder.encode(adminPassword));
            admin.setRole(Role.ADMIN);
            userRepository.save(admin);
            log.info("Administrador inicial criado");
        });
    }
}
