package com.priceradar.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Operações monetárias com BigDecimal (sempre 2 casas, arredondamento HALF_UP). */
public final class Money {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private Money() {
    }

    public static BigDecimal scale(BigDecimal value) {
        return value == null ? null : value.setScale(2, RoundingMode.HALF_UP);
    }

    /** Percentual de redução de {@code from} para {@code to}. Positivo quando o preço caiu. */
    public static BigDecimal dropPercent(BigDecimal from, BigDecimal to) {
        if (from == null || to == null || from.signum() <= 0) {
            return null;
        }
        return from.subtract(to).multiply(HUNDRED).divide(from, 2, RoundingMode.HALF_UP);
    }

    /** Variação percentual de {@code from} para {@code to}. Negativo quando o preço caiu. */
    public static BigDecimal variationPercent(BigDecimal from, BigDecimal to) {
        BigDecimal drop = dropPercent(from, to);
        return drop == null ? null : drop.negate();
    }

    public static BigDecimal saved(BigDecimal from, BigDecimal to) {
        if (from == null || to == null) {
            return null;
        }
        return scale(from.subtract(to).max(BigDecimal.ZERO));
    }
}
