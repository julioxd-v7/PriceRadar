package com.priceradar.mapper;

import com.priceradar.dto.NotificationDtos.NotificationResponse;
import com.priceradar.entity.Notification;
import com.priceradar.entity.Product;
import com.priceradar.util.Money;

public final class NotificationMapper {

    private NotificationMapper() {
    }

    public static NotificationResponse toResponse(Notification n) {
        Product p = n.getProduct();
        return new NotificationResponse(
                n.getId(),
                p.getId(),
                p.getName(),
                p.getImageUrl(),
                p.getStore(),
                n.getNotificationType(),
                n.getPreviousPrice(),
                n.getCurrentPrice(),
                Money.saved(n.getPreviousPrice(), n.getCurrentPrice()),
                Money.dropPercent(n.getPreviousPrice(), n.getCurrentPrice()),
                n.getDeliveryStatus(),
                n.getAttempts(),
                n.getCreatedAt(),
                n.getSentAt(),
                n.getErrorMessage());
    }
}
