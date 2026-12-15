package com.priceradar.controller;

import com.priceradar.dto.AuthDtos.UpdateSettingsRequest;
import com.priceradar.dto.AuthDtos.UserResponse;
import com.priceradar.security.CurrentUser;
import com.priceradar.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users/me")
@Tag(name = "Usuário", description = "Perfil e preferências de notificação")
@SecurityRequirement(name = "bearerAuth")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    @Operation(summary = "Dados do usuário autenticado")
    public UserResponse me() {
        return userService.me(CurrentUser.id());
    }

    @PutMapping("/settings")
    @Operation(summary = "Atualiza nome, e-mail de notificação e preferências de alerta")
    public UserResponse updateSettings(@Valid @RequestBody UpdateSettingsRequest request) {
        return userService.updateSettings(CurrentUser.id(), request);
    }
}
