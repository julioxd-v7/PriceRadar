package com.priceradar.mapper;

import com.priceradar.dto.NotificationDtos.NotificationResponse;
import com.priceradar.dto.ProductDtos.*;
import com.priceradar.entity.PriceHistory;
import com.priceradar.entity.Product;
import com.priceradar.util.Money;

import java.math.BigDecimal;
import java.util.List;

public final class ProductMapper {

    private ProductMapper() {
    }

    public static ProductSummaryResponse toSummary(Product p, List<BigDecimal> sparkline) {
        return new ProductSummaryResponse(
                p.getId(), p.getName(), p.getUrl(), p.getImageUrl(), p.getStore(), p.getCurrency(),
                p.getCurrentPrice(), p.getPreviousPrice(),
                Money.variationPercent(p.getPreviousPrice(), p.getCurrentPrice()),
                p.getTargetPrice(), p.getMonitoringStatus(), p.getAvailability(),
                p.getConsecutiveFailures(), p.getLastError(), p.getLastCheckedAt(), sparkline);
    }

    public static ProductDetailResponse toDetail(Product p, PriceStatistics stats,
                                                 List<NotificationResponse> notifications) {
        return new ProductDetailResponse(
                p.getId(), p.getName(), p.getUrl(), p.getImageUrl(), p.getStore(), p.getCurrency(),
                p.getCurrentPrice(), p.getPreviousPrice(), p.getTargetPrice(),
                p.getMonitoringStatus(), p.getAvailability(), p.getConsecutiveFailures(), p.getLastError(),
                p.getCreatedAt(), p.getUpdatedAt(), p.getLastCheckedAt(), stats, notifications);
    }

    public static PricePointResponse toPoint(PriceHistory h) {
        return new PricePointResponse(h.getPrice(), h.getAvailability(), h.getCollectedAt());
    }
}
