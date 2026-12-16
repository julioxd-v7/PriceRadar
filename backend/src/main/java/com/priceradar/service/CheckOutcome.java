package com.priceradar.service;

import java.math.BigDecimal;

/** Resultado da verificação de um produto (coleta + comparação). */
public record CheckOutcome(
        Long productId,
        boolean success,
        BigDecimal previousPrice,
        BigDecimal currentPrice,
        Long historyId,
        PriceChange change,
        String errorMessage,
        int notificationsGenerated
) {
    public enum PriceChange {
        FIRST_COLLECTION, DROP, RISE, UNCHANGED, UNAVAILABLE, FAILED
    }

    public static CheckOutcome failure(Long productId, String message) {
        return new CheckOutcome(productId, false, null, null, null, PriceChange.FAILED, message, 0);
    }

    public CheckOutcome withNotifications(int count) {
        return new CheckOutcome(productId, success, previousPrice, currentPrice, historyId, change, errorMessage, count);
    }

    public static PriceChange compare(BigDecimal previous, BigDecimal current) {
        if (current == null) return PriceChange.UNAVAILABLE;
        if (previous == null) return PriceChange.FIRST_COLLECTION;
        int cmp = current.compareTo(previous);
        return cmp < 0 ? PriceChange.DROP : cmp > 0 ? PriceChange.RISE : PriceChange.UNCHANGED;
    }
}
