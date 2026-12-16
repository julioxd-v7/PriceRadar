package com.priceradar.service;

import com.priceradar.dto.ProductDtos.CheckResponse;
import org.springframework.stereotype.Service;

/** Verificação manual disparada pelo usuário (POST /api/products/{id}/check). */
@Service
public class ProductCheckFacade {

    private final ProductService productService;
    private final ProductMonitorService monitorService;

    public ProductCheckFacade(ProductService productService, ProductMonitorService monitorService) {
        this.productService = productService;
        this.monitorService = monitorService;
    }

    public CheckResponse checkNow(Long userId, Long productId) {
        productService.owned(userId, productId);
        CheckOutcome outcome = monitorService.monitor(productId, null);
        String message = outcome.success()
                ? switch (outcome.change()) {
                    case DROP -> "O preço caiu!";
                    case RISE -> "O preço subiu.";
                    case UNCHANGED -> "Preço sem alteração.";
                    case FIRST_COLLECTION -> "Primeiro preço registrado.";
                    case UNAVAILABLE -> "Produto indisponível no momento.";
                    case FAILED -> "Falha na coleta.";
                }
                : "Falha na coleta: " + outcome.errorMessage();
        return new CheckResponse(outcome.success(), message, outcome.previousPrice(), outcome.currentPrice(),
                outcome.change().name(), outcome.notificationsGenerated(),
                productService.summary(userId, productId));
    }
}
