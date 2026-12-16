package com.priceradar.dto;

import com.priceradar.entity.DeliveryStatus;
import com.priceradar.entity.NotificationType;

import java.math.BigDecimal;
import java.time.Instant;

public final class NotificationDtos {

    private NotificationDtos() {
    }

    public record NotificationResponse(
            Long id,
            Long productId,
            String productName,
            String productImageUrl,
            String store,
            NotificationType notificationType,
            BigDecimal previousPrice,
            BigDecimal currentPrice,
            BigDecimal savedAmount,
            BigDecimal discountPercent,
            DeliveryStatus deliveryStatus,
            int attempts,
            Instant createdAt,
            Instant sentAt,
            String errorMessage
    ) {
    }
}
