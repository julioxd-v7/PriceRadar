package com.priceradar.security;

import com.priceradar.entity.Role;

/**
 * Principal armazenado no SecurityContext após a validação do JWT.
 * Evita consultar o banco a cada requisição autenticada.
 */
public record AuthenticatedUser(Long id, String email, Role role) {

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
