package com.priceradar.controller;

import com.priceradar.dto.NotificationDtos.NotificationResponse;
import com.priceradar.dto.PageResponse;
import com.priceradar.entity.DeliveryStatus;
import com.priceradar.security.CurrentUser;
import com.priceradar.service.NotificationQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
@Tag(name = "Notificações", description = "Central de alertas gerados pelo sistema")
@SecurityRequirement(name = "bearerAuth")
public class NotificationController {

    private final NotificationQueryService queryService;

    public NotificationController(NotificationQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping
    @Operation(summary = "Lista as notificações do usuário, com filtro opcional por status de envio")
    public PageResponse<NotificationResponse> list(
            @RequestParam(required = false) DeliveryStatus status,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return queryService.list(CurrentUser.id(), status, pageable);
    }
}
