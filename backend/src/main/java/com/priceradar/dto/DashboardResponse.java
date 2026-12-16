package com.priceradar.dto;

import com.priceradar.dto.ProductDtos.ProductSummaryResponse;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.List;

public record DashboardResponse(
        long monitoredProducts,
        long activeProducts,
        long productsWithPriceDrop,
        long alertsSent,
        BigDecimal potentialSavings,
        long productsWithFailures,
        LastRun lastAutomaticRun,
        ZonedDateTime nextAutomaticRun,
        List<ProductSummaryResponse> recentDrops
) {
    public record LastRun(Long id, Instant startedAt, Instant finishedAt, String status,
                          int totalProducts, int successfulCollections, int failedCollections,
                          int notificationsGenerated) {
    }
}
