package com.priceradar.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank(message = "Informe o nome") @Size(max = 120) String name,
            @NotBlank(message = "Informe o e-mail") @Email(message = "E-mail inválido") @Size(max = 254) String email,
            @NotBlank(message = "Informe a senha")
            @Size(min = 8, max = 72, message = "A senha deve ter entre 8 e 72 caracteres") String password
    ) {
    }

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank @Size(max = 72) String password
    ) {
    }

    public record AuthResponse(String token, String tokenType, Instant expiresAt, UserResponse user) {
    }

    public record UserResponse(
            Long id,
            String name,
            String email,
            String role,
            String notificationEmail,
            boolean notifyPriceDrop,
            boolean notifyTargetReached,
            BigDecimal minDropPercent,
            Instant createdAt
    ) {
    }

    public record UpdateSettingsRequest(
            @NotBlank @Size(max = 120) String name,
            @Email(message = "E-mail de notificação inválido") @Size(max = 254) String notificationEmail,
            boolean notifyPriceDrop,
            boolean notifyTargetReached,
            @NotNull @DecimalMin("0.00") @DecimalMax("100.00") @Digits(integer = 3, fraction = 2) BigDecimal minDropPercent
    ) {
    }
}
