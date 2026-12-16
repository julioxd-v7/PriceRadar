package com.priceradar.dto;

import com.priceradar.entity.Availability;
import com.priceradar.entity.MonitoringStatus;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class ProductDtos {

    private ProductDtos() {
    }

    public record CreateProductRequest(
            @NotBlank(message = "Informe a URL do produto")
            @Size(max = 2048, message = "URL muito longa") String url,
            @DecimalMin(value = "0.01", message = "O preço-alvo deve ser positivo")
            @DecimalMax(value = "10000000.00") @Digits(integer = 12, fraction = 2) BigDecimal targetPrice
    ) {
    }

    public record UpdateProductRequest(
            @NotBlank(message = "Informe o nome") @Size(max = 500) String name,
            @DecimalMin(value = "0.01", message = "O preço-alvo deve ser positivo")
            @DecimalMax(value = "10000000.00") @Digits(integer = 12, fraction = 2) BigDecimal targetPrice
    ) {
    }

    /** Item da listagem "Meus produtos", com mini-série para o gráfico resumido. */
    public record ProductSummaryResponse(
            Long id,
            String name,
            String url,
            String imageUrl,
            String store,
            String currency,
            BigDecimal currentPrice,
            BigDecimal previousPrice,
            BigDecimal variationPercent,
            BigDecimal targetPrice,
            MonitoringStatus monitoringStatus,
            Availability availability,
            int consecutiveFailures,
            String lastError,
            Instant lastCheckedAt,
            List<BigDecimal> sparkline
    ) {
    }

    public record ProductDetailResponse(
            Long id,
            String name,
            String url,
            String imageUrl,
            String store,
            String currency,
            BigDecimal currentPrice,
            BigDecimal previousPrice,
            BigDecimal targetPrice,
            MonitoringStatus monitoringStatus,
            Availability availability,
            int consecutiveFailures,
            String lastError,
            Instant createdAt,
            Instant updatedAt,
            Instant lastCheckedAt,
            PriceStatistics statistics,
            List<NotificationDtos.NotificationResponse> notifications
    ) {
    }

    public record PriceStatistics(
            BigDecimal currentPrice,
            BigDecimal initialPrice,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            BigDecimal averagePrice,
            /* Redução em relação ao preço inicial (positivo = ficou mais barato). */
            BigDecimal dropFromInitialPercent,
            /* Variação em relação à coleta válida anterior. */
            BigDecimal variationFromPreviousPercent,
            long samples,
            Instant lastUpdatedAt
    ) {
    }

    public record PricePointResponse(BigDecimal price, Availability availability, Instant collectedAt) {
    }

    public record CheckResponse(
            boolean success,
            String message,
            BigDecimal previousPrice,
            BigDecimal currentPrice,
            String priceChange,
            int notificationsGenerated,
            ProductSummaryResponse product
    ) {
    }
}
